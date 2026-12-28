//! The chat calls to the Aerion server (`server/src/friends.rs`, `messages.rs`,
//! `moderation.rs`). UUIDs without dashes.

use serde::{Deserialize, Serialize};
use serde_json::json;

use super::{Server, TIMEOUT};
use crate::error::Result;
use crate::net::client::{Http, check};

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
pub struct Person {
    pub uuid: String,
    /// `None` for an invite to someone who hasn't used the chat yet.
    pub name: Option<String>,
    /// Whether a friend has Aerion open right now. `None`: not a friend, or a server that
    /// doesn't tell.
    #[serde(default)]
    pub online: Option<bool>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
pub struct FriendLists {
    pub friends: Vec<Person>,
    pub incoming: Vec<Person>,
    pub outgoing: Vec<Person>,
    pub blocked: Vec<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Waiting {
    pub id: String,
    pub from: String,
    pub text: String,
    pub sent: i64,
    #[serde(default)]
    pub seq: i64,
}

/// The server's place for a message in a talk (see [`super::history::ChatMessage`]).
#[derive(Debug, Clone, Copy, PartialEq, Deserialize)]
pub struct Stamp {
    pub sent: i64,
    pub seq: i64,
}

#[derive(Deserialize)]
struct WaitingList {
    messages: Vec<Waiting>,
}

/// A message quoted in a report.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
pub struct Quoted {
    pub from: String,
    pub text: String,
    pub sent: i64,
}

fn req(
    http: &Http,
    method: reqwest::Method,
    server: &Server,
    path: &str,
    session: &str,
) -> reqwest::RequestBuilder {
    http.client()
        .request(method, server.url(path))
        .timeout(TIMEOUT)
        .bearer_auth(session)
}

pub async fn friends(http: &Http, server: &Server, session: &str) -> Result<FriendLists> {
    let res = check(
        req(http, reqwest::Method::GET, server, "/v1/friends", session)
            .send()
            .await?,
    )
    .await?;
    Ok(res.json().await?)
}

/// Invites (or accepts an invite from) the player.
pub async fn add_friend(http: &Http, server: &Server, session: &str, uuid: &str) -> Result<()> {
    let path = format!("/v1/friends/{uuid}");
    check(
        req(http, reqwest::Method::PUT, server, &path, session)
            .send()
            .await?,
    )
    .await?;
    Ok(())
}

/// Ends a friendship, takes an invite back or turns one down.
pub async fn remove_friend(http: &Http, server: &Server, session: &str, uuid: &str) -> Result<()> {
    let path = format!("/v1/friends/{uuid}");
    check(
        req(http, reqwest::Method::DELETE, server, &path, session)
            .send()
            .await?,
    )
    .await?;
    Ok(())
}

pub async fn set_blocked(
    http: &Http,
    server: &Server,
    session: &str,
    uuid: &str,
    on: bool,
) -> Result<()> {
    let path = format!("/v1/blocks/{uuid}");
    let method = if on {
        reqwest::Method::PUT
    } else {
        reqwest::Method::DELETE
    };
    check(req(http, method, server, &path, session).send().await?).await?;
    Ok(())
}

pub async fn send(
    http: &Http,
    server: &Server,
    session: &str,
    id: &str,
    to: &str,
    text: &str,
) -> Result<Option<Stamp>> {
    let res = check(
        req(http, reqwest::Method::POST, server, "/v1/messages", session)
            .json(&json!({ "id": id, "to": to, "text": text }))
            .send()
            .await?,
    )
    .await?;
    // A server from before stamps answers with nothing: delivered all the same.
    Ok(res.json().await.ok())
}

pub async fn waiting(http: &Http, server: &Server, session: &str) -> Result<Vec<Waiting>> {
    let res = check(
        req(http, reqwest::Method::GET, server, "/v1/messages", session)
            .send()
            .await?,
    )
    .await?;
    Ok(res.json::<WaitingList>().await?.messages)
}

/// The launcher has saved these: the server may forget them.
pub async fn ack(http: &Http, server: &Server, session: &str, ids: &[String]) -> Result<()> {
    check(
        req(
            http,
            reqwest::Method::POST,
            server,
            "/v1/messages/ack",
            session,
        )
        .json(&json!({ "ids": ids }))
        .send()
        .await?,
    )
    .await?;
    Ok(())
}

/// The server takes requests of at most 16 KB; this much of a report may be messages.
const REPORT_BYTES: usize = 12 * 1024;
/// The longest reason the server takes, in characters.
const REASON_CHARS: usize = 500;

/// The newest of `messages` that fit in one report (each counted with its fields as JSON).
fn fitting(messages: &[Quoted]) -> &[Quoted] {
    let mut left = REPORT_BYTES;
    let fit = messages.iter().rev().take_while(|m| {
        let size = serde_json::to_string(m).map_or(usize::MAX, |s| s.len() + 1);
        let ok = size <= left;
        left = left.saturating_sub(size);
        ok
    });
    &messages[messages.len() - fit.count()..]
}

pub async fn report(
    http: &Http,
    server: &Server,
    session: &str,
    uuid: &str,
    reason: &str,
    messages: &[Quoted],
) -> Result<()> {
    let reason: String = reason.chars().take(REASON_CHARS).collect();
    check(
        req(http, reqwest::Method::POST, server, "/v1/reports", session)
            .json(&json!({ "uuid": uuid, "reason": reason, "messages": fitting(messages) }))
            .send()
            .await?,
    )
    .await?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn message(n: i64, text: String) -> Quoted {
        Quoted {
            from: "0".repeat(32),
            text,
            sent: n,
        }
    }

    /// The server's `MAX_BODY` is 16 KB; the rest of a report must fit beside the messages.
    #[test]
    fn a_report_of_long_messages_keeps_the_newest() {
        for text in ["x".repeat(2000), "🎮".repeat(2000), "\u{1}".repeat(2000)] {
            let all: Vec<_> = (0..20).map(|n| message(n, text.clone())).collect();
            let sent = fitting(&all);
            assert!(!sent.is_empty());
            assert_eq!(sent.last().unwrap().sent, 19);
            let reason = "🎮".repeat(REASON_CHARS);
            let body = json!({ "uuid": "0".repeat(32), "reason": reason, "messages": sent });
            assert!(body.to_string().len() <= 16 * 1024);
        }
        let short: Vec<_> = (0..20).map(|n| message(n, "hi".into())).collect();
        assert_eq!(fitting(&short).len(), 20);
    }
}
