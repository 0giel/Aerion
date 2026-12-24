//! Badge choices: only one's own badges, `none` hides it for everyone, `auto` goes back to the
//! list's first, choices that no longer match the list are left out, and deleting the account
//! removes the choice.

use std::collections::HashMap;
use std::time::Duration;

use axum::http::StatusCode;
use serde_json::json;
use wiremock::MockServer;

mod common;
use common::*;

const SIMPLE: &str = "069a79f444e94726a5befca90e38aaf5";

async fn signed_in(mojang: &MockServer, t: &Test) -> String {
    let nonce = start(&t.app).await;
    mojang_confirms(mojang, &nonce).await;
    let (_, s) = call(
        &t.app,
        "POST",
        "/v1/login/finish",
        None,
        Some(json!({"name": "Steve", "nonce": nonce})),
    )
    .await;
    s["token"].as_str().unwrap().to_owned()
}

fn list(badges: &[&str]) -> HashMap<String, Vec<String>> {
    HashMap::from([(
        SIMPLE.to_owned(),
        badges.iter().map(|b| b.to_string()).collect(),
    )])
}

#[tokio::test]
async fn a_choice_is_shared_with_everyone() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let token = signed_in(&mojang, &t).await;

    // Before the list has been read the server can't check, so it says so.
    let (status, _) = call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "tester"})),
    )
    .await;
    assert_eq!(status, StatusCode::SERVICE_UNAVAILABLE);

    t.state.badges.set(list(&["creator", "tester"]));
    let (status, body) = call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "bugHunter"})),
    )
    .await;
    assert_eq!(
        (status, body["error"].as_str()),
        (StatusCode::BAD_REQUEST, Some("not_your_badge"))
    );

    let set = call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "tester"})),
    )
    .await;
    assert_eq!(set.0, StatusCode::NO_CONTENT);
    let (_, all) = call(&t.app, "GET", "/v1/badges", None, None).await;
    assert_eq!(all, json!({"choices": {SIMPLE: "tester"}}));
    let (_, me) = call(&t.app, "GET", "/v1/me", Some(&token), None).await;
    assert_eq!(me["badge"], "tester");

    call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "none"})),
    )
    .await;
    assert_eq!(
        call(&t.app, "GET", "/v1/badges", None, None).await.1,
        json!({"choices": {SIMPLE: "none"}})
    );

    // The badge taken away in the list: the old choice is no longer handed out.
    call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "tester"})),
    )
    .await;
    t.state.badges.set(list(&["creator"]));
    assert_eq!(
        call(&t.app, "GET", "/v1/badges", None, None).await.1,
        json!({"choices": {}})
    );

    t.state.badges.set(list(&["creator", "tester"]));
    call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "auto"})),
    )
    .await;
    assert_eq!(
        call(&t.app, "GET", "/v1/badges", None, None).await.1,
        json!({"choices": {}})
    );
}

#[tokio::test]
async fn deleting_the_account_removes_the_choice() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    t.state.badges.set(list(&["creator"]));
    let token = signed_in(&mojang, &t).await;
    call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        Some(&token),
        Some(json!({"badge": "none"})),
    )
    .await;
    assert_eq!(
        call(&t.app, "DELETE", "/v1/me", Some(&token), None).await.0,
        StatusCode::NO_CONTENT
    );
    assert_eq!(
        call(&t.app, "GET", "/v1/badges", None, None).await.1,
        json!({"choices": {}})
    );
}

#[tokio::test]
async fn setting_needs_a_session() {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let (status, _) = call(
        &t.app,
        "PUT",
        "/v1/me/badge",
        None,
        Some(json!({"badge": "none"})),
    )
    .await;
    assert_eq!(status, StatusCode::UNAUTHORIZED);
}
