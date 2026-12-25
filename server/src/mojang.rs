//! The one question asked of Mojang's session server: did this player just announce that they
//! are joining the server with this id? (`hasJoined`, the same check every game server makes.)

use std::time::Duration;

use serde::Deserialize;

use crate::error::{ApiError, ApiResult};

pub const SESSION_SERVER: &str = "https://sessionserver.mojang.com";

/// A confirmed player. The UUID comes from Mojang, never from the request.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Profile {
    /// With dashes, e.g. `069a79f4-44e9-4726-a5be-fca90e38aaf5`.
    pub uuid: String,
    pub name: String,
}

pub struct Mojang {
    base: String,
    http: reqwest::Client,
}

#[derive(Deserialize)]
struct Joined {
    id: String,
    name: String,
}

impl Mojang {
    /// `base` is [`SESSION_SERVER`], or a stand-in in tests.
    pub fn new(base: &str) -> Self {
        // rustls needs one crypto provider; installing it twice is harmless. *ring*, as in the
        // launcher: rustls marks it deprecated only for lacking post-quantum key exchange.
        #[allow(deprecated)]
        let _ = rustls::crypto::ring::default_provider().install_default();
        Self {
            base: base.trim_end_matches('/').to_owned(),
            http: reqwest::Client::builder()
                .timeout(Duration::from_secs(8))
                .user_agent(concat!("aerion-server/", env!("CARGO_PKG_VERSION")))
                .build()
                .expect("HTTP client"),
        }
    }

    /// The player if Mojang confirms the join, `None` if it doesn't (HTTP 204).
    pub async fn has_joined(&self, name: &str, server_id: &str) -> ApiResult<Option<Profile>> {
        let res = self
            .http
            .get(format!("{}/session/minecraft/hasJoined", self.base))
            .query(&[("username", name), ("serverId", server_id)])
            .send()
            .await
            .map_err(|_| ApiError::MojangDown)?;
        match res.status().as_u16() {
            200 => {
                let j: Joined = res.json().await.map_err(|_| ApiError::MojangDown)?;
                let uuid = dashed(&j.id).ok_or(ApiError::MojangDown)?;
                Ok(Some(Profile { uuid, name: j.name }))
            }
            204 => Ok(None),
            _ => Err(ApiError::MojangDown),
        }
    }
}

/// `069a79f444e94726a5befca90e38aaf5` → `069a79f4-44e9-4726-a5be-fca90e38aaf5`.
pub fn dashed(id: &str) -> Option<String> {
    if id.len() != 32 || !id.bytes().all(|b| b.is_ascii_hexdigit()) {
        return None;
    }
    let id = id.to_ascii_lowercase();
    Some(format!(
        "{}-{}-{}-{}-{}",
        &id[..8],
        &id[8..12],
        &id[12..16],
        &id[16..20],
        &id[20..]
    ))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn adds_dashes_to_mojang_ids() {
        assert_eq!(
            dashed("069A79F444E94726A5BEFCA90E38AAF5").as_deref(),
            Some("069a79f4-44e9-4726-a5be-fca90e38aaf5")
        );
        assert_eq!(dashed("short"), None);
    }
}
