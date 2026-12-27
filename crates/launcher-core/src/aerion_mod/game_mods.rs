//! How the mod asks the launcher about an instance's mods from the game: the mod writes
//! `<id>.request.json` into the instance's folder (`-Daerion.mods`), the launcher takes it and
//! answers in `<id>.reply.json`, which the mod reads and removes. Both are written under another
//! name first, so nobody reads half a file.

use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::error::{IoContext, Result};
use crate::mods::model::ContentKind;
use crate::paths::Paths;

const REQUEST: &str = ".request.json";
/// Written by the launcher whenever the chat changes (see `src-tauri/src/game_chat.rs`); the mod
/// looks at it about once a second and asks for details only when it changed.
pub const CHAT_SIGNAL: &str = "chat.json";
const REPLY: &str = ".reply.json";
const MAX_REQUEST: u64 = 16 * 1024;

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(tag = "op", rename_all = "camelCase", rename_all_fields = "camelCase")]
pub enum Request {
    /// Whether the launcher is still there, asked when something else takes long.
    Ping,
    /// What the instance has, and what waits for a restart.
    List,
    /// Recognise files added by hand and look for updates, then as `List`.
    Check,
    Search {
        kind: ContentKind,
        query: String,
        #[serde(default)]
        offset: u32,
    },
    /// A Modrinth project's page: its description as blocks, with its pictures and gallery.
    Describe { project: String },
    /// A Modrinth project's versions for this instance's game version and loader.
    Versions { project: String },
    /// The playing account's skin and capes, and the launcher's skin library (`player`: the
    /// profile's UUID, which names the account).
    Skins { player: String },
    /// Put a skin from the library on the account; without `skin`, the default one.
    ApplySkin {
        player: String,
        skin: Option<String>,
    },
    /// Show one of the account's capes; without `cape`, none.
    SetCape {
        player: String,
        cape: Option<String>,
    },
    /// The launcher's accounts, to play with another one from the game.
    Accounts,
    /// Make this account the one the launcher plays with: the game started next (the handover
    /// or the restart that follows) uses it.
    UseAccount { account: String },
    /// Install a Modrinth project with what it requires.
    Install { kind: ContentKind, project: String },
    /// Switch a mod on or off; `also` agrees to the mods that have to follow.
    Switch {
        file: String,
        on: bool,
        #[serde(default)]
        also: bool,
    },
    Remove {
        kind: ContentKind,
        file: String,
        #[serde(default)]
        also: bool,
    },
    /// Update one mod, or all of them without `file`.
    Update { file: Option<String> },
    /// Take back what waits for a restart for this file.
    Undo { file: String },
    /// Google Drive backups: whether they are on, and which worlds go up.
    CloudWorlds,
    /// Choose a world for the cloud (it goes up when the game closes).
    CloudSetWorld { folder: String, on: bool },
    /// Connect Google Drive (the sign-in opens in the browser).
    CloudConnect,
    /// Backups on the Drive, the newest of each world of each instance.
    CloudBackups,
    /// Every copy of one of this instance's worlds on the Drive, newest first.
    CloudHistory { folder: String },
    /// The game's cloud page: this instance's worlds with their copies, and the Drive's space.
    CloudOverview,
    /// Every world of this instance to the cloud, new ones too (`on`), or none of them.
    CloudSetEvery { on: bool },
    /// Bring a world from the Drive into this instance: one it doesn't have, or with `copy`
    /// any copy beside the world as a new one.
    CloudRestore {
        backup: String,
        #[serde(default)]
        copy: bool,
    },
    /// Friends' chat (`player`: the playing profile's UUID; the chat answers only for the account
    /// it runs for): friends, invites, unread counts.
    ChatState { player: String },
    /// The talk with one friend; opening it marks it read.
    ChatTalk { player: String, friend: String },
    ChatSend {
        player: String,
        friend: String,
        text: String,
    },
    /// Accept an invite, or turn it down.
    ChatAnswer {
        player: String,
        friend: String,
        accept: bool,
    },
    /// Block a friend: the friendship ends and the talk is forgotten on both sides.
    ChatBlock { player: String, friend: String },
    /// Whether the game can be replaced by one with the new mods without closing first
    /// (see `aerion_mod::handover`).
    CanHandOver,
    /// Start that second game. The asking one has left its world and noted it, and waits; the
    /// new window gets the size of its own.
    HandOver {
        #[serde(default)]
        width: u32,
        #[serde(default)]
        height: u32,
        /// `x,y,maximized` of its window, for the new one to appear right there.
        place: Option<String>,
    },
}

/// The folder one instance's game and the launcher talk through.
pub fn dir(paths: &Paths, instance_id: &str) -> PathBuf {
    paths
        .aerion_mod_dir()
        .join("game-mods")
        .join(super::safe_id(instance_id))
}

/// An empty folder for a game about to start: nothing left over from the last one.
pub fn reset(dir: &Path) -> Result<()> {
    let _ = std::fs::remove_dir_all(dir);
    std::fs::create_dir_all(dir).at(dir)
}

/// The requests waiting, oldest name first; each is read once and removed. One that can't be
/// read comes as `None`, so it still gets an answer.
pub fn take(dir: &Path) -> Vec<(String, Option<Request>)> {
    let mut names: Vec<String> = std::fs::read_dir(dir)
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| e.file_name().into_string().ok())
        .filter(|n| {
            n.strip_suffix(REQUEST).is_some_and(|id| {
                !id.is_empty() && id.len() <= 40 && id.bytes().all(|b| b.is_ascii_alphanumeric())
            })
        })
        .collect();
    names.sort();
    names
        .into_iter()
        .filter_map(|n| {
            let path = dir.join(&n);
            let small =
                std::fs::metadata(&path).is_ok_and(|m| m.is_file() && m.len() <= MAX_REQUEST);
            let bytes = small.then(|| std::fs::read(&path).ok()).flatten();
            // Not removed = it would be answered again and again.
            std::fs::remove_file(&path).ok()?;
            let id = n.strip_suffix(REQUEST)?.to_owned();
            Some((id, bytes.and_then(|b| serde_json::from_slice(&b).ok())))
        })
        .collect()
}

