//! Error answers: an HTTP status and a short code the launcher can show in the player's language.

use axum::Json;
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};

#[derive(Debug, thiserror::Error)]
pub enum ApiError {
    /// The request itself is wrong (a bad name, a missing field).
    #[error("bad request: {0}")]
    BadRequest(&'static str),
    /// No session, or Mojang didn't confirm the sign-in.
    #[error("not signed in")]
    Unauthorized,
    #[error("too many requests")]
    TooMany,
    /// The account is banned.
    #[error("banned")]
    Banned,
    /// Mojang's session server didn't answer; the player can try again.
    #[error("mojang unavailable")]
    MojangDown,
    /// Something this answer needs isn't loaded yet (the badge list after a start).
    #[error("unavailable")]
    Unavailable,
    #[error("internal: {0}")]
    Internal(String),
}

impl ApiError {
    fn status_and_code(&self) -> (StatusCode, &'static str) {
        match self {
            Self::BadRequest(code) => (StatusCode::BAD_REQUEST, code),
            Self::Unauthorized => (StatusCode::UNAUTHORIZED, "unauthorized"),
            Self::TooMany => (StatusCode::TOO_MANY_REQUESTS, "too_many"),
            Self::Banned => (StatusCode::FORBIDDEN, "banned"),
            Self::MojangDown => (StatusCode::BAD_GATEWAY, "mojang_down"),
            Self::Unavailable => (StatusCode::SERVICE_UNAVAILABLE, "unavailable"),
            Self::Internal(_) => (StatusCode::INTERNAL_SERVER_ERROR, "internal"),
        }
    }
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let (status, code) = self.status_and_code();
        if let Self::Internal(e) = &self {
            tracing::error!(error = %e, "request failed");
        }
        (status, Json(serde_json::json!({ "error": code }))).into_response()
    }
}

impl From<rusqlite::Error> for ApiError {
    fn from(e: rusqlite::Error) -> Self {
        Self::Internal(e.to_string())
    }
}

pub type ApiResult<T> = Result<T, ApiError>;
