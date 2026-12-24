//! Friends' chat for the Friends page: switching it on, friends and invites, the talk with one
//! friend, sending, blocking and reporting. The background part is `crate::chat`.

use std::collections::BTreeMap;

use launcher_core::accounts::Account;
use launcher_core::aerion_server::chat::{self, FriendLists, Quoted};
use launcher_core::aerion_server::history::ChatMessage;
use launcher_core::aerion_server::live::Hint;
use launcher_core::aerion_server::session;
use launcher_core::{Error, aerion_mod::badge_choice};
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, State};

use super::CmdResult;
use crate::state::AppState;

/// Longest message, as the server allows.
const MAX_CHARS: usize = 2000;

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct ChatState {
    pub enabled: bool,
    /// The selected account can use the chat (a Microsoft account).
    pub possible: bool,
    /// The account the chat runs for.
    pub account: Option<String>,
    /// Connected to the server right now.
    pub online: bool,
    pub lists: FriendLists,
    /// The newest message with each friend, by UUID.
    pub last: BTreeMap<String, ChatMessage>,
}

fn account(state: &AppState) -> CmdResult<Account> {
    state
        .chat
        .account()
        .ok_or_else(|| Error::Invalid("the chat is off".into()).into())
}

fn valid_uuid(uuid: &str) -> CmdResult<()> {
    if uuid.len() == 32 && uuid.bytes().all(|b| b.is_ascii_hexdigit()) {
        Ok(())
    } else {
        Err(Error::Invalid(format!("{uuid}: not a player id")).into())
    }
}

#[tauri::command]
#[specta::specta]
pub async fn chat_state(state: State<'_, AppState>) -> CmdResult<ChatState> {
    let enabled = state.settings.read().await.chat;
    let selected = state.accounts.state().await.selected;
    let possible = match selected {
        Some(id) => state
            .accounts
            .get(&id)
            .await
            .is_some_and(|a| session::can_sign_in(&a)),
        None => false,
    };
    let last = state
        .chat
        .with_history(&state.paths.data, |h| (h.last(), false))
        .unwrap_or_default();
    Ok(ChatState {
        enabled,
        possible,
        account: state.chat.account().map(|a| a.username),
        online: state.chat.online(),
        lists: state.chat.lists(),
        last,
    })
}

#[tauri::command]
#[specta::specta]
pub async fn chat_set_enabled(
    app: AppHandle,
    state: State<'_, AppState>,
    on: bool,
) -> CmdResult<()> {
    {
        let mut s = state.settings.write().await;
        s.chat = on;
        s.save(&state.paths).await?;
    }
    crate::chat::follow(&app).await;
    Ok(())
}

/// Invites a player by name (looked up at Mojang), or accepts their invite.
#[tauri::command]
#[specta::specta]
pub async fn chat_invite(state: State<'_, AppState>, name: String) -> CmdResult<String> {
    let acc = account(&state)?;
    let engine = state.engine().await;
    let profile = launcher_core::friends::lookup(&engine.http, name.trim())
        .await?
        .ok_or_else(|| Error::Invalid(format!("{name}: no such player")))?;
    let uuid = profile.uuid.clone();
    let u = &uuid;
    crate::chat::call(&state, &acc, |http, server, s| async move {
        chat::add_friend(&http, &server, &s, u).await
    })
    .await?;
    state.chat.poke(Hint::Friends);
    Ok(profile.name)
}

/// Accepts an invite (by UUID).
#[tauri::command]
#[specta::specta]
pub async fn chat_accept(state: State<'_, AppState>, uuid: String) -> CmdResult<()> {
    valid_uuid(&uuid)?;
    let acc = account(&state)?;
    let u = &uuid;
    crate::chat::call(&state, &acc, |http, server, s| async move {
        chat::add_friend(&http, &server, &s, u).await
    })
    .await?;
    state.chat.poke(Hint::Friends);
    Ok(())
}

/// Ends a friendship, takes back or turns down an invite.
#[tauri::command]
#[specta::specta]
pub async fn chat_remove(state: State<'_, AppState>, uuid: String) -> CmdResult<()> {
    valid_uuid(&uuid)?;
    let acc = account(&state)?;
    let u = &uuid;
    crate::chat::call(&state, &acc, |http, server, s| async move {
        chat::remove_friend(&http, &server, &s, u).await
    })
    .await?;
    state.chat.poke(Hint::Friends);
    Ok(())
}

