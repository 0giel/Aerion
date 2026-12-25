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

pub async fn report(
    http: &Http,
    server: &Server,
    session: &str,
    uuid: &str,
    reason: &str,
    messages: &[Quoted],
) -> Result<()> {
    check(
        req(http, reqwest::Method::POST, server, "/v1/reports", session)
            .json(&json!({ "uuid": uuid, "reason": reason, "messages": messages }))
            .send()
            .await?,
    )
    .await?;
    Ok(())
}
