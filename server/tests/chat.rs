//! Friends and messages: invites become friendships when both sides add each other, only
//! friends can write, blocks cut everything, messages stay until acknowledged, "delete my data"
//! takes what others kept pointing at the player, and the live stream hints at new messages.

use std::time::Duration;

use aerion_server::db;
use axum::body::Body;
use axum::http::{Request, StatusCode};
use http_body_util::BodyExt;
use serde_json::{Value, json};
use tower::ServiceExt;
use wiremock::MockServer;

mod common;
use common::*;

const ALEX: &str = "11111111111111111111111111111111";
const BEA: &str = "22222222222222222222222222222222";
const CAL: &str = "33333333333333333333333333333333";

struct Three {
    t: Test,
    _mojang: MockServer,
    alex: String,
    bea: String,
    cal: String,
}

async fn three() -> Three {
    let mojang = MockServer::start().await;
    let t = setup(&mojang, Duration::from_secs(120)).await;
    let alex = sign_in_as(&mojang, &t, "Alex", ALEX).await;
    let bea = sign_in_as(&mojang, &t, "Bea", BEA).await;
    let cal = sign_in_as(&mojang, &t, "Cal", CAL).await;
    Three {
        t,
        _mojang: mojang,
        alex,
        bea,
        cal,
    }
}

async fn put(t: &Test, uri: &str, token: &str) -> StatusCode {
    call(&t.app, "PUT", uri, Some(token), None).await.0
}

async fn send(t: &Test, token: &str, id: &str, to: &str, text: &str) -> (StatusCode, Value) {
    call(
        &t.app,
        "POST",
        "/v1/messages",
        Some(token),
        Some(json!({"id": id, "to": to, "text": text})),
    )
    .await
}

async fn friends(t: &Test, token: &str) -> Value {
    call(&t.app, "GET", "/v1/friends", Some(token), None)
        .await
        .1
}

async fn make_friends(p: &Three) {
    assert_eq!(
        put(&p.t, &format!("/v1/friends/{BEA}"), &p.alex).await,
        StatusCode::NO_CONTENT
    );
    assert_eq!(
        put(&p.t, &format!("/v1/friends/{ALEX}"), &p.bea).await,
        StatusCode::NO_CONTENT
    );
}

#[tokio::test]
async fn invites_become_friendships() {
    let p = three().await;
    put(&p.t, &format!("/v1/friends/{BEA}"), &p.alex).await;
    assert_eq!(
        friends(&p.t, &p.alex).await["outgoing"],
        json!([{"uuid": BEA, "name": "Bea"}])
    );
    assert_eq!(
        friends(&p.t, &p.bea).await["incoming"],
        json!([{"uuid": ALEX, "name": "Alex"}])
    );
    // Not friends yet: no writing.
    assert_eq!(
        send(&p.t, &p.alex, "msg-00000001", BEA, "hi").await.1["error"],
        "not_friends"
    );

    put(&p.t, &format!("/v1/friends/{ALEX}"), &p.bea).await;
    let a = friends(&p.t, &p.alex).await;
    assert_eq!(
        a["friends"],
        json!([{"uuid": BEA, "name": "Bea", "online": false}])
    );
    assert_eq!(a["outgoing"], json!([]));
    // Oneself, and a malformed id.
    assert_eq!(
        put(&p.t, &format!("/v1/friends/{ALEX}"), &p.alex).await,
        StatusCode::BAD_REQUEST
    );
    assert_eq!(
        put(&p.t, "/v1/friends/nope", &p.alex).await,
        StatusCode::BAD_REQUEST
    );
    // Unfriending ends it for both.
    call(
        &p.t.app,
        "DELETE",
        &format!("/v1/friends/{ALEX}"),
        Some(&p.bea),
        None,
    )
    .await;
    assert_eq!(friends(&p.t, &p.alex).await["friends"], json!([]));
}