/// Blocks (and forgets the talk) or unblocks.
#[tauri::command]
#[specta::specta]
pub async fn chat_block(state: State<'_, AppState>, uuid: String, on: bool) -> CmdResult<()> {
    valid_uuid(&uuid)?;
    let acc = account(&state)?;
    let u = &uuid;
    crate::chat::call(&state, &acc, |http, server, s| async move {
        chat::set_blocked(&http, &server, &s, u, on).await
    })
    .await?;
    if on {
        state.chat.with_history(&state.paths.data, |h| {
            h.clear(&uuid);
            ((), true)
        });
    }
    state.chat.poke(Hint::Friends);
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn chat_history(state: State<'_, AppState>, uuid: String) -> CmdResult<Vec<ChatMessage>> {
    Ok(state
        .chat
        .with_history(&state.paths.data, |h| (h.of(&uuid).to_vec(), false))
        .unwrap_or_default())
}

/// Saves the message (as waiting) and sends it at once, or as soon as the server is back.
#[tauri::command]
#[specta::specta]
pub async fn chat_send(
    state: State<'_, AppState>,
    uuid: String,
    text: String,
) -> CmdResult<ChatMessage> {
    valid_uuid(&uuid)?;
    account(&state)?;
    let text = text.trim().to_owned();
    if text.is_empty() || text.chars().count() > MAX_CHARS {
        return Err(Error::Invalid("message length".into()).into());
    }
    let msg = ChatMessage {
        id: uuid::Uuid::new_v4().simple().to_string(),
        mine: true,
        text,
        sent: std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_or(0, |d| d.as_secs() as i64),
        pending: true,
    };
    state.chat.with_history(&state.paths.data, |h| {
        h.add(&uuid, msg.clone());
        ((), true)
    });
    state.chat.poke(Hint::Message);
    Ok(msg)
}

/// Reports a player with the chosen messages of the talk (the server keeps none).
#[tauri::command]
#[specta::specta]
pub async fn chat_report(
    state: State<'_, AppState>,
    uuid: String,
    reason: String,
    ids: Vec<String>,
) -> CmdResult<()> {
    valid_uuid(&uuid)?;
    let acc = account(&state)?;
    let me = acc.id.clone();
    let quoted: Vec<Quoted> = state
        .chat
        .with_history(&state.paths.data, |h| {
            let q = h
                .of(&uuid)
                .iter()
                .filter(|m| ids.contains(&m.id))
                .map(|m| Quoted {
                    from: if m.mine { me.clone() } else { uuid.clone() },
                    text: m.text.clone(),
                    sent: m.sent,
                })
                .collect();
            (q, false)
        })
        .unwrap_or_default();
    let (u, r, q) = (&uuid, reason.trim(), &quoted);
    crate::chat::call(&state, &acc, |http, server, s| async move {
        chat::report(&http, &server, &s, u, r, q).await
    })
    .await?;
    Ok(())
}

/// Whether the selected account has anything on the Aerion server (a kept session).
#[tauri::command]
#[specta::specta]
pub async fn server_data_known(state: State<'_, AppState>) -> CmdResult<bool> {
    let Some(id) = state.accounts.state().await.selected else {
        return Ok(false);
    };
    Ok(state.accounts.aerion_session(&id)?.is_some())
}

/// "Delete my data" for the selected account: the chat goes off first (or it would sign in
/// again at once), then the server forgets the account.
#[tauri::command]
#[specta::specta]
pub async fn delete_server_data(app: AppHandle, state: State<'_, AppState>) -> CmdResult<()> {
    let id = state
        .accounts
        .state()
        .await
        .selected
        .ok_or_else(|| Error::Invalid("no account".into()))?;
    {
        let mut s = state.settings.write().await;
        s.chat = false;
        s.save(&state.paths).await?;
    }
    crate::chat::follow(&app).await;
    let engine = state.engine().await;
    let client_id = state.settings.read().await.effective_client_id();
    badge_choice::delete_my_data(
        &engine,
        &state.accounts,
        &state.endpoints,
        client_id.as_deref(),
        &id,
    )
    .await?;
    Ok(())
}
