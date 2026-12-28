//! Friends' chat in the background, while it is switched on (Friends page): for the selected
//! account, a live hint stream from the Aerion server; each hint (and a look every 2 minutes in
//! case one was missed) fetches the waiting messages, saves them in the local history, lets the
//! server forget them, and tells the interface. The lists of friends say who is online. Messages written while the server was away wait
//! in the history (`pending`) and go out on the next connection.
//!
//! The server calls are in `launcher_core::aerion_server::{chat, live}`, the history in
//! `launcher_core::aerion_server::history`, the commands in `commands/chat.rs`, the game's menu
//! in `game_chat.rs`. What both of those can do is at the end of this file ("Actions").

use std::sync::Mutex;
use std::time::Duration;

use launcher_core::accounts::Account;
use launcher_core::aerion_server::chat::{self, FriendLists};
use launcher_core::aerion_server::history::{ChatMessage, History};
use launcher_core::aerion_server::live::{self, Hint};
use launcher_core::aerion_server::{Server, Signer, session};
use launcher_core::error::Result;
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager};
use tauri_specta::Event;
use tokio::sync::mpsc;
use tokio_util::sync::CancellationToken;

use crate::state::AppState;

/// A look at the server even without a hint.
const EVERY: Duration = Duration::from_secs(120);
/// Longest wait between tries when the server doesn't answer.
const MAX_BACKOFF: Duration = Duration::from_secs(60);

/// Something changed: `message` (with the friend) or `friends`, or the connection (`status`).
#[derive(Debug, Clone, Serialize, Type, Event)]
#[serde(rename_all = "camelCase")]
pub struct ChatEvent {
    pub kind: String,
    pub friend: Option<String>,
    /// For `message`: the friend's newest messages arrived (to show a notice).
    pub text: Option<String>,
}

#[derive(Default)]
struct Inner {
    stop: Option<CancellationToken>,
    account: Option<Account>,
    /// Friends don't see that the player is online.
    hidden: bool,
    history: Option<History>,
    lists: FriendLists,
    online: bool,
}

impl Inner {
    /// Whether the chat still runs for this account.
    fn runs_for(&self, account: &Account) -> bool {
        self.account.as_ref().is_some_and(|a| a.id == account.id)
    }

    /// This account's history (loaded on first use); an error when the chat went elsewhere.
    fn history_of(&mut self, data: &std::path::Path, account: &Account) -> Result<&mut History> {
        if !self.runs_for(account) {
            return Err(launcher_core::Error::Cancelled);
        }
        Ok(self
            .history
            .get_or_insert_with(|| History::load(data, &account.id)))
    }
}

/// The running chat; one for the app.
#[derive(Default)]
pub struct ChatService {
    inner: Mutex<Inner>,
    wake: Mutex<Option<mpsc::UnboundedSender<Hint>>>,
}

impl ChatService {
    fn lock(&self) -> std::sync::MutexGuard<'_, Inner> {
        self.inner.lock().unwrap_or_else(|e| e.into_inner())
    }

    pub fn account(&self) -> Option<Account> {
        self.lock().account.clone()
    }

    pub fn online(&self) -> bool {
        self.lock().online
    }

    pub fn lists(&self) -> FriendLists {
        self.lock().lists.clone()
    }

    /// Runs `f` on the account's history (loaded on first use) and saves when it says so.
    pub fn with_history<T>(
        &self,
        data: &std::path::Path,
        f: impl FnOnce(&mut History) -> (T, bool),
    ) -> Option<T> {
        let mut inner = self.lock();
        let id = inner.account.as_ref()?.id.clone();
        let h = inner
            .history
            .get_or_insert_with(|| History::load(data, &id));
        let (out, save) = f(h);
        if save && let Err(e) = h.save() {
            tracing::warn!(error = %e, "chat history not saved");
        }
        Some(out)
    }

    /// Runs `f` on `account`'s history and saves it. An error when that didn't happen: the chat
    /// went over to another account or was switched off meanwhile, or the disk is full. The
    /// server must then keep what was to be saved.
    fn keep<T>(
        &self,
        data: &std::path::Path,
        account: &Account,
        f: impl FnOnce(&mut History) -> T,
    ) -> Result<T> {
        let mut inner = self.lock();
        let h = inner.history_of(data, account)?;
        let out = f(h);
        h.save()?;
        Ok(out)
    }

    /// My messages that the server hasn't taken yet, by friend.
    fn pending(
        &self,
        data: &std::path::Path,
        account: &Account,
    ) -> Result<Vec<(String, ChatMessage)>> {
        Ok(self.lock().history_of(data, account)?.pending())
    }

    /// Asks the running loop to look now (after sending, inviting…).
    pub fn poke(&self, hint: Hint) {
        if let Some(tx) = self.wake.lock().unwrap_or_else(|e| e.into_inner()).as_ref() {
            let _ = tx.send(hint);
        }
    }

    /// Whether they differ from what was known.
    fn set_lists(&self, account: &Account, lists: FriendLists) -> bool {
        let mut inner = self.lock();
        let new = inner.runs_for(account) && inner.lists != lists;
        if new {
            inner.lists = lists;
        }
        new
    }
}

