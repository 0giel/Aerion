//! The whole sign-in against a stand-in Mojang: success, a refused join, a reused or expired
//! nonce, sessions ending, "delete my data", and the size and rate limits.

use std::time::Duration;

use aerion_server::app::MAX_BODY;
use axum::http::StatusCode;
use serde_json::json;
use wiremock::matchers::path;
use wiremock::{Mock, MockServer, ResponseTemplate};

mod common;
use common::*;

#[tokio::test]
async fn signs_in_and_uses_the_session() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let nonce = start(&t.app).await;
    mojang_confirms(&mojang, &nonce).await;

    let (status, s) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(s["uuid"], "069a79f4-44e9-4726-a5be-fca90e38aaf5");
    let token = s["token"].as_str().unwrap();

    let (status, me) = call(&t.app, "GET", "/v1/me", Some(token), None).await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(me["name"], "Steve");

    // The nonce was used up.
    let (status, _) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    assert_eq!(status, StatusCode::UNAUTHORIZED);

    // Signing out ends this session.
    assert_eq!(
        call(&t.app, "POST", "/v1/logout", Some(token), None)
            .await
            .0,
        StatusCode::NO_CONTENT
    );
    assert_eq!(
        call(&t.app, "GET", "/v1/me", Some(token), None).await.0,
        StatusCode::UNAUTHORIZED
    );
}

#[tokio::test]
async fn refuses_what_mojang_does_not_confirm() {
    let mojang = MockServer::start().await;
    Mock::given(path("/session/minecraft/hasJoined"))
        .respond_with(ResponseTemplate::new(204))
        .mount(&mojang)
        .await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let nonce = start(&t.app).await;
    let (status, body) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    assert_eq!(status, StatusCode::UNAUTHORIZED);
    assert_eq!(body["error"], "unauthorized");
    // A nonce nobody issued, and a missing or made-up token.
    let (status, _) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": "00"})),
    )
    .await;
    assert_eq!(status, StatusCode::UNAUTHORIZED);
    assert_eq!(
        call(&t.app, "GET", "/v1/me", None, None).await.0,
        StatusCode::UNAUTHORIZED
    );
    assert_eq!(
        call(&t.app, "GET", "/v1/me", Some("made-up"), None).await.0,
        StatusCode::UNAUTHORIZED
    );
}

#[tokio::test]
async fn an_expired_nonce_is_refused() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::ZERO).await;
    let nonce = start(&t.app).await;
    mojang_confirms(&mojang, &nonce).await;
    let (status, _) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    assert_eq!(status, StatusCode::UNAUTHORIZED);
}

#[tokio::test]
async fn delete_my_data_removes_the_account_and_sessions() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let nonce = start(&t.app).await;
    mojang_confirms(&mojang, &nonce).await;
    let (_, s) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    let token = s["token"].as_str().unwrap();
    assert_eq!(
        call(&t.app, "DELETE", "/v1/me", Some(token), None).await.0,
        StatusCode::NO_CONTENT
    );
    assert_eq!(
        call(&t.app, "GET", "/v1/me", Some(token), None).await.0,
        StatusCode::UNAUTHORIZED
    );
}

#[tokio::test]
async fn limits_body_size_and_request_rate() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let big = json!({"name": "Steve", "nonce": "x".repeat(MAX_BODY)});
    assert_eq!(
        call(&t.app, "POST", "/v1/login/finish", None, Some(big))
            .await
            .0,
        StatusCode::PAYLOAD_TOO_LARGE
    );
    let bad = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "no spaces", "nonce": "x"})),
    )
    .await;
    assert_eq!(bad.0, StatusCode::BAD_REQUEST);
    // 30 sign-in requests a minute per address; the two above counted (the oversized one too
    // little to reach the handler), so keep asking until it says no.
    let mut refused = false;
    for _ in 0..40 {
        if call(&t.app, "POST", "/v1/login/start", None, None).await.0
            == StatusCode::TOO_MANY_REQUESTS
        {
            refused = true;
            break;
        }
    }
    assert!(refused);
}

#[tokio::test]
async fn reports_its_status() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let (status, body) = call(&t.app, "GET", "/v1/status", None, None).await;
    assert_eq!(status, StatusCode::OK);
    assert_eq!(body["service"], "aerion");
    assert_eq!(body["api"], 1);
}
