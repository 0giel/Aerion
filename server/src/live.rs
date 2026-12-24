//! "Something arrived" for open launchers: one one-way stream per launcher (server-sent events,
//! `GET /v1/live`). It carries only hints (`message`, `friends`); the launcher then asks with
//! ordinary requests, which have their own checks and limits. A launcher subscribes first and
//! reads what waits afterwards, so nothing slips in between.

use std::collections::HashMap;
use std::convert::Infallible;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::time::Duration;

use axum::extract::State;
use axum::response::sse::{Event, KeepAlive, Sse};
use futures_util::stream::{self, Stream};
use tokio::sync::{mpsc, watch};

use crate::app::AppState;
use crate::auth::Player;
use crate::error::{ApiError, ApiResult};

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
    /// Friends or invites changed: fetch `GET /v1/friends`.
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

type Senders = HashMap<String, Vec<(u64, mpsc::Sender<Hint>)>>;

/// The open streams, by account UUID (dashed, as stored).
pub struct Live {
    open: Arc<Mutex<Senders>>,
    next: AtomicU64,
    stop: watch::Sender<bool>,
}

impl Default for Live {
    fn default() -> Self {
        Self {
            open: Arc::default(),
            next: AtomicU64::new(0),
            stop: watch::channel(false).0,
        }
    }
}

/// Takes the stream off the list when it ends, however it ends.
struct Subscription {
    rx: mpsc::Receiver<Hint>,
    stop: watch::Receiver<bool>,
    open: Arc<Mutex<Senders>>,
    uuid: String,
    id: u64,
}

impl Drop for Subscription {
    fn drop(&mut self) {
        let mut open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        if let Some(list) = open.get_mut(&self.uuid) {
            list.retain(|(id, _)| *id != self.id);
            if list.is_empty() {
                open.remove(&self.uuid);
            }
        }
    }
}

impl Live {
    fn subscribe(&self, uuid: &str) -> ApiResult<Subscription> {
        let mut open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        let total: usize = open.values().map(Vec::len).sum();
        let mine = open.get(uuid).map_or(0, Vec::len);
        if total >= TOTAL || mine >= PER_ACCOUNT {
            return Err(ApiError::TooMany);
        }
        let (tx, rx) = mpsc::channel(16);
        let id = self.next.fetch_add(1, Ordering::Relaxed);
        open.entry(uuid.to_owned()).or_default().push((id, tx));
        Ok(Subscription {
            rx,
            stop: self.stop.subscribe(),
            open: self.open.clone(),
            uuid: uuid.to_owned(),
            id,
        })
    }

    /// Tells every open launcher of the account; a full or closed stream just misses a hint
    /// (the launcher also looks on its own now and then).
    pub fn notify(&self, uuid: &str, hint: Hint) {
        let open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        for (_, tx) in open.get(uuid).into_iter().flatten() {
            let _ = tx.try_send(hint);
        }
    }

    /// Ends the account's streams (signed out, deleted, banned).
    pub fn close(&self, uuid: &str) {
        self.open
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .remove(uuid);
    }

    /// Ends every stream, so the server can stop without waiting for them.
    pub fn shut_down(&self) {
        let _ = self.stop.send(true);
    }

    /// How many streams are open (for tests).
    pub fn count(&self) -> usize {
        let open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        open.values().map(Vec::len).sum()
    }
}

/// `GET /v1/live`: the stream of hints for the signed-in player.
pub async fn stream(
    State(state): State<Arc<AppState>>,
    player: Player,
) -> ApiResult<Sse<impl Stream<Item = Result<Event, Infallible>>>> {
    let sub = state.live.subscribe(&player.uuid)?;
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
