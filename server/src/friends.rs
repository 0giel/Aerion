//! Friends for the chat: a player invites another by UUID (the launcher looks the name up), the
//! other accepts by inviting back. Only players who both did that can write to each other.
//!
//! `friends(owner, other)` says "owner wants other as a friend"; a pair in both directions is a
//! friendship, one direction an invite. Invites can name players who were never here (the answer
//! is the same either way, so nobody learns who uses Aerion). Blocking removes the friendship,
//! the invites and the waiting messages both ways, and stops new ones from the blocked player.

use std::sync::Arc;

use axum::Json;
use axum::extract::{Path, State};
use axum::http::StatusCode;
use rusqlite::{Connection, OptionalExtension, params};
use serde::Serialize;

use crate::app::AppState;
use crate::auth::{Player, now, simple_uuid, stored_uuid};
use crate::error::{ApiError, ApiResult};
use crate::live::Hint;

/// Invites a player may have waiting for an answer at once.
const MAX_OUTGOING: i64 = 50;
/// Friends a player may have.
const MAX_FRIENDS: i64 = 200;
/// An unanswered invite goes after this many days.
pub const INVITE_DAYS: i64 = 30;

#[derive(Serialize)]
pub struct Person {
    /// Without dashes, as the launcher writes it.
    uuid: String,
    /// The name the player had when last signed in here; `null` for an invite to someone who
    /// hasn't been here (the launcher knows the name it looked up).
    name: Option<String>,
    /// Whether they are here right now. Only for friends: an invite learns nothing.
    #[serde(skip_serializing_if = "Option::is_none")]
    online: Option<bool>,
}

#[derive(Serialize)]
pub struct Friends {
    friends: Vec<Person>,
    /// Invites to the player, waiting for an answer.
    incoming: Vec<Person>,
    /// The player's own invites, waiting.
    outgoing: Vec<Person>,
    /// Players this one blocked.
    blocked: Vec<String>,
}

/// Whether `a` and `b` are friends (both directions present).
pub fn mutual(db: &Connection, a: &str, b: &str) -> rusqlite::Result<bool> {
    db.query_row(
        "SELECT COUNT(*) FROM friends WHERE (owner = ?1 AND other = ?2) OR (owner = ?2 AND other = ?1)",
        params![a, b],
        |r| r.get::<_, i64>(0),
    )
    .map(|n| n == 2)
}

/// Whether either of the two blocked the other.
pub fn blocked_either(db: &Connection, a: &str, b: &str) -> rusqlite::Result<bool> {
    db.query_row(
        "SELECT EXISTS(SELECT 1 FROM blocks WHERE (owner = ?1 AND other = ?2) OR (owner = ?2 AND other = ?1))",
        params![a, b],
        |r| r.get(0),
    )
}

/// Tells the player's friends that they came or went.
pub fn tell(state: &AppState, uuid: &str) {
    let friends = || -> rusqlite::Result<Vec<String>> {
        let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
        let mut q = db.prepare_cached(
            "SELECT f.other FROM friends f
             JOIN friends back ON back.owner = f.other AND back.other = f.owner
             WHERE f.owner = ?1",
        )?;
        q.query_map([uuid], |r| r.get(0))?.collect()
    };
    match friends() {
        Ok(friends) => friends
            .iter()
            .for_each(|f| state.live.notify(f, Hint::Friends)),
        Err(e) => tracing::warn!(error = %e, "friends not told"),
    }
}

fn person(uuid: String, name: Option<String>) -> Person {
    Person {
        uuid: simple_uuid(&uuid).unwrap_or(uuid),
        name,
        online: None,
    }
}

fn target(uuid: &str, player: &Player) -> ApiResult<String> {
    let other = stored_uuid(uuid).ok_or(ApiError::BadRequest("bad_uuid"))?;
    if other == player.uuid {
        return Err(ApiError::BadRequest("yourself"));
    }
    Ok(other)
}

/// `GET /v1/friends`.
pub async fn list(State(state): State<Arc<AppState>>, player: Player) -> ApiResult<Json<Friends>> {
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let me = &player.uuid;
    let people = |sql: &str| -> ApiResult<Vec<Person>> {
        let mut q = db.prepare_cached(sql)?;
        let rows = q.query_map([me], |r| Ok(person(r.get(0)?, r.get(1)?)))?;
        Ok(rows.collect::<Result<_, _>>()?)
    };
    let mut friends = people(
        "SELECT f.other, a.name FROM friends f
         JOIN friends back ON back.owner = f.other AND back.other = f.owner
         LEFT JOIN accounts a ON a.uuid = f.other
         WHERE f.owner = ?1 ORDER BY a.name COLLATE NOCASE",
    )?;
    for f in &mut friends {
        f.online = stored_uuid(&f.uuid).map(|u| state.live.online(&u));
    }
    let incoming = people(
        "SELECT f.owner, a.name FROM friends f JOIN accounts a ON a.uuid = f.owner
         WHERE f.other = ?1
           AND NOT EXISTS (SELECT 1 FROM friends back WHERE back.owner = f.other AND back.other = f.owner)
         ORDER BY f.created DESC",
    )?;
    let outgoing = people(
        "SELECT f.other, a.name FROM friends f LEFT JOIN accounts a ON a.uuid = f.other
         WHERE f.owner = ?1
           AND NOT EXISTS (SELECT 1 FROM friends back WHERE back.owner = f.other AND back.other = f.owner)
         ORDER BY f.created DESC",
    )?;
    let mut q = db.prepare_cached("SELECT other FROM blocks WHERE owner = ?1")?;
    let blocked = q
        .query_map([me], |r| r.get::<_, String>(0))?
        .filter_map(|r| r.ok())
        .map(|u| simple_uuid(&u).unwrap_or(u))
        .collect();
    Ok(Json(Friends {
        friends,
        incoming,
        outgoing,
        blocked,
    }))
}

