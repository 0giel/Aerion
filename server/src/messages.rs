//! Messages between friends. The server keeps a message only until the recipient's launcher has
//! saved it and said so (`POST /v1/messages/ack`), at most [`KEEP_DAYS`]; the history lives in
//! the launchers. Message text is never written to the log.

use std::sync::Arc;

use axum::Json;
use axum::extract::State;
use axum::http::StatusCode;
use rusqlite::params;
use serde::{Deserialize, Serialize};

use crate::app::AppState;
use crate::auth::{Player, now, simple_uuid, stored_uuid};
use crate::error::{ApiError, ApiResult};
use crate::friends::{blocked_either, mutual};
use crate::live::Hint;

/// Longest message, in characters.
pub const MAX_CHARS: usize = 2000;
/// Undelivered messages one player may have waiting in all.
const MAX_WAITING: i64 = 500;
/// A message nobody fetched goes after this many days.
pub const KEEP_DAYS: i64 = 30;
/// Messages handed out per fetch (the launcher fetches again until none are left).
const PAGE: i64 = 200;

#[derive(Deserialize)]
pub struct Outgoing {
    /// Made by the sending launcher (8–64 letters, digits, `-`): a resend after a lost answer
    /// is the same message, and the recipient drops what it already has.
    id: String,
    to: String,
    text: String,
}

fn valid_id(id: &str) -> bool {
    (8..=64).contains(&id.len()) && id.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-')
}

/// `POST /v1/messages`: only to a friend, never across a block.
pub async fn send(
    State(state): State<Arc<AppState>>,
    player: Player,
    Json(msg): Json<Outgoing>,
) -> ApiResult<StatusCode> {
    if !valid_id(&msg.id) {
        return Err(ApiError::BadRequest("bad_id"));
    }
    let text = msg.text.trim();
    if text.is_empty() || text.chars().count() > MAX_CHARS {
        return Err(ApiError::BadRequest("bad_text"));
    }
    let to = stored_uuid(&msg.to).ok_or(ApiError::BadRequest("bad_uuid"))?;
    if !state.message_limit.allow(&player.uuid) {
        return Err(ApiError::TooMany);
    }
    let mut db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    // The friendship is checked in the same transaction as the insert: an unfriend or a block
    // in between can't let one through.
    let tx = db.transaction()?;
    if !mutual(&tx, &player.uuid, &to)? || blocked_either(&tx, &player.uuid, &to)? {
        return Err(ApiError::BadRequest("not_friends"));
    }
    let waiting: i64 = tx.query_row(
        "SELECT COUNT(*) FROM messages WHERE sender = ?1",
        [&player.uuid],
        |r| r.get(0),
    )?;
    if waiting >= MAX_WAITING {
        return Err(ApiError::BadRequest("too_many_waiting"));
    }
    tx.execute(
        "INSERT OR IGNORE INTO messages (id, sender, recipient, body, created) VALUES (?1, ?2, ?3, ?4, ?5)",
        params![msg.id, player.uuid, to, text, now()],
    )?;
    tx.commit()?;
    drop(db);
    state.live.notify(&to, Hint::Message);
    Ok(StatusCode::NO_CONTENT)
}

#[derive(Serialize)]
pub struct Incoming {
    id: String,
    /// The sender, without dashes.
    from: String,
    text: String,
    /// Seconds since 1970, as the server got it.
    sent: i64,
}

#[derive(Serialize)]
pub struct Waiting {
    messages: Vec<Incoming>,
}

/// `GET /v1/messages`: what waits for the player, oldest first. Stays until acknowledged.
pub async fn waiting(
    State(state): State<Arc<AppState>>,
    player: Player,
) -> ApiResult<Json<Waiting>> {
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let mut q = db.prepare_cached(
        "SELECT id, sender, body, created FROM messages WHERE recipient = ?1
         ORDER BY created, rowid LIMIT ?2",
    )?;
    let messages = q
        .query_map(params![player.uuid, PAGE], |r| {
            let from: String = r.get(1)?;
            Ok(Incoming {
                id: r.get(0)?,
                from: simple_uuid(&from).unwrap_or(from),
                text: r.get(2)?,
                sent: r.get(3)?,
            })
        })?
        .collect::<Result<_, _>>()?;
    Ok(Json(Waiting { messages }))
}

#[derive(Deserialize)]
pub struct Ack {
    ids: Vec<String>,
}

/// `POST /v1/messages/ack {ids}`: the launcher has saved these; the server forgets them.
pub async fn ack(
    State(state): State<Arc<AppState>>,
    player: Player,
    Json(ack): Json<Ack>,
) -> ApiResult<StatusCode> {
    if ack.ids.len() > PAGE as usize {
        return Err(ApiError::BadRequest("too_many_ids"));
    }
    let mut db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let tx = db.transaction()?;
    for id in &ack.ids {
        tx.execute(
            "DELETE FROM messages WHERE id = ?1 AND recipient = ?2",
            params![id, player.uuid],
        )?;
    }
    tx.commit()?;
    Ok(StatusCode::NO_CONTENT)
}
