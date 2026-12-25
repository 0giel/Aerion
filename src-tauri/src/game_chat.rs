//! Friends' chat from the game's menu (the mod's Friends page). The game asks through the same
//! files as for mods (`game_mods`); the launcher keeps the connection, the history and the unread
//! counts (`chat.rs`), so the game and the Friends page always show the same talk.
//!
//! The game only gets an answer for the account the chat runs for: the chat follows the account
//! selected in the launcher, which may not be the one playing, and the game must never read or
//! write as someone else.
//!
//! Whenever the chat changes, [`signal`] writes `chat.json` into each running game's folder; the
//! mod looks at it about once a second and asks for details only when it changed.

use std::sync::Mutex;
use std::sync::atomic::{AtomicU64, Ordering};

use launcher_core::aerion_mod::game_mods::{self as protocol, Request};
use launcher_core::aerion_server::history::ChatMessage;
use launcher_core::{Error, Result};
use serde_json::{Value, json};
use tauri::{AppHandle, Manager};

use crate::state::AppState;

/// Messages of one talk sent to the game (the launcher keeps more).
const TALK: usize = 100;
/// Longest message text in the notice; the talk shows it whole.
const NOTICE_CHARS: usize = 120;

/// Goes up on every change, so the game sees one even within the same second.
static REVISION: AtomicU64 = AtomicU64::new(0);

/// The newest message from a friend, for the game's notice.
#[derive(Clone)]
struct Notice {
    seq: u64,
    /// The account it was written to: a game playing as another one never sees it.
    account: String,
    friend: String,
    text: String,
}

static NOTICE: Mutex<Option<Notice>> = Mutex::new(None);

/// Remembers a message that just arrived, for the next [`signal`].
pub fn notice(app: &AppHandle, friend: &str, text: &str) {
    let Some(account) = app.state::<AppState>().chat.account().map(|a| a.id) else {
        return;
    };
    let seq = REVISION.fetch_add(1, Ordering::Relaxed) + 1;
    *NOTICE.lock().unwrap_or_else(|e| e.into_inner()) = Some(Notice {
        seq,
        account,
        friend: friend.to_owned(),
        text: text.chars().take(NOTICE_CHARS).collect(),
    });
}

/// Tells every running game with the Aerion mod that the chat changed.
pub fn signal(app: &AppHandle) {
    let state = app.state::<AppState>();
    let rev = REVISION.fetch_add(1, Ordering::Relaxed) + 1;
    let account = state.chat.account().map(|a| a.id);
    let notice = {
        let mut kept = NOTICE.lock().unwrap_or_else(|e| e.into_inner());
        // The chat stopped or runs for another account now: that message leaves the game's folder.
        if kept.as_ref().map(|n| &n.account) != account.as_ref() {
            *kept = None;
        }
        kept.clone()
    };
    let lists = state.chat.lists();
    let notice = notice.map(|n| {
        let name = lists
            .friends
            .iter()
            .find(|p| p.uuid == n.friend)
            .and_then(|p| p.name.clone())
            .unwrap_or_else(|| n.friend.chars().take(8).collect());
        json!({ "seq": n.seq, "friend": n.friend, "name": name, "text": n.text })
    });
    let body = json!({
        "rev": rev,
        "account": account,
        "notice": notice,
    });
    for game in state.games.running() {
        let dir = protocol::dir(&state.paths, &game.instance_id);
        // No folder: the game has no Aerion mod (or it is just starting and gets one soon).
        if dir.is_dir()
            && let Err(e) = protocol::signal_chat(&dir, &body)
        {
            tracing::debug!(error = %e, "couldn't tell the game about the chat");
        }
    }
}

/// Whether the request is one of the chat's.
pub fn handles(r: &Request) -> bool {
    matches!(
        r,
        Request::ChatState { .. }
            | Request::ChatTalk { .. }
            | Request::ChatSend { .. }
            | Request::ChatAnswer { .. }
            | Request::ChatBlock { .. }
    )
}

