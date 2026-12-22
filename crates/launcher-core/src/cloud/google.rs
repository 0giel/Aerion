//! Google sign-in for the Drive: the OAuth client, tokens, refresh and revoke, and the
//! loopback sign-in flow.

use std::time::Duration;

use serde::Deserialize;
use tokio::net::TcpListener;
use tokio_util::sync::CancellationToken;

use crate::auth::msa::{accept_code, pkce_pair, random_b64};
use crate::error::{AuthError, Error, Result};
use crate::net::client::Http;

use super::*;

/// The launcher's OAuth client. Google's installed-app flow needs the secret too; it is not
/// confidential (every copy of a desktop app carries it) but stays out of the repository.
#[derive(Debug, Clone)]
pub struct GoogleApp {
    pub client_id: String,
    pub client_secret: String,
}

impl GoogleApp {
    /// From the environment, then the build. Debug builds also read the developer's
    /// `~/.config/aerion-signing/google-oauth.json` (the file Google Cloud Console gives).
    pub fn detect() -> Option<Self> {
        let pick = |run: Option<String>, built: Option<&str>| {
            run.or_else(|| built.map(str::to_owned))
                .map(|s| s.trim().to_owned())
                .filter(|s| !s.is_empty())
        };
        let id = pick(
            std::env::var("LAUNCHER_GOOGLE_CLIENT_ID").ok(),
            option_env!("LAUNCHER_GOOGLE_CLIENT_ID"),
        );
        let secret = pick(
            std::env::var("LAUNCHER_GOOGLE_CLIENT_SECRET").ok(),
            option_env!("LAUNCHER_GOOGLE_CLIENT_SECRET"),
        );
        if let (Some(client_id), Some(client_secret)) = (id, secret) {
            return Some(Self {
                client_id,
                client_secret,
            });
        }
        if cfg!(debug_assertions) {
            let file = directories::BaseDirs::new()?
                .home_dir()
                .join(".config/aerion-signing/google-oauth.json");
            return Self::from_console_json(&std::fs::read(file).ok()?);
        }
        None
    }

    /// The JSON Google Cloud Console downloads for a desktop client.
    pub fn from_console_json(bytes: &[u8]) -> Option<Self> {
        #[derive(Deserialize)]
        struct Inner {
            client_id: String,
            client_secret: String,
        }
        #[derive(Deserialize)]
        struct File {
            installed: Inner,
        }
        let f: File = serde_json::from_slice(bytes).ok()?;
        Some(Self {
            client_id: f.installed.client_id,
            client_secret: f.installed.client_secret,
        })
    }
}

/// Google's endpoints (tests point them at a local server).
#[derive(Debug, Clone)]
pub struct GoogleEndpoints {
    pub auth: String,
    pub token: String,
    pub revoke: String,
    pub api: String,
    pub upload: String,
}

impl Default for GoogleEndpoints {
    fn default() -> Self {
        Self {
            auth: "https://accounts.google.com/o/oauth2/v2/auth".into(),
            token: "https://oauth2.googleapis.com/token".into(),
            revoke: "https://oauth2.googleapis.com/revoke".into(),
            api: "https://www.googleapis.com/drive/v3".into(),
            upload: "https://www.googleapis.com/upload/drive/v3".into(),
        }
    }
}

#[derive(Debug, Clone)]
pub struct Tokens {
    pub access_token: String,
    pub refresh_token: String,
    /// Seconds the access token stays valid.
    pub expires_in: u64,
}

#[derive(Deserialize)]
pub(super) struct TokenResponse {
    access_token: String,
    #[serde(default)]
    refresh_token: Option<String>,
    #[serde(default)]
    expires_in: Option<u64>,
}

#[derive(Deserialize)]
pub(super) struct OAuthError {
    error: String,
    #[serde(default)]
    error_description: Option<String>,
}

