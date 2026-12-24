//! The Aerion server (`server/` in the repository): sign-in with the Minecraft account and the
//! badge a player shows to others. Its address is here and only here.
//!
//! Sign-in works like joining a server: the server hands out a nonce, the launcher announces
//! "joined" for an id made from it to Mojang, and the server asks Mojang whether that is true.
//! The Microsoft and Minecraft tokens never leave this computer; the server's own session token
//! is kept in the keyring ([`crate::accounts::Accounts::aerion_session`]).
//!
//! The server being down never holds anything up: every call has a short timeout and callers
//! treat an error as "not now".

use std::collections::BTreeMap;
use std::time::Duration;

use serde::Deserialize;
use serde_json::json;
use sha2::{Digest, Sha256};

use crate::error::{Error, Result};
use crate::net::client::{Http, check};

pub mod chat;
pub mod history;
pub mod live;
pub mod session;

pub use session::Signer;

/// The public host. Part of every sign-in id, so it must match the server's `--public-host`.
const HOST: &str = "aerion-serwer.tail322e4f.ts.net";
/// Mojang's session server, where the launcher announces the join.
const MOJANG_SESSION: &str = "https://sessionserver.mojang.com";
/// Changes only together with the server (`server/src/auth.rs`).
const LOGIN_PREFIX: &str = "aerion-login-v1";
pub(crate) const TIMEOUT: Duration = Duration::from_secs(8);

/// Where the server is. Debug builds take `AERION_SERVER_URL` (e.g. `http://127.0.0.1:8099`, for
/// a test server) and `AERION_SERVER_HOST`; release builds always use the real one.
#[derive(Debug, Clone)]
pub struct Server {
    pub base: String,
    pub host: String,
    pub mojang: String,
}

impl Server {
    pub fn current() -> Self {
        let dev = |k: &str| {
            cfg!(debug_assertions)
                .then(|| std::env::var(k).ok())
                .flatten()
        };
        Self {
            base: dev("AERION_SERVER_URL").unwrap_or_else(|| format!("https://{HOST}")),
            host: dev("AERION_SERVER_HOST").unwrap_or_else(|| HOST.to_owned()),
            mojang: dev("AERION_MOJANG_SESSION").unwrap_or_else(|| MOJANG_SESSION.to_owned()),
        }
    }

    pub(crate) fn url(&self, path: &str) -> String {
        format!("{}{path}", self.base.trim_end_matches('/'))
    }
}

/// The id both sides announce to Mojang: the first 40 hex digits of
/// SHA-256(`aerion-login-v1|<host>|<nonce>`). Worked out here, never taken from the server.
pub fn server_id(host: &str, nonce: &str) -> String {
    let digest = Sha256::digest(format!("{LOGIN_PREFIX}|{host}|{nonce}"));
    hex::encode(digest)[..40].to_owned()
}

/// Whether a call failed because the session is no longer valid (sign in again, once).
pub fn is_unauthorized(e: &Error) -> bool {
    matches!(e, Error::Http { status: 401, .. })
}

#[derive(Deserialize)]
struct Nonce {
    nonce: String,
}

#[derive(Deserialize)]
struct Signed {
    token: String,
}

/// Signs in with a Microsoft account's Minecraft token; returns the server's session token.
pub async fn sign_in(
    http: &Http,
    server: &Server,
    minecraft_token: &str,
    uuid: &str,
    name: &str,
) -> Result<String> {
    let c = http.client();
    let start = check(
        c.post(server.url("/v1/login/start"))
            .timeout(TIMEOUT)
            .send()
            .await?,
    )
    .await?;
    let Nonce { nonce } = start.json().await?;
    check(
        c.post(format!("{}/session/minecraft/join", server.mojang))
            .timeout(TIMEOUT)
            .json(&json!({
                "accessToken": minecraft_token,
                "selectedProfile": uuid.replace('-', ""),
                "serverId": server_id(&server.host, &nonce),
            }))
            .send()
            .await?,
    )
    .await?;
    let done = check(
        c.post(server.url("/v1/login/finish"))
            .timeout(TIMEOUT)
            .json(&json!({ "name": name, "nonce": nonce }))
            .send()
            .await?,
    )
    .await?;
    let Signed { token } = done.json().await?;
    Ok(token)
}

/// Saves which badge the player shows: one of theirs, `none` or `auto` (the list's first).
pub async fn set_badge(http: &Http, server: &Server, session: &str, badge: &str) -> Result<()> {
    check(
        http.client()
            .put(server.url("/v1/me/badge"))
            .timeout(TIMEOUT)
            .bearer_auth(session)
            .json(&json!({ "badge": badge }))
            .send()
            .await?,
    )
    .await?;
    Ok(())
}

/// "Delete my data": the account and everything the server keeps about it.
pub async fn delete_me(http: &Http, server: &Server, session: &str) -> Result<()> {
    check(
        http.client()
            .delete(server.url("/v1/me"))
            .timeout(TIMEOUT)
            .bearer_auth(session)
            .send()
            .await?,
    )
    .await?;
    Ok(())
}

#[derive(Deserialize)]
struct Choices {
    choices: BTreeMap<String, String>,
}

/// Every player's badge choice (UUID without dashes → badge id or `none`), from the public list.
pub async fn badge_choices(
    http: &Http,
    server: &Server,
    wait: Duration,
) -> Result<BTreeMap<String, String>> {
    let res = check(
        http.client()
            .get(server.url("/v1/badges"))
            .timeout(wait)
            .send()
            .await?,
    )
    .await?;
    let Choices { choices } = res.json().await?;
    Ok(choices)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn server_id_matches_the_server() {
        // The same value is in the server's test (`server/src/auth.rs`).
        assert_eq!(
            server_id("aerion.example", "abc"),
            "25303ea2e48bb1b1bf41923ba70c29b0bd384ddd"
        );
    }
}
