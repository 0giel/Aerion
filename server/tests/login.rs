//! The whole sign-in against a stand-in Mojang: success, a refused join, a reused or expired
//! nonce, sessions ending, "delete my data", and the size and rate limits.

use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;

use aerion_server::app::{self, AppState, Config, MAX_BODY};
use aerion_server::auth::server_id;
use aerion_server::db;
use axum::Router;
use axum::body::Body;
use axum::extract::connect_info::MockConnectInfo;
use axum::http::{Request, StatusCode};
use http_body_util::BodyExt;
use serde_json::{Value, json};
use tower::ServiceExt;
use wiremock::matchers::{method, path, query_param};
use wiremock::{Mock, MockServer, ResponseTemplate};

const HOST: &str = "aerion.test";
const UUID: &str = "069a79f444e94726a5befca90e38aaf5";

struct Test {
    app: Router,
    _dir: tempfile::TempDir,
}

async fn setup(mojang: &MockServer, challenge_ttl: Duration) -> Test {
    let dir = tempfile::tempdir().unwrap();
    let conn = db::open(&dir.path().join("aerion.db")).unwrap();
    let mut config = Config::new(HOST);
    config.mojang = mojang.uri();
    config.challenge_ttl = challenge_ttl;
    let state: Arc<AppState> = AppState::new(conn, config);
    let peer: SocketAddr = "203.0.113.7:4000".parse().unwrap();
    Test {
        app: app::router(state).layer(MockConnectInfo(peer)),
        _dir: dir,
    }
}

async fn call(
    app: &Router,
    method: &str,
    uri: &str,
    token: Option<&str>,
    body: Option<Value>,
) -> (StatusCode, Value) {
    let mut req = Request::builder().method(method).uri(uri);
    if let Some(t) = token {
        req = req.header("authorization", format!("Bearer {t}"));
    }
    let req = match body {
        Some(b) => req
            .header("content-type", "application/json")
            .body(Body::from(b.to_string())),
        None => req.body(Body::empty()),
    }
    .unwrap();
    let res = app.clone().oneshot(req).await.unwrap();
    let status = res.status();
    let bytes = res.into_body().collect().await.unwrap().to_bytes();
    (
        status,
        serde_json::from_slice(&bytes).unwrap_or(Value::Null),
    )
}

/// Mojang confirms `Steve` only for the id our launcher would have announced for `nonce`.
async fn mojang_confirms(mojang: &MockServer, nonce: &str) {
    Mock::given(method("GET"))
        .and(path("/session/minecraft/hasJoined"))
        .and(query_param("username", "Steve"))
        .and(query_param("serverId", server_id(HOST, nonce)))
        .respond_with(
            ResponseTemplate::new(200)
                .set_body_json(json!({"id": UUID, "name": "Steve", "properties": []})),
        )
        .mount(mojang)
        .await;
}

async fn start(app: &Router) -> String {
    let (status, body) = call(app, "POST", "/v1/login/start", None, None).await;
    assert_eq!(status, StatusCode::OK);
    body["nonce"].as_str().unwrap().to_owned()
}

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