pub fn reply(dir: &Path, id: &str, body: &impl Serialize) -> Result<()> {
    let bytes = serde_json::to_vec(body).map_err(|e| crate::Error::parse("reply", e))?;
    crate::util::fs::atomic_write_sync(&dir.join(format!("{id}{REPLY}")), &bytes)
}

/// Tells the game the chat changed ([`CHAT_SIGNAL`]).
pub fn signal_chat(dir: &Path, body: &impl Serialize) -> Result<()> {
    let bytes = serde_json::to_vec(body).map_err(|e| crate::Error::parse("chat", e))?;
    crate::util::fs::atomic_write_sync(&dir.join(CHAT_SIGNAL), &bytes)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn requests_are_read_once_and_answered() {
        let tmp = tempfile::tempdir().unwrap();
        let d = tmp.path().join("x");
        reset(&d).unwrap();
        let put = |n: &str, t: &str| std::fs::write(d.join(n), t).unwrap();
        put(
            "1.request.json",
            r#"{"op":"search","kind":"mod","query":"zoom"}"#,
        );
        put(
            "2.request.json",
            r#"{"op":"switch","file":"a.jar","on":false}"#,
        );
        put("3.request.json", "{broken");
        put("4.request.json", r#"{"op":"update","file":null}"#);
        put("5.request.json.tmp", "{}");
        put("..request.json", "{}");
        let got = take(&d);
        assert_eq!(
            got[0].1,
            Some(Request::Search {
                kind: ContentKind::Mod,
                query: "zoom".into(),
                offset: 0
            })
        );
        assert_eq!(
            got[1].1,
            Some(Request::Switch {
                file: "a.jar".into(),
                on: false,
                also: false
            })
        );
        assert_eq!(got[2], ("3".into(), None));
        assert_eq!(got[3].1, Some(Request::Update { file: None }));
        assert_eq!(got.len(), 4);
        assert!(take(&d).is_empty());
        reply(&d, "1", &serde_json::json!({"ok": true})).unwrap();
        assert!(d.join("1.reply.json").is_file());
        reset(&d).unwrap();
        assert!(!d.join("1.reply.json").exists());
    }

    #[test]
    fn chat_requests_read_as_the_mod_writes_them() {
        let read = |t: &str| serde_json::from_str::<Request>(t).unwrap();
        let (p, f) = (String::from("p"), String::from("f"));
        assert_eq!(
            read(r#"{"op":"chatState","player":"p"}"#),
            Request::ChatState { player: p.clone() }
        );
        assert_eq!(
            read(r#"{"op":"chatTalk","player":"p","friend":"f"}"#),
            Request::ChatTalk {
                player: p.clone(),
                friend: f.clone()
            }
        );
        assert_eq!(
            read(r#"{"op":"chatSend","player":"p","friend":"f","text":"hej"}"#),
            Request::ChatSend {
                player: p.clone(),
                friend: f.clone(),
                text: "hej".into()
            }
        );
        assert_eq!(
            read(r#"{"op":"chatAnswer","player":"p","friend":"f","accept":false}"#),
            Request::ChatAnswer {
                player: p.clone(),
                friend: f.clone(),
                accept: false
            }
        );
        assert_eq!(
            read(r#"{"op":"chatBlock","player":"p","friend":"f"}"#),
            Request::ChatBlock {
                player: p,
                friend: f
            }
        );
        // The signal file is never taken for a request.
        let tmp = tempfile::tempdir().unwrap();
        signal_chat(tmp.path(), &serde_json::json!({"rev": 1})).unwrap();
        assert!(take(tmp.path()).is_empty());
        assert!(tmp.path().join(CHAT_SIGNAL).is_file());
    }

    #[test]
    fn cloud_requests_read_as_the_mod_writes_them() {
        let read = |t: &str| serde_json::from_str::<Request>(t).unwrap();
        assert_eq!(read(r#"{"op":"ping"}"#), Request::Ping);
        assert_eq!(read(r#"{"op":"cloudWorlds"}"#), Request::CloudWorlds);
        assert_eq!(read(r#"{"op":"cloudConnect"}"#), Request::CloudConnect);
        assert_eq!(read(r#"{"op":"cloudBackups"}"#), Request::CloudBackups);
        assert_eq!(read(r#"{"op":"cloudOverview"}"#), Request::CloudOverview);
        assert_eq!(
            read(r#"{"op":"cloudSetEvery","on":true}"#),
            Request::CloudSetEvery { on: true }
        );
        assert_eq!(
            read(r#"{"op":"cloudRestore","backup":"abc"}"#),
            Request::CloudRestore {
                backup: "abc".into(),
                copy: false
            }
        );
        assert_eq!(
            read(r#"{"op":"cloudRestore","backup":"abc","copy":true}"#),
            Request::CloudRestore {
                backup: "abc".into(),
                copy: true
            }
        );
        assert_eq!(
            read(r#"{"op":"cloudHistory","folder":"Nowy świat"}"#),
            Request::CloudHistory {
                folder: "Nowy świat".into()
            }
        );
        assert_eq!(
            read(r#"{"op":"cloudSetWorld","folder":"Nowy świat","on":true}"#),
            Request::CloudSetWorld {
                folder: "Nowy świat".into(),
                on: true
            }
        );
    }
}