pub(super) async fn token_request(
    http: &Http,
    ep: &GoogleEndpoints,
    form: &[(&str, &str)],
) -> Result<Tokens> {
    let resp = http.send(|c| c.post(&ep.token).form(form)).await?;
    let status = resp.status();
    let body = resp.bytes().await?;
    if !status.is_success() {
        return Err(match serde_json::from_slice::<OAuthError>(&body) {
            // Revoked, expired (7 days in testing mode) or the password changed.
            Ok(e) if e.error == "invalid_grant" => Error::CloudReconnect,
            Ok(e) if e.error == "access_denied" => AuthError::Declined.into(),
            Ok(e) => AuthError::OAuth {
                error: e.error,
                description: e.error_description,
            }
            .into(),
            Err(_) => Error::Http {
                status: status.as_u16(),
                url: ep.token.clone(),
                body: None,
            },
        });
    }
    let t: TokenResponse =
        serde_json::from_slice(&body).map_err(|e| Error::parse("token response", e))?;
    Ok(Tokens {
        access_token: t.access_token,
        refresh_token: t.refresh_token.unwrap_or_default(),
        expires_in: t.expires_in.unwrap_or(3600),
    })
}

/// A new access token from the stored refresh token.
pub async fn refresh(
    http: &Http,
    ep: &GoogleEndpoints,
    app: &GoogleApp,
    refresh_token: &str,
) -> Result<Tokens> {
    let mut t = token_request(
        http,
        ep,
        &[
            ("client_id", &app.client_id),
            ("client_secret", &app.client_secret),
            ("grant_type", "refresh_token"),
            ("refresh_token", refresh_token),
        ],
    )
    .await?;
    if t.refresh_token.is_empty() {
        t.refresh_token = refresh_token.to_owned();
    }
    Ok(t)
}

/// Best effort: tell Google the launcher no longer needs access.
pub async fn revoke(http: &Http, ep: &GoogleEndpoints, token: &str) {
    let _ = http
        .client()
        .post(&ep.revoke)
        .form(&[("token", token)])
        .timeout(Duration::from_secs(10))
        .send()
        .await;
}

/// A sign-in waiting for the browser to come back to the loopback port.
pub struct GoogleLogin {
    pub auth_url: String,
    redirect_uri: String,
    verifier: String,
    state: String,
    listeners: Vec<TcpListener>,
}

impl GoogleLogin {
    pub async fn start(ep: &GoogleEndpoints, app: &GoogleApp) -> Result<Self> {
        let listener = TcpListener::bind(("127.0.0.1", 0))
            .await
            .map_err(|e| Error::io("127.0.0.1", e))?;
        let port = listener
            .local_addr()
            .map_err(|e| Error::io("127.0.0.1", e))?
            .port();
        let redirect_uri = format!("http://127.0.0.1:{port}");
        let (verifier, challenge) = pkce_pair();
        let state = random_b64(16);
        let mut url = reqwest::Url::parse(&ep.auth).map_err(|e| Error::Invalid(e.to_string()))?;
        url.query_pairs_mut()
            .append_pair("client_id", &app.client_id)
            .append_pair("response_type", "code")
            .append_pair("redirect_uri", &redirect_uri)
            .append_pair("scope", SCOPE)
            .append_pair("state", &state)
            .append_pair("code_challenge", &challenge)
            .append_pair("code_challenge_method", "S256")
            // A refresh token comes only with offline access, and again only after consent.
            .append_pair("access_type", "offline")
            .append_pair("prompt", "consent select_account");
        Ok(Self {
            auth_url: url.to_string(),
            redirect_uri,
            verifier,
            state,
            listeners: vec![listener],
        })
    }

    pub async fn finish(
        self,
        http: &Http,
        ep: &GoogleEndpoints,
        app: &GoogleApp,
        cancel: &CancellationToken,
    ) -> Result<Tokens> {
        let code = tokio::select! {
            _ = cancel.cancelled() => return Err(Error::Cancelled),
            _ = tokio::time::sleep(Duration::from_secs(600)) => return Err(AuthError::Expired.into()),
            c = accept_code(&self.listeners, &self.state) => c?,
        };
        let t = token_request(
            http,
            ep,
            &[
                ("client_id", &app.client_id),
                ("client_secret", &app.client_secret),
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", &self.redirect_uri),
                ("code_verifier", &self.verifier),
            ],
        )
        .await?;
        if t.refresh_token.is_empty() {
            return Err(AuthError::OAuth {
                error: "no_refresh_token".into(),
                description: None,
            }
            .into());
        }
        Ok(t)
    }
}
