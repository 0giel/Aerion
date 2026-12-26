//! Sharing a game log as a link (mclo.gs, the paste service Minecraft communities use): the
//! user can drop the link in a support channel instead of a file.

use std::path::{Path, PathBuf};
use std::sync::LazyLock;

use regex::Regex;
use serde::Deserialize;

use crate::error::{Error, IoContext, Result};
use crate::net::client::Http;

const MCLOGS_API: &str = "https://api.mclo.gs/1/log";

/// mclo.gs keeps at most this many lines; the end of a log is where a crash is.
const MAX_LINES: usize = 25_000;
const MAX_BYTES: usize = 10 * 1024 * 1024;

/// Access tokens (JWTs) and `--accessToken <value>` pairs, in case a mod logged one.
static TOKENS: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}|(--accessToken\s+)\S+",
    )
    .expect("static regex")
});
/// The user's home folder reveals their account name on the computer. On Windows it is often a
/// full name with a space, so it ends only at the next separator or a character no folder may
/// have; elsewhere names have no spaces.
static HOME: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r#"(?i)([A-Z]:[\\/]+Users[\\/]+)[^\\/:*?"<>|\r\n]+|(/home/|/Users/)[^/\\\s]+"#)
        .expect("static regex")
});

/// Chat (private messages too) and the address of the server played on: a log shared for help
/// doesn't need them, and the link is public.
static CHAT: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"(\[CHAT\]).*").expect("static regex"));
static SERVER: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"(Connecting to )[^,\s]+").expect("static regex"));

/// What gets uploaded: the crash report when there is one, otherwise the game's latest log.
pub fn pick_log(game_dir: &Path, report: Option<&Path>) -> Option<PathBuf> {
    report
        .filter(|p| p.is_file())
        .map(Path::to_path_buf)
        .or_else(|| Some(game_dir.join("logs").join("latest.log")).filter(|p| p.is_file()))
}

/// The text as it will be published: last lines only; tokens, home folder names, chat and the
/// server's address removed.
pub fn prepare(text: &str) -> String {
    let lines: Vec<&str> = text.lines().collect();
    let start = lines.len().saturating_sub(MAX_LINES);
    let mut out = lines[start..].join("\n");
    if out.len() > MAX_BYTES {
        let mut cut = out.len() - MAX_BYTES;
        while !out.is_char_boundary(cut) {
            cut += 1;
        }
        out = out[cut..].to_owned();
    }
    let out = TOKENS.replace_all(&out, "${1}•••");
    let out = CHAT.replace_all(&out, "${1} •••");
    let out = SERVER.replace_all(&out, "${1}•••");
    HOME.replace_all(&out, "${1}${2}•••").into_owned()
}

#[derive(Deserialize)]
struct Reply {
    success: bool,
    url: Option<String>,
    error: Option<String>,
}

/// Upload a log file; returns the public link.
pub async fn upload(http: &Http, path: &Path) -> Result<String> {
    let bytes = tokio::fs::read(path).await.at(path)?;
    let content = prepare(&String::from_utf8_lossy(&bytes));
    let resp = http
        .send(|c| c.post(MCLOGS_API).form(&[("content", content.as_str())]))
        .await?;
    let reply: Reply = crate::net::client::json(resp).await?;
    match (reply.success, reply.url) {
        (true, Some(url)) if url.starts_with("https://") => Ok(url),
        _ => Err(Error::Invalid(format!(
            "mclo.gs: {}",
            reply.error.unwrap_or_else(|| "no link returned".into())
        ))),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn removes_tokens_and_user_names() {
        let t = prepare(
            "[main/INFO] Loading /home/piotr/.local/share/aerion/x\n\
             --accessToken eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefghijklmnop\n\
             C:\\Users\\Piotr\\AppData\\x",
        );
        assert!(!t.contains("piotr") && !t.contains("Piotr"));
        assert!(!t.contains("eyJ"));
        assert!(t.contains("/home/•••/.local") && t.contains("--accessToken •••"));
    }

    #[test]
    fn removes_full_names_from_windows_paths() {
        for (from, to) in [
            (
                r"C:\Users\Jan Kowalski\AppData\x",
                r"C:\Users\•••\AppData\x",
            ),
            (r"c:/Users/Jan Kowalski/x y", "c:/Users/•••/x y"),
            (r"{'C:\\Users\\Jan Kowalski\\a'}", r"{'C:\\Users\\•••\\a'}"),
            (
                "at C:\\Users\\Jan Kowalski\nnext line",
                "at C:\\Users\\•••\nnext line",
            ),
            ("/home/jan opened", "/home/••• opened"),
            ("/Users/jan/Library", "/Users/•••/Library"),
        ] {
            assert_eq!(prepare(from), to);
        }
    }

    #[test]
    fn removes_chat_and_the_server_address() {
        let t = prepare(
            "[12:00:01] [Render thread/INFO]: [System] [CHAT] Kasia whispers to you: my address is X\n\
             [12:00:00] [Render thread/INFO]: Connecting to secret.example.org, 25565\n\
             [12:00:02] [main/INFO]: Loading Minecraft 1.20.1 with Fabric Loader 0.16.9",
        );
        assert!(!t.contains("Kasia") && !t.contains("secret.example.org"));
        assert!(t.contains("[CHAT] •••") && t.contains("Connecting to •••, 25565"));
        assert!(t.contains("1.20.1") && t.contains("0.16.9"));
    }

    #[test]
    fn keeps_the_end_of_long_logs() {
        let log: String = (0..30_000).map(|i| format!("line {i}\n")).collect();
        let t = prepare(&log);
        assert_eq!(t.lines().count(), MAX_LINES);
        assert!(t.ends_with("line 29999"));
    }
}