/// Tells the launcher's interface and every running game with the Aerion mod.
fn emit(app: &AppHandle, kind: &str, friend: Option<String>, text: Option<String>) {
    if kind == "message"
        && let (Some(f), Some(t)) = (&friend, &text)
    {
        crate::game_chat::notice(app, f, t);
    }
    crate::game_chat::signal(app);
    let _ = ChatEvent {
        kind: kind.to_owned(),
        friend,
        text,
    }
    .emit(app);
}

/// Called whenever the accounts or the choice between them changes. Starts (or restarts, for
/// another account) the chat when it is on and the selected account
/// can use it; stops it otherwise.
pub async fn follow(app: &AppHandle) {
    let state = app.state::<AppState>();
    let (on, hidden) = {
        let s = state.settings.read().await;
        (s.aerion_server && s.chat, s.chat_hidden)
    };
    let selected = state.accounts.state().await.selected;
    let account = match selected {
        Some(id) => state.accounts.get(&id).await,
        None => None,
    }
    .filter(|a| on && session::can_sign_in(a));
    let chat = &state.chat;
    {
        let mut inner = chat.lock();
        if inner.account.as_ref().map(|a| &a.id) == account.as_ref().map(|a| &a.id)
            && inner.stop.is_some() == account.is_some()
            && inner.hidden == hidden
        {
            return;
        }
        if let Some(stop) = inner.stop.take() {
            stop.cancel();
        }
        // The same player, only hidden or seen now: their friends stay on the page meanwhile.
        let same = inner.account.as_ref().map(|a| &a.id) == account.as_ref().map(|a| &a.id);
        let lists = if same {
            std::mem::take(&mut inner.lists)
        } else {
            FriendLists::default()
        };
        *inner = Inner {
            account: account.clone(),
            hidden,
            lists,
            ..Inner::default()
        };
    }
    emit(app, "status", None, None);
    let Some(account) = account else { return };
    let stop = CancellationToken::new();
    chat.lock().stop = Some(stop.clone());
    let (tx, rx) = mpsc::unbounded_channel();
    *chat.wake.lock().unwrap_or_else(|e| e.into_inner()) = Some(tx.clone());
    tauri::async_runtime::spawn(connect(
        app.clone(),
        account.clone(),
        hidden,
        tx,
        stop.clone(),
    ));
    tauri::async_runtime::spawn(work(app.clone(), account, rx, stop));
}

/// Keeps the hint stream open, reconnecting with a growing pause.
async fn connect(
    app: AppHandle,
    account: Account,
    hidden: bool,
    tx: mpsc::UnboundedSender<Hint>,
    stop: CancellationToken,
) {
    let mut pause = Duration::from_secs(2);
    while !stop.is_cancelled() {
        let state = app.state::<AppState>();
        let engine = state.engine().await;
        let client_id = state.settings.read().await.effective_client_id();
        let signer = Signer {
            http: &engine.http,
            accounts: &state.accounts,
            ep: &state.endpoints,
            client_id: client_id.as_deref(),
            server: Server::current(),
        };
        let opened = std::sync::atomic::AtomicBool::new(false);
        let (st, handle): (&AppState, &AppHandle) = (&state, &app);
        let run = signer.with_session(&account, |s| {
            let (tx, opened, signer) = (tx.clone(), &opened, &signer);
            async move {
                live::listen(
                    signer.http,
                    &signer.server,
                    &s,
                    hidden,
                    || {
                        opened.store(true, std::sync::atomic::Ordering::Relaxed);
                        st.chat.lock().online = true;
                        emit(handle, "status", None, None);
                        // Subscribed first, now fetch what waits.
                        let _ = tx.send(Hint::Friends);
                        let _ = tx.send(Hint::Message);
                    },
                    |h| {
                        let _ = tx.send(h);
                    },
                )
                .await
            }
        });
        let result = tokio::select! {
            r = run => r,
            _ = stop.cancelled() => break,
        };
        state.chat.lock().online = false;
        emit(&app, "status", None, None);
        if let Err(e) = result {
            tracing::debug!(error = %e, "chat: connection lost");
        }
        if opened.load(std::sync::atomic::Ordering::Relaxed) {
            pause = Duration::from_secs(2);
        }
        tokio::select! {
            _ = tokio::time::sleep(pause) => {}
            _ = stop.cancelled() => break,
        }
        pause = (pause * 2).min(MAX_BACKOFF);
    }
}