#[tokio::test]
async fn messages_wait_until_acknowledged() {
    let p = three().await;
    make_friends(&p).await;
    assert_eq!(
        send(&p.t, &p.alex, "msg-00000001", BEA, " hello ").await.0,
        StatusCode::OK
    );
    // A resend after a lost answer is the same message.
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    send(&p.t, &p.alex, "msg-00000002", BEA, "second").await;

    let (_, w) = call(&p.t.app, "GET", "/v1/messages", Some(&p.bea), None).await;
    let list = w["messages"].as_array().unwrap();
    assert_eq!(list.len(), 2);
    assert_eq!(
        (list[0]["from"].as_str(), list[0]["text"].as_str()),
        (Some(ALEX), Some("hello"))
    );
    // Fetched but not acknowledged (the launcher closed before saving): still there.
    let (_, again) = call(&p.t.app, "GET", "/v1/messages", Some(&p.bea), None).await;
    assert_eq!(again["messages"].as_array().unwrap().len(), 2);
    // Someone else can't acknowledge Bea's messages.
    call(
        &p.t.app,
        "POST",
        "/v1/messages/ack",
        Some(&p.cal),
        Some(json!({"ids": ["msg-00000001"]})),
    )
    .await;
    let ack = call(
        &p.t.app,
        "POST",
        "/v1/messages/ack",
        Some(&p.bea),
        Some(json!({"ids": ["msg-00000001"]})),
    )
    .await;
    assert_eq!(ack.0, StatusCode::NO_CONTENT);
    let (_, rest) = call(&p.t.app, "GET", "/v1/messages", Some(&p.bea), None).await;
    assert_eq!(rest["messages"].as_array().unwrap().len(), 1);

    // Empty, too long, to a stranger.
    assert_eq!(
        send(&p.t, &p.alex, "msg-00000003", BEA, "  ").await.1["error"],
        "bad_text"
    );
    assert_eq!(
        send(&p.t, &p.alex, "msg-00000003", BEA, &"x".repeat(2001))
            .await
            .1["error"],
        "bad_text"
    );
    assert_eq!(
        send(&p.t, &p.alex, "msg-00000003", CAL, "hi").await.1["error"],
        "not_friends"
    );
}

#[tokio::test]
async fn a_block_cuts_everything() {
    let p = three().await;
    make_friends(&p).await;
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    assert_eq!(
        put(&p.t, &format!("/v1/blocks/{ALEX}"), &p.bea).await,
        StatusCode::NO_CONTENT
    );
    assert_eq!(friends(&p.t, &p.bea).await["friends"], json!([]));
    assert_eq!(friends(&p.t, &p.bea).await["blocked"], json!([ALEX]));
    let (_, w) = call(&p.t.app, "GET", "/v1/messages", Some(&p.bea), None).await;
    assert_eq!(w["messages"], json!([]));
    // Alex's new invite looks accepted to Alex but reaches nobody.
    assert_eq!(
        put(&p.t, &format!("/v1/friends/{BEA}"), &p.alex).await,
        StatusCode::NO_CONTENT
    );
    assert_eq!(friends(&p.t, &p.bea).await["incoming"], json!([]));
    // Bea can't invite while blocking.
    assert_eq!(
        put(&p.t, &format!("/v1/friends/{ALEX}"), &p.bea).await,
        StatusCode::BAD_REQUEST
    );
}

#[tokio::test]
async fn deleting_my_data_takes_invites_and_waiting_messages() {
    let p = three().await;
    make_friends(&p).await;
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    put(&p.t, &format!("/v1/friends/{BEA}"), &p.cal).await;
    put(&p.t, &format!("/v1/blocks/{BEA}"), &p.cal).await;
    assert_eq!(
        call(&p.t.app, "DELETE", "/v1/me", Some(&p.bea), None)
            .await
            .0,
        StatusCode::NO_CONTENT
    );
    let db = p.t.state.db.lock().unwrap();
    let count = |sql: &str| db.query_row(sql, [], |r| r.get::<_, i64>(0)).unwrap();
    assert_eq!(count("SELECT COUNT(*) FROM friends"), 0);
    assert_eq!(count("SELECT COUNT(*) FROM messages"), 0);
    // Cal's block of Bea stays, so signing in again doesn't undo it.
    assert_eq!(count("SELECT COUNT(*) FROM blocks"), 1);
}

