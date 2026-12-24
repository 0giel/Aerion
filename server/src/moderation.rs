//! Reports and bans. A player reports another with the messages they choose (the server doesn't
//! keep delivered messages, so the report carries them); the owner reads reports and bans
//! from the command line (`aerion-server reports`, `ban`, `unban`). A banned UUID can't sign in
//! or use a session, and deleting the account doesn't lift the ban.

use std::sync::Arc;

use axum::Json;
use axum::extract::State;
use axum::http::StatusCode;
use rusqlite::{Connection, params};
use serde::{Deserialize, Serialize};

use crate::app::AppState;
use crate::auth::{Player, now, stored_uuid};
use crate::error::{ApiError, ApiResult};

/// Reports one player may send a day.
const PER_DAY: i64 = 20;
/// Reports are kept this long for the owner to read.
pub const KEEP_DAYS: i64 = 180;

#[derive(Deserialize, Serialize)]
pub struct Quoted {
    /// Who wrote it, without dashes.
    from: String,
    text: String,
    sent: i64,
}

#[derive(Deserialize)]
pub struct Report {
    uuid: String,
    reason: String,
    #[serde(default)]
    messages: Vec<Quoted>,
}

/// `POST /v1/reports`.
pub async fn report(
    State(state): State<Arc<AppState>>,
    player: Player,
    Json(r): Json<Report>,
) -> ApiResult<StatusCode> {
    let reported = stored_uuid(&r.uuid).ok_or(ApiError::BadRequest("bad_uuid"))?;
    let reason = r.reason.trim();
    if reason.chars().count() > 500 || r.messages.len() > 50 {
        return Err(ApiError::BadRequest("too_long"));
    }
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let today: i64 = db.query_row(
        "SELECT COUNT(*) FROM reports WHERE reporter = ?1 AND created > ?2",
        params![player.uuid, now() - 86_400],
        |r| r.get(0),
    )?;
    if today >= PER_DAY {
        return Err(ApiError::TooMany);
    }
    let quoted =
        serde_json::to_string(&r.messages).map_err(|e| ApiError::Internal(e.to_string()))?;
    db.execute(
        "INSERT INTO reports (reporter, reported, reason, messages, created) VALUES (?1, ?2, ?3, ?4, ?5)",
        params![player.uuid, reported, reason, quoted, now()],
    )?;
    tracing::info!(reported = %reported, "report received");
    Ok(StatusCode::NO_CONTENT)
}

pub fn banned(db: &Connection, uuid: &str) -> rusqlite::Result<bool> {
    db.query_row(
        "SELECT EXISTS(SELECT 1 FROM bans WHERE uuid = ?1)",
        [uuid],
        |r| r.get(0),
    )
}

/// For `aerion-server ban`: the account's sessions end at once.
pub fn ban(db: &Connection, uuid: &str, reason: &str) -> rusqlite::Result<()> {
    db.execute(
        "INSERT INTO bans (uuid, reason, created) VALUES (?1, ?2, ?3)
         ON CONFLICT(uuid) DO UPDATE SET reason = excluded.reason",
        params![uuid, reason, now()],
    )?;
    db.execute("DELETE FROM sessions WHERE uuid = ?1", [uuid])?;
    Ok(())
}

pub fn unban(db: &Connection, uuid: &str) -> rusqlite::Result<()> {
    db.execute("DELETE FROM bans WHERE uuid = ?1", [uuid])?;
    Ok(())
}

/// For `aerion-server reports`: newest first, as readable lines.
pub fn list(db: &Connection) -> rusqlite::Result<Vec<String>> {
    let mut q = db.prepare(
        "SELECT r.id, r.created, r.reporter, ra.name, r.reported, rd.name, r.reason, r.messages
         FROM reports r
         LEFT JOIN accounts ra ON ra.uuid = r.reporter
         LEFT JOIN accounts rd ON rd.uuid = r.reported
         ORDER BY r.created DESC",
    )?;
    let rows = q.query_map([], |r| {
        Ok(format!(
            "#{} at {}: {} ({}) reported {} ({}): {}\n  messages: {}",
            r.get::<_, i64>(0)?,
            r.get::<_, i64>(1)?,
            r.get::<_, Option<String>>(3)?.unwrap_or_default(),
            r.get::<_, String>(2)?,
            r.get::<_, Option<String>>(5)?.unwrap_or_default(),
            r.get::<_, String>(4)?,
            r.get::<_, String>(6)?,
            r.get::<_, String>(7)?,
        ))
    })?;
    rows.collect()
}
