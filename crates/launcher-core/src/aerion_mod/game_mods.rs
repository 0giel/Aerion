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
const REPLY: &str = ".reply.json";
const MAX_REQUEST: u64 = 16 * 1024;

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(tag = "op", rename_all = "camelCase", rename_all_fields = "camelCase")]
pub enum Request {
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
    /// A Modrinth project's page: its description as plain text.
    Describe { project: String },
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

/// A project's page (Markdown or HTML) as lines of plain text for the game, which draws no
/// pictures, links or tables: `(heading, text)`, at most `MAX_LINES`, with one empty line between
/// paragraphs.
pub fn plain_lines(body: &str) -> Vec<(bool, String)> {
    use regex::Regex;
    use std::sync::LazyLock;
    static COMMENT: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"(?s)<!--.*?-->").unwrap());
    static BREAK: LazyLock<Regex> = LazyLock::new(|| {
        Regex::new(r"(?i)<br\s*/?>|</(p|div|h[1-6]|tr|blockquote|pre|center)>|<(li)[^>]*>").unwrap()
    });
    static HEAD: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"(?i)<h[1-6][^>]*>").unwrap());
    static TAG: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"(?s)<[^>]*>").unwrap());
    static IMAGE: LazyLock<Regex> =
        LazyLock::new(|| Regex::new(r"!\[[^\]]*\]\([^)]*\)|!\[[^\]]*\]\[[^\]]*\]").unwrap());
    static LINK: LazyLock<Regex> =
        LazyLock::new(|| Regex::new(r"\[([^\]]*)\]\([^)]*\)|\[([^\]]*)\]\[[^\]]*\]").unwrap());
    static REFERENCE: LazyLock<Regex> =
        LazyLock::new(|| Regex::new(r"^\s*\[[^\]]+\]:\s*\S+").unwrap());
    static RULE: LazyLock<Regex> =
        LazyLock::new(|| Regex::new(r"^\s*([-*_=]\s*){3,}$|^\s*\|?\s*:?-{2,}").unwrap());
    static MARKS: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"\*\*|__|~~|`").unwrap());
    const MAX_LINES: usize = 150;

    let text = COMMENT.replace_all(body, "");
    let text = HEAD.replace_all(&text, "\n# ");
    let text = BREAK.replace_all(&text, |c: &regex::Captures| {
        if c.get(2).is_some() {
            "\n- ".to_owned()
        } else {
            "\n".to_owned()
        }
    });
    let text = TAG.replace_all(&text, "");
    let mut out: Vec<(bool, String)> = Vec::new();
    for raw in text.lines() {
        let line = raw.trim();
        if line.starts_with("```") || REFERENCE.is_match(line) || RULE.is_match(line) {
            continue;
        }
        let line = IMAGE.replace_all(line, "");
        let line = LINK.replace_all(&line, |c: &regex::Captures| {
            c.get(1).or(c.get(2)).map_or("", |m| m.as_str()).to_owned()
        });
        let line = MARKS.replace_all(&line, "");
        let mut line = line
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&");
        let mut heading = false;
        if line.starts_with('#') {
            heading = true;
            line = line.trim_start_matches('#').to_owned();
        } else if let Some(rest) = line
            .strip_prefix("- ")
            .or(line.strip_prefix("* "))
            .or(line.strip_prefix("+ "))
        {
            line = format!("• {rest}");
        } else if let Some(rest) = line.strip_prefix('>') {
            line = rest.to_owned();
        }
        if line.contains('|') {
            line = line
                .split('|')
                .map(str::trim)
                .filter(|c| !c.is_empty())
                .collect::<Vec<_>>()
                .join(" · ");
        }
        let line = line.split_whitespace().collect::<Vec<_>>().join(" ");
        let empty = line.is_empty() || line == "•";
        if empty {
            if out.last().is_some_and(|(_, l)| !l.is_empty()) {
                out.push((false, String::new()));
            }
            continue;
        }
        // A heading stands apart from what came before it.
        if heading && out.last().is_some_and(|(_, l)| !l.is_empty()) {
            out.push((false, String::new()));
        }
        out.push((heading, line.chars().take(3000).collect()));
        if out.len() >= MAX_LINES {
            break;
        }
    }
    while out.last().is_some_and(|(_, l)| l.is_empty()) {
        out.pop();
    }
    out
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pages_become_plain_lines() {
        let md = "# Sodium\n\n![logo](x.png) [![badge](b.svg)](https://x)\n\n**Fast** rendering, see [the wiki](https://w).\n\n<!-- hidden -->\n## Features\n- one\n* `two`\n\n| a | b |\n|---|---|\n| 1 | 2 |\n---\n[ref]: https://x\n<p align=\"center\">Made &amp; kept<br>by us</p>";
        let lines = plain_lines(md);
        let text: Vec<&str> = lines.iter().map(|(_, l)| l.as_str()).collect();
        assert_eq!(
            text,
            [
                "Sodium",
                "",
                "Fast rendering, see the wiki.",
                "",
                "Features",
                "• one",
                "• two",
                "",
                "a · b",
                "1 · 2",
                "Made & kept",
                "by us"
            ]
        );
        assert!(lines[0].0 && lines[4].0 && !lines[2].0);
        let html = "<h2>Title</h2><p>Text <b>bold</b></p><ul><li>a</li><li>b</li></ul>";
        let text: Vec<String> = plain_lines(html).into_iter().map(|(_, l)| l).collect();
        assert_eq!(text, ["Title", "Text bold", "", "• a", "• b"]);
        assert_eq!(plain_lines(&"x\n".repeat(500)).len(), 150);
    }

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
}
