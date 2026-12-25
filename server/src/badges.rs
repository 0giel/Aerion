//! Badges: which ones a player has comes from `data/badges.json` in the Aerion repository (edited
//! by hand); this server only keeps which of their own badges a player shows, or that they hide
//! it. The launcher merges the choices into the list, so the game needs nothing new.

use std::collections::{BTreeMap, HashMap};
use std::sync::{Arc, RwLock};
use std::time::Duration;

use axum::Json;
use axum::extract::{ConnectInfo, State};
use axum::http::{HeaderMap, StatusCode, header};
use axum::response::IntoResponse;
use serde::Deserialize;

use crate::app::AppState;
use crate::auth::{Player, now, simple_uuid};
use crate::error::{ApiError, ApiResult};

pub const LIST_URL: &str = "https://raw.githubusercontent.com/0giel/Aerion/main/data/badges.json";
/// How often the list is fetched again.
pub const REFRESH: Duration = Duration::from_secs(10 * 60);
/// Hiding one's badge: others see none.
pub const NONE: &str = "none";
const MAX_PLAYERS: usize = 10_000;
const MAX_BADGES: usize = 8;

/// Who owns which badges (UUID without dashes, lower case → badge ids in the list's order).
/// `None` until the list has been read once; afterwards the last good copy stays.
#[derive(Default, Clone)]
pub struct BadgeList(Arc<RwLock<Option<Owners>>>);

/// UUID without dashes → badge ids.
pub type Owners = HashMap<String, Vec<String>>;

impl BadgeList {
    pub fn owned(&self, uuid: &str) -> Option<Vec<String>> {
        let list = self.0.read().unwrap_or_else(|e| e.into_inner());
        list.as_ref()
            .map(|m| m.get(uuid).cloned().unwrap_or_default())
    }

    pub fn loaded(&self) -> bool {
        self.0.read().unwrap_or_else(|e| e.into_inner()).is_some()
    }

    pub fn set(&self, map: Owners) {
        *self.0.write().unwrap_or_else(|e| e.into_inner()) = Some(map);
    }
}

#[derive(Deserialize)]
struct ListFile {
    players: Vec<ListPlayer>,
}

/// One player in `badges.json`: `badge` for one, `badges` for several.
#[derive(Deserialize)]
struct ListPlayer {
    uuid: String,
    #[serde(default)]
    badge: Option<String>,
    #[serde(default)]
    badges: Vec<String>,
}

/// A badge id as the list and the game use it (also keeps `none` and junk out).
pub fn valid_id(id: &str) -> bool {
    (1..=24).contains(&id.len()) && id.chars().all(|c| c.is_ascii_alphanumeric()) && id != NONE
}

/// The same rules as the launcher: malformed UUIDs and badge ids are skipped.
pub fn parse(bytes: &[u8]) -> Option<Owners> {
    let file: ListFile = serde_json::from_slice(bytes).ok()?;
    let mut map = HashMap::new();
    for p in file.players.into_iter().take(MAX_PLAYERS) {
        let Some(uuid) = simple_uuid(&p.uuid) else {
            continue;
        };
        let mut ids: Vec<String> = Vec::new();
        for b in p.badge.into_iter().chain(p.badges) {
            if valid_id(&b) && !ids.contains(&b) && ids.len() < MAX_BADGES {
                ids.push(b);
            }
        }
        if !ids.is_empty() {
            map.insert(uuid, ids);
        }
    }
    Some(map)
}

/// Fetches the list now and then for as long as the server runs; a failed fetch keeps the last.
pub async fn keep_fresh(state: Arc<AppState>, url: String) {
    loop {
        match fetch(&state.http, &url).await {
            Some(map) => state.badges.set(map),
            None => tracing::warn!("badges: list not available, keeping the last copy"),
        }
        tokio::time::sleep(REFRESH).await;
    }
}

