//! "Something arrived" for open launchers: one one-way stream per launcher (server-sent events,
//! `GET /v1/live`). It carries only hints (`message`, `friends`); the launcher then asks with
//! ordinary requests, which have their own checks and limits. A launcher subscribes first and
//! reads what waits afterwards, so nothing slips in between.
//!
//! An open stream also says that the player is here: their friends see them as online. That is
//! never written down, and a launcher can ask not to be seen.

use std::collections::HashMap;
use std::convert::Infallible;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use axum::extract::{Query, State};
use axum::response::sse::{Event, KeepAlive, Sse};
use futures_util::stream::{self, Stream};
use serde::Deserialize;
use tokio::sync::{mpsc, watch};

use crate::app::AppState;
use crate::auth::Player;
use crate::error::{ApiError, ApiResult};
use crate::friends;

/// Streams one account may keep open (a few computers).
const PER_ACCOUNT: usize = 3;
/// Streams in all; more are refused until some close.
const TOTAL: usize = 500;
/// A comment line this often keeps proxies from closing a quiet stream.
const KEEP_ALIVE: Duration = Duration::from_secs(25);

/// What a stream tells its launcher.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Hint {
    /// A message waits: fetch `GET /v1/messages`.
    Message,
    /// Friends or invites changed, or a friend came or went: fetch `GET /v1/friends`.
    Friends,
}

impl Hint {
    fn name(self) -> &'static str {
        match self {
            Hint::Message => "message",
            Hint::Friends => "friends",
        }
    }
}

/// One open launcher.
struct Open {
    id: u64,
    tx: mpsc::Sender<Hint>,
    /// Friends may see that it is there.
    seen: bool,
}

/// By account UUID (dashed, as stored).
#[derive(Default)]
struct Streams {
    open: HashMap<String, Vec<Open>>,
    /// Who closed their last seen launcher, and when.
    left: HashMap<String, Instant>,
}

impl Streams {
    fn seen(&self, uuid: &str) -> bool {
        self.open
            .get(uuid)
            .is_some_and(|list| list.iter().any(|o| o.seen))
    }
}

/// The open streams, and so who is here right now. Kept in memory only.
pub struct Live {
    streams: Mutex<Streams>,
    next: AtomicU64,
    stop: watch::Sender<bool>,
    /// Who left stays "online" this long: a connection that drops and comes back isn't a
    /// visit, and friends aren't told each time.
    grace: Duration,
}

/// Takes the stream off the list when it ends, however it ends.
struct Subscription {
    rx: mpsc::Receiver<Hint>,
    stop: watch::Receiver<bool>,
    state: Arc<AppState>,
    uuid: String,
    id: u64,
}

impl Drop for Subscription {
    fn drop(&mut self) {
        if !self.state.live.unsubscribe(&self.uuid, self.id) {
            return;
        }
        // Not back after a while: friends hear about it.
        let (state, uuid) = (self.state.clone(), std::mem::take(&mut self.uuid));
        if let Ok(runtime) = tokio::runtime::Handle::try_current() {
            runtime.spawn(async move {
                tokio::time::sleep(state.live.grace).await;
                if state.live.gone(&uuid) {
                    friends::tell(&state, &uuid);
                }
            });
        }
    }
}

impl Live {
    pub fn new(grace: Duration) -> Self {
        Self {
            streams: Mutex::default(),
            next: AtomicU64::new(0),
            stop: watch::channel(false).0,
            grace,
        }
    }

    fn lock(&self) -> std::sync::MutexGuard<'_, Streams> {
        self.streams.lock().unwrap_or_else(|e| e.into_inner())
    }

    /// Puts a launcher on the list: its number, its hints, and whether the player has just come
    /// online for their friends.
    fn subscribe(&self, uuid: &str, seen: bool) -> ApiResult<(u64, mpsc::Receiver<Hint>, bool)> {
        let came = seen && !self.online(uuid);
        let mut s = self.lock();
        let total: usize = s.open.values().map(Vec::len).sum();
        let mine = s.open.get(uuid).map_or(0, Vec::len);
        if total >= TOTAL || mine >= PER_ACCOUNT {
            return Err(ApiError::TooMany);
        }
        let (tx, rx) = mpsc::channel(16);
        let id = self.next.fetch_add(1, Ordering::Relaxed);
        s.open
            .entry(uuid.to_owned())
            .or_default()
            .push(Open { id, tx, seen });
        if seen {
            s.left.remove(uuid);
        }
        Ok((id, rx, came))
    }

    /// Takes a launcher off the list. Whether it was the player's last one that friends could see.
    fn unsubscribe(&self, uuid: &str, id: u64) -> bool {
        let mut s = self.lock();
        let was = s.seen(uuid);
        if let Some(list) = s.open.get_mut(uuid) {
            list.retain(|o| o.id != id);
            if list.is_empty() {
                s.open.remove(uuid);
            }
        }
        let last = was && !s.seen(uuid);
        if last {
            s.left.insert(uuid.to_owned(), Instant::now());
        }
        last
    }

    /// Whether the player has a launcher open that friends may see (or had one a moment ago).
    pub fn online(&self, uuid: &str) -> bool {
        let s = self.lock();
        s.seen(uuid) || s.left.get(uuid).is_some_and(|t| t.elapsed() < self.grace)
    }

    /// Whether the player left and didn't come back in time; then nothing is kept about it.
    fn gone(&self, uuid: &str) -> bool {
        if self.online(uuid) {
            return false;
        }
        self.lock().left.remove(uuid).is_some()
    }

    /// Tells every open launcher of the account; a full or closed stream just misses a hint
    /// (the launcher also looks on its own now and then).
    pub fn notify(&self, uuid: &str, hint: Hint) {
        for o in self.lock().open.get(uuid).into_iter().flatten() {
            let _ = o.tx.try_send(hint);
        }
    }

    /// Ends the account's streams (signed out, deleted, banned).
    pub fn close(&self, uuid: &str) {
        let mut s = self.lock();
        s.open.remove(uuid);
        s.left.remove(uuid);
    }

    /// Ends every stream, so the server can stop without waiting for them.
    pub fn shut_down(&self) {
        let _ = self.stop.send(true);
    }

    /// How many streams are open (for tests).
    pub fn count(&self) -> usize {
        self.lock().open.values().map(Vec::len).sum()
    }
}

#[derive(Deserialize)]
pub struct Wish {
    /// Friends don't see that this launcher is open.
    #[serde(default)]
    hidden: bool,
}

/// `GET /v1/live`: the stream of hints for the signed-in player. While it is open the player is
/// "online" for their friends, unless it was opened with `?hidden=true`.
pub async fn stream(
    State(state): State<Arc<AppState>>,
    Query(wish): Query<Wish>,
    player: Player,
) -> ApiResult<Sse<impl Stream<Item = Result<Event, Infallible>>>> {
    let (id, rx, came) = state.live.subscribe(&player.uuid, !wish.hidden)?;
    if came {
        friends::tell(&state, &player.uuid);
    }
    let sub = Subscription {
        rx,
        stop: state.live.stop.subscribe(),
        state,
        uuid: player.uuid,
        id,
    };
    let events = stream::unfold(sub, |mut sub| async move {
        if *sub.stop.borrow() {
            return None;
        }
        let hint = tokio::select! {
            h = sub.rx.recv() => h?,
            _ = sub.stop.changed() => return None,
        };
        Some((Ok(Event::default().event(hint.name()).data("")), sub))
    });
    Ok(Sse::new(events).keep_alive(KeepAlive::new().interval(KEEP_ALIVE)))
}