/// Does what the hints ask for, one thing at a time.
async fn work(
    app: AppHandle,
    account: Account,
    mut rx: mpsc::UnboundedReceiver<Hint>,
    stop: CancellationToken,
) {
    let mut tick = tokio::time::interval(EVERY);
    loop {
        let (messages, friends) = tokio::select! {
            h = rx.recv() => match h {
                Some(h) => (h == Hint::Message, h == Hint::Friends),
                None => break,
            },
            _ = tick.tick() => (true, true),
            _ = stop.cancelled() => break,
        };
        let state = app.state::<AppState>();
        let mut results = Vec::new();
        if friends {
            results.push(refresh_lists(&app, &state, &account).await);
        }
        if messages {
            results.push(fetch(&app, &state, &account).await);
            results.push(flush(&app, &state, &account).await);
        }
        for e in results.into_iter().filter_map(Result::err) {
            tracing::debug!(error = %e, "chat: try again later");
        }
    }
}

/// Runs a server call for the chat's account.
pub async fn call<T, F, Fut>(state: &AppState, account: &Account, f: F) -> Result<T>
where
    F: Fn(launcher_core::net::client::Http, Server, String) -> Fut,
    Fut: std::future::Future<Output = Result<T>>,
{
    let engine = state.engine().await;
    let client_id = state.settings.read().await.effective_client_id();
    let signer = Signer {
        http: &engine.http,
        accounts: &state.accounts,
        ep: &state.endpoints,
        client_id: client_id.as_deref(),
        server: Server::current(),
    };
    signer
        .with_session(account, |s| {
            f(engine.http.clone(), signer.server.clone(), s)
        })
        .await
}

async fn refresh_lists(app: &AppHandle, state: &AppState, account: &Account) -> Result<()> {
    let lists = call(state, account, |http, server, s| async move {
        chat::friends(&http, &server, &s).await
    })
    .await?;
    if state.chat.set_lists(account, lists) {
        emit(app, "friends", None, None);
    }
    Ok(())
}

/// Fetches what waits, saves it, then lets the server forget it.
async fn fetch(app: &AppHandle, state: &AppState, account: &Account) -> Result<()> {
    for _ in 0..10 {
        let waiting = call(state, account, |http, server, s| async move {
            chat::waiting(&http, &server, &s).await
        })
        .await?;
        if waiting.is_empty() {
            return Ok(());
        }
        let ids: Vec<String> = waiting.iter().map(|m| m.id.clone()).collect();
        let new = state.chat.keep(&state.paths.data, account, |h| {
            let mut new: Vec<(String, String)> = Vec::new();
            for m in &waiting {
                let msg = ChatMessage {
                    id: m.id.clone(),
                    mine: false,
                    text: m.text.clone(),
                    sent: m.sent,
                    seq: m.seq,
                    pending: false,
                    failed: false,
                };
                if h.add(&m.from, msg) {
                    new.push((m.from.clone(), m.text.clone()));
                }
            }
            new
        })?;
        let ids = &ids;
        call(state, account, |http, server, s| async move {
            chat::ack(&http, &server, &s, ids).await
        })
        .await?;
        for (friend, text) in new {
            emit(app, "message", Some(friend), Some(text));
        }
    }
    Ok(())
}

/// Whether the server refused a message for good (it will never take it: the friendship ended,
/// the text is wrong…), so it shouldn't hold up the ones after it. A lost connection, a busy
/// server or an expired session are worth another try.
fn refused_for_good(e: &launcher_core::Error) -> bool {
    matches!(e, launcher_core::Error::Http { status, .. }
        if (400..500).contains(status) && *status != 401 && *status != 429)
}