async fn fetch(http: &reqwest::Client, url: &str) -> Option<Owners> {
    let res = http.get(url).send().await.ok()?;
    if !res.status().is_success() {
        return None;
    }
    parse(&res.bytes().await.ok()?)
}

#[derive(Deserialize)]
pub struct Choice {
    /// One of the player's badges, `none` to hide it, or `auto` for the list's first.
    badge: String,
}

/// `PUT /v1/me/badge`.
pub async fn set_mine(
    State(state): State<Arc<AppState>>,
    player: Player,
    Json(choice): Json<Choice>,
) -> ApiResult<StatusCode> {
    let uuid = simple_uuid(&player.uuid).ok_or(ApiError::Internal("stored uuid".into()))?;
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    if choice.badge == "auto" {
        db.execute("DELETE FROM badge_choices WHERE uuid = ?1", [&player.uuid])?;
        return Ok(StatusCode::NO_CONTENT);
    }
    if choice.badge != NONE {
        let owned = state.badges.owned(&uuid).ok_or(ApiError::Unavailable)?;
        if !owned.contains(&choice.badge) {
            return Err(ApiError::BadRequest("not_your_badge"));
        }
    }
    db.execute(
        "INSERT INTO badge_choices (uuid, badge, updated) VALUES (?1, ?2, ?3)
         ON CONFLICT(uuid) DO UPDATE SET badge = excluded.badge, updated = excluded.updated",
        rusqlite::params![player.uuid, choice.badge, now()],
    )?;
    Ok(StatusCode::NO_CONTENT)
}

/// The player's saved choice, if any (for `GET /v1/me`).
pub fn mine(state: &AppState, dashed_uuid: &str) -> ApiResult<Option<String>> {
    let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
    let mut q = db.prepare_cached("SELECT badge FROM badge_choices WHERE uuid = ?1")?;
    let mut rows = q.query([dashed_uuid])?;
    Ok(match rows.next()? {
        Some(r) => Some(r.get(0)?),
        None => None,
    })
}

/// `GET /v1/badges` (public): `{"choices": {uuid without dashes: badge id or "none"}}`, only
/// choices that still match the list. A few players have badges, so it is one small answer.
pub async fn choices(
    State(state): State<Arc<AppState>>,
    ConnectInfo(peer): ConnectInfo<std::net::SocketAddr>,
    headers: HeaderMap,
) -> ApiResult<impl IntoResponse> {
    let ip = crate::limits::client_ip(peer, &headers);
    if !state.public_limit.allow(&ip.to_string()) {
        return Err(ApiError::TooMany);
    }
    let saved: Vec<(String, String)> = {
        let db = state.db.lock().unwrap_or_else(|e| e.into_inner());
        let mut q = db.prepare_cached("SELECT uuid, badge FROM badge_choices")?;
        q.query_map([], |r| Ok((r.get(0)?, r.get(1)?)))?
            .collect::<Result<_, _>>()?
    };
    let mut out = BTreeMap::new();
    for (dashed, badge) in saved {
        let Some(uuid) = simple_uuid(&dashed) else {
            continue;
        };
        let Some(owned) = state.badges.owned(&uuid) else {
            continue;
        };
        if !owned.is_empty() && (badge == NONE || owned.contains(&badge)) {
            out.insert(uuid, badge);
        }
    }
    Ok((
        [(header::CACHE_CONTROL, "public, max-age=60")],
        Json(serde_json::json!({ "choices": out })),
    ))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_like_the_launcher() {
        let map = parse(
            br#"{"players":[
                {"uuid":"B2813A7B-BBA3-4B00-AE62-4A6BDAD17A91","badge":"creator","badges":["tester","creator","bad id","none"]},
                {"uuid":"nope","badge":"tester"}
            ]}"#,
        )
        .unwrap();
        assert_eq!(map.len(), 1);
        assert_eq!(
            map["b2813a7bbba34b00ae624a6bdad17a91"],
            ["creator", "tester"]
        );
        assert!(parse(b"<html>").is_none());
    }
}
