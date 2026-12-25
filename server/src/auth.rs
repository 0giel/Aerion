//! Signing in with a Minecraft account, sessions and "delete my data".
//!
//! 1. `POST /v1/login/start` gives a one-time `nonce` (valid 2 minutes).
//! 2. The launcher works out the server id itself with [`server_id`] (from its own copy of the
//!    server's host, never from anything this server sends) and tells Mojang it is joining with
//!    it (`session/minecraft/join`, with the player's own token; this server never sees it).
//!    Because the id carries the `aerion-login-v1` prefix and our host, a dishonest server can't
//!    make the launcher vouch for the player on a real game server.
//! 3. `POST /v1/login/finish {name, nonce}`: this server asks Mojang (`hasJoined`) and, if Mojang
//!    confirms, answers with a session token. The UUID is the one Mojang gives.
//! 4. Later requests carry `Authorization: Bearer <token>`. Only a hash of the token is stored.

use std::collections::HashMap;
use std::net::SocketAddr;
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use axum::Json;
use axum::extract::{ConnectInfo, FromRequestParts, State};
use axum::http::request::Parts;
use axum::http::{HeaderMap, StatusCode};
use rusqlite::{OptionalExtension, params};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use crate::app::AppState;
use crate::error::{ApiError, ApiResult};
use crate::limits::client_ip;

/// Changes only together with the launcher: both work out the same id from it.
pub const LOGIN_PREFIX: &str = "aerion-login-v1";

/// The id both sides announce to Mojang: the first 40 hex digits of
/// SHA-256(`aerion-login-v1|<host>|<nonce>`).
pub fn server_id(host: &str, nonce: &str) -> String {
    let digest = Sha256::digest(format!("{LOGIN_PREFIX}|{host}|{nonce}"));
    hex::encode(digest)[..40].to_owned()
}

/// A UUID with or without dashes → 32 lower-case hex digits (as the launcher and the badge list
/// write it). The database keeps Mojang's dashed form.
pub fn simple_uuid(id: &str) -> Option<String> {
    let s: String = id.chars().filter(|&c| c != '-').collect();
    (s.len() == 32 && s.bytes().all(|b| b.is_ascii_hexdigit())).then(|| s.to_ascii_lowercase())
}

/// A UUID from a request (with or without dashes) in the form the database keeps (dashed).
pub fn stored_uuid(id: &str) -> Option<String> {
    simple_uuid(id).and_then(|s| crate::mojang::dashed(&s))
}

/// Seconds since 1970, as stored in the database.
pub fn now() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |d| d.as_secs() as i64)
}

fn random_hex(bytes: usize) -> String {
    let mut buf = vec![0u8; bytes];
    getrandom::fill(&mut buf).expect("system randomness");
    hex::encode(buf)
}

fn token_hash(token: &str) -> Vec<u8> {
    Sha256::digest(token.as_bytes()).to_vec()
}

/// One-time nonces waiting for `finish`. Kept in memory: a restart only means signing in again.
pub struct Challenges {
    ttl: Duration,
    open: Mutex<HashMap<String, Instant>>,
}

impl Challenges {
    pub fn new(ttl: Duration) -> Self {
        Self {
            ttl,
            open: Mutex::new(HashMap::new()),
        }
    }

    fn issue(&self) -> String {
        let nonce = random_hex(16);
        let mut open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        let now = Instant::now();
        open.retain(|_, at| now.duration_since(*at) < self.ttl);
        open.insert(nonce.clone(), now);
        nonce
    }

    /// True once for a nonce that was issued and hasn't expired; it can't be used again.
    fn take(&self, nonce: &str) -> bool {
        let mut open = self.open.lock().unwrap_or_else(|e| e.into_inner());
        open.remove(nonce).is_some_and(|at| at.elapsed() < self.ttl)
    }
}

fn valid_name(name: &str) -> bool {
    (1..=16).contains(&name.len()) && name.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_')
}

#[derive(Serialize)]
pub struct Started {
    nonce: String,
}

pub async fn login_start(
    State(state): State<Arc<AppState>>,
    ConnectInfo(peer): ConnectInfo<SocketAddr>,
    headers: HeaderMap,
) -> ApiResult<Json<Started>> {
    if !state
        .login_limit
        .allow(&client_ip(peer, &headers).to_string())
    {
        return Err(ApiError::TooMany);
    }
    Ok(Json(Started {
        nonce: state.challenges.issue(),
    }))
}

#[derive(Deserialize)]
pub struct Finish {
    name: String,
    nonce: String,
}

#[derive(Serialize)]
pub struct Session {
    token: String,
    uuid: String,
    name: String,
    /// Seconds since 1970.
    expires: i64,
}

