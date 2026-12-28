//! What the integration tests share: a server with a fresh database, a stand-in Mojang and
//! one request at a time.
#![allow(dead_code)]

use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;

use aerion_server::app::{self, AppState, Config};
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

pub const HOST: &str = "aerion.test";
pub const UUID: &str = "069a79f444e94726a5befca90e38aaf5";

pub struct Test {
    pub app: Router,
    pub state: Arc<AppState>,
    _dir: tempfile::TempDir,
}

pub async fn setup(mojang: &MockServer, challenge_ttl: Duration) -> Test {
    let dir = tempfile::tempdir().unwrap();
    let conn = db::open(&dir.path().join("aerion.db")).unwrap();
    let mut config = Config::new(HOST);
    config.mojang = mojang.uri();
    config.challenge_ttl = challenge_ttl;
    config.leave_grace = Duration::from_millis(80);
    let state: Arc<AppState> = AppState::new(conn, config);
    let peer: SocketAddr = "203.0.113.7:4000".parse().unwrap();
    Test {
        app: app::router(state.clone()).layer(MockConnectInfo(peer)),
        state,
        _dir: dir,
    }
}

pub async fn call(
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
pub async fn mojang_confirms(mojang: &MockServer, nonce: &str) {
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

pub async fn start(app: &Router) -> String {
    let (status, body) = call(app, "POST", "/v1/login/start", None, None).await;
    assert_eq!(status, StatusCode::OK);
    body["nonce"].as_str().unwrap().to_owned()
}

/// Signs in `name` (Mojang says it is `uuid`); returns the session token.
pub async fn sign_in_as(mojang: &MockServer, t: &Test, name: &str, uuid: &str) -> String {
    let (_, started) = call(&t.app, "POST", "/v1/login/start", None, None).await;
    let nonce = started["nonce"].as_str().unwrap().to_owned();
    Mock::given(method("GET"))
        .and(path("/session/minecraft/hasJoined"))
        .and(query_param("username", name))
        .and(query_param("serverId", server_id(HOST, &nonce)))
        .respond_with(ResponseTemplate::new(200).set_body_json(json!({"id": uuid, "name": name})))
        .mount(mojang)
        .await;
    let (status, s) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": name, "nonce": nonce})),
    )
    .await;
    assert_eq!(status, StatusCode::OK, "{name} signs in");
    s["token"].as_str().unwrap().to_owned()
}