#[tokio::test]
async fn old_things_are_cleaned_up_and_backups_have_no_messages() {
    let p = three().await;
    make_friends(&p).await;
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    put(&p.t, &format!("/v1/friends/{CAL}"), &p.alex).await;
    let dir = tempfile::tempdir().unwrap();
    {
        let db = p.t.state.db.lock().unwrap();
        db::backup(&db, &dir.path().join("copy.db")).unwrap();
        let copy = rusqlite::Connection::open(dir.path().join("copy.db")).unwrap();
        let n: i64 = copy
            .query_row("SELECT COUNT(*) FROM messages", [], |r| r.get(0))
            .unwrap();
        assert_eq!(n, 0);
        // 31 days later: the unanswered invite and the message are gone, the friendship stays.
        db::clean_up(&db, aerion_server::auth::now() + 31 * 86_400).unwrap();
        let count = |sql: &str| db.query_row(sql, [], |r| r.get::<_, i64>(0)).unwrap();
        assert_eq!(count("SELECT COUNT(*) FROM messages"), 0);
        assert_eq!(count("SELECT COUNT(*) FROM friends"), 2);
        assert_eq!(count("SELECT COUNT(*) FROM sessions"), 0);
    }
}

/// The next event on an open stream (skipping keep-alive comments).
async fn next_event(body: &mut Body) -> Option<String> {
    loop {
        let frame = tokio::time::timeout(Duration::from_secs(5), body.frame())
            .await
            .ok()??
            .ok()?;
        if let Ok(data) = frame.into_data() {
            let text = String::from_utf8_lossy(&data).to_string();
            if let Some(line) = text.lines().find(|l| l.starts_with("event:")) {
                return Some(line.trim_start_matches("event:").trim().to_owned());
            }
        }
    }
}

async fn open_stream(p: &Three, token: &str) -> (StatusCode, Body) {
    open_stream_at(p, "/v1/live", token).await
}

async fn open_stream_at(p: &Three, uri: &str, token: &str) -> (StatusCode, Body) {
    let req = Request::get(uri)
        .header("authorization", format!("Bearer {token}"))
        .body(Body::empty())
        .unwrap();
    let res = p.t.app.clone().oneshot(req).await.unwrap();
    (res.status(), res.into_body())
}

#[tokio::test]
async fn the_live_stream_hints_and_ends() {
    let p = three().await;
    make_friends(&p).await;
    let (status, mut body) = open_stream(&p, &p.bea).await;
    assert_eq!(status, StatusCode::OK);
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    assert_eq!(next_event(&mut body).await.as_deref(), Some("message"));
    call(
        &p.t.app,
        "DELETE",
        &format!("/v1/friends/{BEA}"),
        Some(&p.alex),
        None,
    )
    .await;
    assert_eq!(next_event(&mut body).await.as_deref(), Some("friends"));

    // At most three per account; the server still answers other requests meanwhile.
    let _b = open_stream(&p, &p.bea).await;
    let _c = open_stream(&p, &p.bea).await;
    assert_eq!(
        open_stream(&p, &p.bea).await.0,
        StatusCode::TOO_MANY_REQUESTS
    );
    assert_eq!(
        call(&p.t.app, "GET", "/v1/status", None, None).await.0,
        StatusCode::OK
    );

    // Shutting down ends every stream.
    p.t.state.live.shut_down();
    assert_eq!(next_event(&mut body).await, None);
}