/// `PUT /v1/friends/{uuid}`: invite, or accept the other's invite. A player who blocked this one
/// gets nothing, but the answer is the same.
pub async fn add(
    State(state): State<Arc<AppState>>,
    player: Player,
    Path(uuid): Path<String>,
) -> ApiResult<StatusCode> {
    let other = target(&uuid, &player)?;
    if !state.invite_limit.allow(&player.uuid) {
        return Err(ApiError::TooMany);
    }
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let me = &player.uuid;
    let i_blocked: bool = db.query_row(
        "SELECT EXISTS(SELECT 1 FROM blocks WHERE owner = ?1 AND other = ?2)",
        params![me, other],
        |r| r.get(0),
    )?;
    if i_blocked {
        return Err(ApiError::BadRequest("blocked"));
    }
    let already: bool = db.query_row(
        "SELECT EXISTS(SELECT 1 FROM friends WHERE owner = ?1 AND other = ?2)",
        params![me, other],
        |r| r.get(0),
    )?;
    if already {
        return Ok(StatusCode::NO_CONTENT);
    }
    let (outgoing, friends): (i64, i64) = db.query_row(
        "SELECT
           SUM(NOT EXISTS (SELECT 1 FROM friends b WHERE b.owner = f.other AND b.other = f.owner)),
           SUM(EXISTS (SELECT 1 FROM friends b WHERE b.owner = f.other AND b.other = f.owner))
         FROM friends f WHERE f.owner = ?1",
        [me],
        |r| {
            Ok((
                r.get::<_, Option<i64>>(0)?.unwrap_or(0),
                r.get::<_, Option<i64>>(1)?.unwrap_or(0),
            ))
        },
    )?;
    if outgoing >= MAX_OUTGOING || friends >= MAX_FRIENDS {
        return Err(ApiError::BadRequest("too_many_friends"));
    }
    // Blocked by the other: look the same, store nothing.
    let they_blocked: bool = db.query_row(
        "SELECT EXISTS(SELECT 1 FROM blocks WHERE owner = ?1 AND other = ?2)",
        params![other, me],
        |r| r.get(0),
    )?;
    if they_blocked {
        return Ok(StatusCode::NO_CONTENT);
    }
    db.execute(
        "INSERT INTO friends (owner, other, created) VALUES (?1, ?2, ?3)",
        params![me, other, now()],
    )?;
    drop(db);
    state.live.notify(&other, Hint::Friends);
    state.live.notify(me, Hint::Friends);
    Ok(StatusCode::NO_CONTENT)
}

/// `DELETE /v1/friends/{uuid}`: end the friendship, take back an invite or turn one down.
pub async fn remove(
    State(state): State<Arc<AppState>>,
    player: Player,
    Path(uuid): Path<String>,
) -> ApiResult<StatusCode> {
    let other = target(&uuid, &player)?;
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    unfriend(&db, &player.uuid, &other)?;
    drop(db);
    state.live.notify(&other, Hint::Friends);
    state.live.notify(&player.uuid, Hint::Friends);
    Ok(StatusCode::NO_CONTENT)
}

fn unfriend(db: &Connection, a: &str, b: &str) -> rusqlite::Result<()> {
    db.execute(
        "DELETE FROM friends WHERE (owner = ?1 AND other = ?2) OR (owner = ?2 AND other = ?1)",
        params![a, b],
    )?;
    Ok(())
}

/// `PUT /v1/blocks/{uuid}`.
pub async fn block(
    State(state): State<Arc<AppState>>,
    player: Player,
    Path(uuid): Path<String>,
) -> ApiResult<StatusCode> {
    let other = target(&uuid, &player)?;
    let mut db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let tx = db.transaction()?;
    tx.execute(
        "INSERT OR IGNORE INTO blocks (owner, other, created) VALUES (?1, ?2, ?3)",
        params![player.uuid, other, now()],
    )?;
    unfriend(&tx, &player.uuid, &other)?;
    tx.execute(
        "DELETE FROM messages WHERE (sender = ?1 AND recipient = ?2) OR (sender = ?2 AND recipient = ?1)",
        params![player.uuid, other],
    )?;
    tx.commit()?;
    drop(db);
    state.live.notify(&other, Hint::Friends);
    state.live.notify(&player.uuid, Hint::Friends);
    Ok(StatusCode::NO_CONTENT)
}

/// `DELETE /v1/blocks/{uuid}`.
pub async fn unblock(
    State(state): State<Arc<AppState>>,
    player: Player,
    Path(uuid): Path<String>,
) -> ApiResult<StatusCode> {
    let other = target(&uuid, &player)?;
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    db.execute(
        "DELETE FROM blocks WHERE owner = ?1 AND other = ?2",
        params![player.uuid, other],
    )?;
    Ok(StatusCode::NO_CONTENT)
}

/// The name of an account here, if it has one (for reports).
pub fn name_of(db: &Connection, uuid: &str) -> rusqlite::Result<Option<String>> {
    db.query_row("SELECT name FROM accounts WHERE uuid = ?1", [uuid], |r| {
        r.get(0)
    })
    .optional()
}