pub async fn login_finish(
    State(state): State<Arc<AppState>>,
    ConnectInfo(peer): ConnectInfo<SocketAddr>,
    headers: HeaderMap,
    Json(req): Json<Finish>,
) -> ApiResult<Json<Session>> {
    if !state
        .login_limit
        .allow(&client_ip(peer, &headers).to_string())
    {
        return Err(ApiError::TooMany);
    }
    if !valid_name(&req.name) {
        return Err(ApiError::BadRequest("bad_name"));
    }
    if !state.challenges.take(&req.nonce) {
        return Err(ApiError::Unauthorized);
    }
    let id = server_id(&state.public_host, &req.nonce);
    let profile = state
        .mojang
        .has_joined(&req.name, &id)
        .await?
        .ok_or(ApiError::Unauthorized)?;

    let token = random_hex(32);
    let (now, expires) = (now(), now() + state.session_ttl.as_secs() as i64);
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    if crate::moderation::banned(&db, &profile.uuid)? {
        return Err(ApiError::Banned);
    }
    db.execute(
        "INSERT INTO accounts (uuid, name, created, last_seen) VALUES (?1, ?2, ?3, ?3)
         ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, last_seen = excluded.last_seen",
        params![profile.uuid, profile.name, now],
    )?;
    db.execute(
        "INSERT INTO sessions (token_hash, uuid, created, expires) VALUES (?1, ?2, ?3, ?4)",
        params![token_hash(&token), profile.uuid, now, expires],
    )?;
    tracing::info!(uuid = %profile.uuid, "signed in");
    Ok(Json(Session {
        token,
        uuid: profile.uuid,
        name: profile.name,
        expires,
    }))
}

/// A signed-in player, taken from `Authorization: Bearer <token>`. Rejects missing, unknown,
/// expired and revoked sessions, and an account over its request limit.
pub struct Player {
    pub uuid: String,
    pub name: String,
    token_hash: Vec<u8>,
}

impl FromRequestParts<Arc<AppState>> for Player {
    type Rejection = ApiError;

    async fn from_request_parts(parts: &mut Parts, state: &Arc<AppState>) -> ApiResult<Self> {
        let token = parts
            .headers
            .get("authorization")
            .and_then(|v| v.to_str().ok())
            .and_then(|v| v.strip_prefix("Bearer "))
            .ok_or(ApiError::Unauthorized)?;
        let hash = token_hash(token.trim());
        let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
        let (uuid, name): (String, String) = db
            .query_row(
                "SELECT a.uuid, a.name FROM sessions s JOIN accounts a ON a.uuid = s.uuid
                 WHERE s.token_hash = ?1 AND s.expires > ?2
                   AND NOT EXISTS (SELECT 1 FROM bans b WHERE b.uuid = a.uuid)",
                params![hash, now()],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()?
            .ok_or(ApiError::Unauthorized)?;
        if !state.account_limit.allow(&uuid) {
            return Err(ApiError::TooMany);
        }
        db.execute(
            "UPDATE accounts SET last_seen = ?1 WHERE uuid = ?2",
            params![now(), uuid],
        )?;
        Ok(Player {
            uuid,
            name,
            token_hash: hash,
        })
    }
}

#[derive(Serialize)]
pub struct Me {
    uuid: String,
    name: String,
    /// The saved badge choice (`none` = hidden), `null` = the list's first.
    badge: Option<String>,
}

pub async fn me(State(state): State<Arc<AppState>>, player: Player) -> ApiResult<Json<Me>> {
    let badge = crate::badges::mine(&state, &player.uuid)?;
    Ok(Json(Me {
        uuid: player.uuid,
        name: player.name,
        badge,
    }))
}

/// Ends this session only (other devices stay signed in).
pub async fn logout(State(state): State<Arc<AppState>>, player: Player) -> ApiResult<StatusCode> {
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    db.execute(
        "DELETE FROM sessions WHERE token_hash = ?1",
        params![player.token_hash],
    )?;
    drop(db);
    // Its open streams can't tell sessions apart; they end and the other computers reconnect.
    state.live.close(&player.uuid);
    Ok(StatusCode::NO_CONTENT)
}

/// "Delete my data": the account and everything that points at it.
pub async fn delete_me(
    State(state): State<Arc<AppState>>,
    player: Player,
) -> ApiResult<StatusCode> {
    let mut db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let tx = db.transaction()?;
    // What others keep pointing at this player (no foreign key there): invites to them and
    // messages waiting for them. Blocks against them stay.
    tx.execute("DELETE FROM friends WHERE other = ?1", params![player.uuid])?;
    tx.execute(
        "DELETE FROM messages WHERE recipient = ?1",
        params![player.uuid],
    )?;
    tx.execute("DELETE FROM accounts WHERE uuid = ?1", params![player.uuid])?;
    tx.commit()?;
    drop(db);
    state.live.close(&player.uuid);
    tracing::info!(uuid = %player.uuid, "account deleted");
    Ok(StatusCode::NO_CONTENT)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn server_id_is_fixed_and_bound_to_the_host() {
        let a = server_id("aerion.example", "abc");
        assert_eq!(a.len(), 40);
        assert_eq!(a, server_id("aerion.example", "abc"));
        assert_ne!(a, server_id("other.example", "abc"));
        // The launcher's test has the same value: both sides must agree.
        assert_eq!(a, "25303ea2e48bb1b1bf41923ba70c29b0bd384ddd");
    }

    #[test]
    fn a_nonce_works_once_and_not_after_it_expires() {
        let c = Challenges::new(Duration::from_secs(60));
        let n = c.issue();
        assert!(c.take(&n));
        assert!(!c.take(&n));
        assert!(!c.take("never-issued"));
        let expired = Challenges::new(Duration::ZERO);
        let n = expired.issue();
        assert!(!expired.take(&n));
    }

    #[test]
    fn checks_names() {
        assert!(valid_name("Steve_01"));
        assert!(!valid_name(""));
        assert!(!valid_name("way_too_long_name_x"));
        assert!(!valid_name("bad name"));
    }
}