/// Sends what was written while the server was away. One the server refuses for good is marked
/// as not sent and the rest still go.
async fn flush(app: &AppHandle, state: &AppState, account: &Account) -> Result<()> {
    let pending = state.chat.pending(&state.paths.data, account)?;
    for (friend, msg) in pending {
        let (to, id, text) = (&friend, &msg.id, &msg.text);
        let sent = call(state, account, |http, server, s| async move {
            chat::send(&http, &server, &s, id, to, text).await
        })
        .await;
        match sent {
            Ok(stamp) => {
                state.chat.keep(&state.paths.data, account, |h| {
                    h.delivered(&friend, &msg.id, stamp);
                })?;
            }
            Err(e) if refused_for_good(&e) => {
                tracing::debug!(error = %e, "chat: a message was refused, not sending it again");
                state.chat.keep(&state.paths.data, account, |h| {
                    h.refused(&friend, &msg.id);
                })?;
            }
            Err(e) => return Err(e),
        }
        emit(app, "sent", Some(friend.clone()), None);
    }
    Ok(())
}

// Actions: the same for the Friends page (`commands/chat.rs`) and the game (`game_chat.rs`).

/// The account the chat runs for, or an error when it is off.
pub fn running_account(state: &AppState) -> Result<Account> {
    state
        .chat
        .account()
        .ok_or_else(|| launcher_core::Error::Invalid("the chat is off".into()))
}

pub fn valid_uuid(uuid: &str) -> Result<()> {
    if uuid.len() == 32 && uuid.bytes().all(|b| b.is_ascii_hexdigit()) {
        Ok(())
    } else {
        Err(launcher_core::Error::Invalid(format!(
            "{uuid}: not a player id"
        )))
    }
}

/// Longest message, as the server allows.
const MAX_CHARS: usize = 2000;

/// Saves the message (as waiting) and sends it at once, or as soon as the server is back.
pub fn send(app: &AppHandle, state: &AppState, friend: &str, text: &str) -> Result<ChatMessage> {
    valid_uuid(friend)?;
    running_account(state)?;
    let text = text.trim().to_owned();
    if text.is_empty() || text.chars().count() > MAX_CHARS {
        return Err(launcher_core::Error::Invalid("message length".into()));
    }
    let msg = ChatMessage {
        id: uuid::Uuid::new_v4().simple().to_string(),
        mine: true,
        text,
        sent: std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_or(0, |d| d.as_secs() as i64),
        seq: 0,
        pending: true,
        failed: false,
    };
    state.chat.with_history(&state.paths.data, |h| {
        h.add(friend, msg.clone());
        ((), true)
    });
    state.chat.poke(Hint::Message);
    emit(app, "written", Some(friend.to_owned()), None);
    Ok(msg)
}

/// The talk with a friend was opened (here or in the game): nothing of it is unread any more.
pub fn read(app: &AppHandle, state: &AppState, friend: &str) {
    let changed = state
        .chat
        .with_history(&state.paths.data, |h| {
            let c = h.read(friend);
            (c, c)
        })
        .unwrap_or(false);
    if changed {
        emit(app, "read", Some(friend.to_owned()), None);
    }
}

/// Accepts an invite (adds the friend back), or ends a friendship / turns an invite down.
pub async fn answer(state: &AppState, friend: &str, accept: bool) -> Result<()> {
    valid_uuid(friend)?;
    let acc = running_account(state)?;
    call(state, &acc, |http, server, s| async move {
        if accept {
            chat::add_friend(&http, &server, &s, friend).await
        } else {
            chat::remove_friend(&http, &server, &s, friend).await
        }
    })
    .await?;
    state.chat.poke(Hint::Friends);
    Ok(())
}

/// Blocks (and forgets the talk here; the server forgets it too) or unblocks.
pub async fn block(state: &AppState, friend: &str, on: bool) -> Result<()> {
    valid_uuid(friend)?;
    let acc = running_account(state)?;
    call(state, &acc, |http, server, s| async move {
        chat::set_blocked(&http, &server, &s, friend, on).await
    })
    .await?;
    if on {
        state.chat.with_history(&state.paths.data, |h| {
            h.clear(friend);
            ((), true)
        });
    }
    state.chat.poke(Hint::Friends);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn http(status: u16) -> launcher_core::Error {
        launcher_core::Error::Http {
            status,
            url: "u".into(),
            body: None,
        }
    }

    #[test]
    fn only_a_final_refusal_skips_a_message() {
        assert!(refused_for_good(&http(400)), "not friends any more");
        assert!(refused_for_good(&http(403)));
        assert!(!refused_for_good(&http(401)), "sign in again and retry");
        assert!(!refused_for_good(&http(429)), "too many, later");
        assert!(!refused_for_good(&http(503)), "server down, later");
        assert!(!refused_for_good(&launcher_core::Error::Invalid(
            "x".into()
        )));
    }
}