pub async fn handle(app: &AppHandle, request: Request) -> Result<Value> {
    let state = app.state::<AppState>();
    match request {
        Request::ChatState { player } => Ok(overview(&state, &player).await),
        Request::ChatTalk { player, friend } => {
            playing(&state, &player).await?;
            crate::chat::valid_uuid(&friend)?;
            crate::chat::read(app, &state, &friend);
            let talk: Vec<ChatMessage> = state
                .chat
                .with_history(&state.paths.data, |h| {
                    let all = h.of(&friend);
                    (all[all.len().saturating_sub(TALK)..].to_vec(), false)
                })
                .unwrap_or_default();
            Ok(json!({ "messages": talk }))
        }
        Request::ChatSend {
            player,
            friend,
            text,
        } => {
            playing(&state, &player).await?;
            let msg = crate::chat::send(app, &state, &friend, &text)?;
            Ok(json!({ "message": msg }))
        }
        Request::ChatAnswer {
            player,
            friend,
            accept,
        } => {
            playing(&state, &player).await?;
            crate::chat::answer(&state, &friend, accept).await?;
            Ok(json!({}))
        }
        Request::ChatBlock { player, friend } => {
            playing(&state, &player).await?;
            crate::chat::block(&state, &friend, true).await?;
            Ok(json!({}))
        }
        _ => Err(Error::Invalid("not a chat request".into())),
    }
}

/// The profile UUID as the launcher names accounts (no dashes, lower case).
fn account_id(player: &str) -> String {
    player
        .chars()
        .filter(|c| *c != '-')
        .collect::<String>()
        .to_lowercase()
}

/// Why the game can't use the chat now, or `None` when it can.
async fn unavailable(state: &AppState, player: &str) -> Option<&'static str> {
    let (server, on) = {
        let s = state.settings.read().await;
        (s.aerion_server, s.chat)
    };
    if !server {
        // The whole server part is switched off: the game shows nothing of it.
        return Some("server");
    }
    if !on {
        return Some("off");
    }
    match state.chat.account() {
        Some(a) if a.id == account_id(player) => None,
        _ => Some("account"),
    }
}

/// The chat can answer for this player, or an error the game shows as "not now".
async fn playing(state: &AppState, player: &str) -> Result<()> {
    match unavailable(state, player).await {
        None => Ok(()),
        Some(why) => Err(Error::Invalid(format!("chat unavailable: {why}"))),
    }
}

/// Friends, invites and unread counts; or why there are none.
async fn overview(state: &AppState, player: &str) -> Value {
    if let Some(why) = unavailable(state, player).await {
        let account = state.chat.account().map(|a| a.username);
        return json!({ "available": false, "reason": why, "account": account });
    }
    let lists = state.chat.lists();
    let (last, unread) = state
        .chat
        .with_history(&state.paths.data, |h| {
            ((h.last(), h.unread().clone()), false)
        })
        .unwrap_or_default();
    let mut friends: Vec<Value> = lists
        .friends
        .iter()
        .map(|p| {
            let l = last.get(&p.uuid);
            json!({
                "uuid": p.uuid,
                "name": p.name,
                "unread": unread.get(&p.uuid).copied().unwrap_or(0),
                "last": l.map(|m| json!({ "text": m.text, "mine": m.mine, "sent": m.sent })),
            })
        })
        .collect();
    // The latest talk first, as on the Friends page.
    friends.sort_by_key(|f| std::cmp::Reverse(f["last"]["sent"].as_i64().unwrap_or(0)));
    let incoming: Vec<Value> = lists
        .incoming
        .iter()
        .map(|p| json!({ "uuid": p.uuid, "name": p.name }))
        .collect();
    json!({
        "available": true,
        "online": state.chat.online(),
        "friends": friends,
        "incoming": incoming,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn players_match_with_or_without_dashes() {
        assert_eq!(
            account_id("7F3B3F2B-2C6C-3D6E-9A1E-6F4F0C1D2E3F"),
            "7f3b3f2b2c6c3d6e9a1e6f4f0c1d2e3f"
        );
    }
}