#[tokio::test]
async fn a_message_has_one_place_for_both_friends() {
    let p = three().await;
    make_friends(&p).await;
    let (status, first) = send(&p.t, &p.alex, "msg-00000001", BEA, "one").await;
    assert_eq!(status, StatusCode::OK);
    let (_, again) = send(&p.t, &p.alex, "msg-00000001", BEA, "one").await;
    assert_eq!(again, first, "a resend keeps the stamp");
    let (_, second) = send(&p.t, &p.alex, "msg-00000002", BEA, "two").await;
    assert!(second["seq"].as_i64() > first["seq"].as_i64());

    let (_, w) = call(&p.t.app, "GET", "/v1/messages", Some(&p.bea), None).await;
    for (got, stamp) in w["messages"]
        .as_array()
        .unwrap()
        .iter()
        .zip([&first, &second])
    {
        assert_eq!(got["sent"], stamp["sent"]);
        assert_eq!(got["seq"], stamp["seq"]);
    }

    let ids = json!({"ids": ["msg-00000001", "msg-00000002"]});
    call(
        &p.t.app,
        "POST",
        "/v1/messages/ack",
        Some(&p.bea),
        Some(ids),
    )
    .await;
    let (_, later) = send(&p.t, &p.alex, "msg-00000003", BEA, "three").await;
    assert!(
        later["seq"].as_i64() > second["seq"].as_i64(),
        "numbers aren't given out again"
    );
}

#[tokio::test]
async fn somebody_elses_id_is_refused() {
    let p = three().await;
    make_friends(&p).await;
    send(&p.t, &p.alex, "msg-00000001", BEA, "mine").await;
    let (status, _) = send(&p.t, &p.bea, "msg-00000001", ALEX, "theirs").await;
    assert_eq!(status, StatusCode::BAD_REQUEST);
}

#[tokio::test]
async fn friends_see_who_is_online() {
    let p = three().await;
    make_friends(&p).await;
    put(&p.t, &format!("/v1/friends/{BEA}"), &p.cal).await;
    let online = async |token: &str| friends(&p.t, token).await["friends"][0]["online"].clone();
    assert_eq!(online(&p.alex).await, json!(false));

    // Bea opens a launcher: Alex hears about it and sees it. Cal only invited her: nothing.
    let (_, mut alex) = open_stream(&p, &p.alex).await;
    let (_, bea) = open_stream(&p, &p.bea).await;
    assert_eq!(next_event(&mut alex).await.as_deref(), Some("friends"));
    assert_eq!(online(&p.alex).await, json!(true));
    let cal = friends(&p.t, &p.cal).await;
    assert_eq!(cal["outgoing"][0]["online"], Value::Null);

    // The connection drops and comes back: nobody is told.
    drop(bea);
    assert_eq!(online(&p.alex).await, json!(true));
    let (_, bea) = open_stream(&p, &p.bea).await;
    tokio::time::sleep(Duration::from_millis(120)).await;
    assert_eq!(online(&p.alex).await, json!(true));
    send(&p.t, &p.bea, "msg-00000001", ALEX, "hello").await;
    assert_eq!(next_event(&mut alex).await.as_deref(), Some("message"));

    // She leaves for good.
    drop(bea);
    assert_eq!(next_event(&mut alex).await.as_deref(), Some("friends"));
    assert_eq!(online(&p.alex).await, json!(false));
}

#[tokio::test]
async fn a_hidden_player_looks_offline_but_gets_messages() {
    let p = three().await;
    make_friends(&p).await;
    let (_, mut bea) = open_stream_at(&p, "/v1/live?hidden=true", &p.bea).await;
    let list = friends(&p.t, &p.alex).await;
    assert_eq!(list["friends"][0]["online"], json!(false));
    send(&p.t, &p.alex, "msg-00000001", BEA, "hello").await;
    assert_eq!(next_event(&mut bea).await.as_deref(), Some("message"));

    // Signing out ends it at once, without the pause.
    let (_, _seen) = open_stream(&p, &p.bea).await;
    let list = friends(&p.t, &p.alex).await;
    assert_eq!(list["friends"][0]["online"], json!(true));
    call(&p.t.app, "POST", "/v1/logout", Some(&p.bea), None).await;
    let list = friends(&p.t, &p.alex).await;
    assert_eq!(list["friends"][0]["online"], json!(false));
}
