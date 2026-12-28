//! The routes and what every request shares. All routes are under `/v1/`: launchers already
//! out there keep using it when a later version changes something.

use std::sync::{Arc, Mutex};
use std::time::Duration;

use axum::extract::DefaultBodyLimit;
use axum::http::StatusCode;
use axum::routing::{get, post, put};

use crate::live::Live;
use crate::{friends, live, messages, moderation};
use axum::{Json, Router};
use rusqlite::Connection;
use tower::limit::GlobalConcurrencyLimitLayer;
use tower_http::timeout::TimeoutLayer;

use crate::auth::{self, Challenges};
use crate::badges::{self, BadgeList};
use crate::limits::RateLimiter;
use crate::mojang::Mojang;

/// The biggest request body accepted (sign-in and later chat messages are far smaller).
pub const MAX_BODY: usize = 16 * 1024;

pub struct Config {
    /// The public host players reach the server at, e.g. `aerion.example.net`.
    /// Part of every sign-in id, so it must match what the launcher has.
    pub public_host: String,
    /// Mojang's session server (or a stand-in in tests).
    pub mojang: String,
    /// How long a sign-in nonce stays valid.
    pub challenge_ttl: Duration,
    /// How long a session lasts before signing in again.
    pub session_ttl: Duration,
    /// How long someone who left still counts as online (their connection may come back).
    pub leave_grace: Duration,
    /// Where the badge list comes from (fetched by [`badges::keep_fresh`]).
    pub badges_url: String,
}

impl Config {
    pub fn new(public_host: &str) -> Self {
        Self {
            public_host: public_host.to_owned(),
            mojang: crate::mojang::SESSION_SERVER.to_owned(),
            challenge_ttl: Duration::from_secs(120),
            session_ttl: Duration::from_secs(30 * 24 * 3600),
            leave_grace: Duration::from_secs(30),
            badges_url: badges::LIST_URL.to_owned(),
        }
    }
}

pub struct AppState {
    /// One connection: requests are few and short. Held only for a query, never across an await.
    pub db: Mutex<Connection>,
    pub mojang: Mojang,
    pub challenges: Challenges,
    /// Sign-in requests per address: loose, as many players can share one mobile address.
    pub login_limit: RateLimiter,
    /// Requests per signed-in account.
    pub account_limit: RateLimiter,
    /// Requests per address to the public lists (every launcher before a game).
    pub public_limit: RateLimiter,
    /// Friend invites per account.
    pub invite_limit: RateLimiter,
    /// Chat messages per account.
    pub message_limit: RateLimiter,
    /// Open launchers waiting for hints.
    pub live: Live,
    pub public_host: String,
    pub session_ttl: Duration,
    /// Who owns which badges, from the Aerion repository.
    pub badges: BadgeList,
    pub badges_url: String,
    /// For fetching the badge list.
    pub http: reqwest::Client,
}

impl AppState {
    pub fn new(db: Connection, config: Config) -> Arc<Self> {
        Arc::new(Self {
            db: Mutex::new(db),
            mojang: Mojang::new(&config.mojang),
            challenges: Challenges::new(config.challenge_ttl),
            login_limit: RateLimiter::per_minute(30),
            account_limit: RateLimiter::per_minute(120),
            public_limit: RateLimiter::per_minute(120),
            invite_limit: RateLimiter::per_minute(10),
            message_limit: RateLimiter::per_minute(30),
            live: Live::new(config.leave_grace),
            public_host: config.public_host,
            session_ttl: config.session_ttl,
            badges: BadgeList::default(),
            badges_url: config.badges_url,
            http: reqwest::Client::builder()
                .timeout(Duration::from_secs(15))
                .user_agent(concat!("aerion-server/", env!("CARGO_PKG_VERSION")))
                .build()
                .expect("HTTP client"),
        })
    }
}

async fn status() -> Json<serde_json::Value> {
    Json(serde_json::json!({
        "service": "aerion",
        "version": env!("CARGO_PKG_VERSION"),
        "api": 1,
    }))
}

pub fn router(state: Arc<AppState>) -> Router {
    Router::new()
        .route("/", get(|| async { "Aerion server\n" }))
        .route("/v1/status", get(status))
        .route("/v1/login/start", post(auth::login_start))
        .route("/v1/login/finish", post(auth::login_finish))
        .route("/v1/me", get(auth::me).delete(auth::delete_me))
        .route("/v1/logout", post(auth::logout))
        .route("/v1/me/badge", put(badges::set_mine))
        .route("/v1/badges", get(badges::choices))
        .route("/v1/friends", get(friends::list))
        .route(
            "/v1/friends/{uuid}",
            put(friends::add).delete(friends::remove),
        )
        .route(
            "/v1/blocks/{uuid}",
            put(friends::block).delete(friends::unblock),
        )
        .route("/v1/messages", get(messages::waiting).post(messages::send))
        .route("/v1/messages/ack", post(messages::ack))
        .route("/v1/reports", post(moderation::report))
        .route("/v1/live", get(live::stream))
        .layer(DefaultBodyLimit::max(MAX_BODY))
        .layer(TimeoutLayer::with_status_code(
            StatusCode::REQUEST_TIMEOUT,
            Duration::from_secs(20),
        ))
        // A burst of slow requests can't tie up the whole server.
        .layer(GlobalConcurrencyLimitLayer::new(64))
        .with_state(state)
}
