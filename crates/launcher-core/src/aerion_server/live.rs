//! Reading the server's hint stream (`GET /v1/live`, server-sent events): each `event:` line
//! becomes a [`Hint`]. Comments (the server's keep-alive) and anything unknown are skipped.

use futures_util::StreamExt;

use super::Server;
use crate::error::Result;
use crate::net::client::{Http, check};

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum Hint {
    Message,
    Friends,
}

/// Opens the stream and calls `on_hint` for each hint until the stream ends or fails. `on_open`
/// runs once the server has answered (then fetch what waits: nothing can slip in between).
/// While it is open, friends see the player as online, unless `hidden`.
pub async fn listen(
    http: &Http,
    server: &Server,
    session: &str,
    hidden: bool,
    mut on_open: impl FnMut(),
    mut on_hint: impl FnMut(Hint),
) -> Result<()> {
    // No overall timeout: the stream stays open. A quiet stream is noticed by the keep-alive
    // arriving every 25 s; see `READ_TIMEOUT`.
    let res = http
        .client()
        .get(server.url(if hidden {
            "/v1/live?hidden=true"
        } else {
            "/v1/live"
        }))
        .bearer_auth(session)
        .header("accept", "text/event-stream")
        .send()
        .await?;
    let res = check(res).await?;
    on_open();
    let mut body = res.bytes_stream();
    let mut buf = String::new();
    loop {
        let chunk = tokio::time::timeout(READ_TIMEOUT, body.next()).await;
        let Ok(Some(chunk)) = chunk else {
            return Ok(());
        };
        buf.push_str(&String::from_utf8_lossy(&chunk?));
        while let Some(end) = buf.find('\n') {
            let line: String = buf.drain(..=end).collect();
            if let Some(hint) = parse(line.trim_end()) {
                on_hint(hint);
            }
        }
        if buf.len() > 4096 {
            buf.clear();
        }
    }
}

/// Without even a keep-alive for this long the connection is taken as lost.
const READ_TIMEOUT: std::time::Duration = std::time::Duration::from_secs(70);

fn parse(line: &str) -> Option<Hint> {
    match line.strip_prefix("event:")?.trim() {
        "message" => Some(Hint::Message),
        "friends" => Some(Hint::Friends),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_event_lines_only() {
        assert_eq!(parse("event: message"), Some(Hint::Message));
        assert_eq!(parse("event:friends"), Some(Hint::Friends));
        assert_eq!(parse(": keep-alive"), None);
        assert_eq!(parse("data: "), None);
        assert_eq!(parse("event: typing"), None);
    }
}
