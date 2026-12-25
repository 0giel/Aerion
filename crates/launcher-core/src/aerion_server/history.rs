//! The chat history, kept on this computer only (the server forgets a message once delivered):
//! one file per account, `<data>/chat/<account id>.json`, the newest [`KEEP`] messages per friend,
//! and beside it `<account id>.unread.json`: how many of each friend's messages nobody has read yet
//! (in the launcher or in the game, whichever opens the talk first).

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::error::{Error, Result};

/// Messages kept per friend.
pub const KEEP: usize = 1000;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ChatMessage {
    pub id: String,
    /// Written by this account (else by the friend).
    pub mine: bool,
    pub text: String,
    /// Seconds since 1970.
    pub sent: i64,
    /// Mine and not yet taken by the server (sent again later).
    #[serde(default, skip_serializing_if = "std::ops::Not::not")]
    pub pending: bool,
    /// Mine and refused by the server for good (the friendship ended meanwhile): never sent.
    #[serde(default, skip_serializing_if = "std::ops::Not::not")]
    pub failed: bool,
}

pub struct History {
    path: PathBuf,
    by_friend: BTreeMap<String, Vec<ChatMessage>>,
    unread: BTreeMap<String, u32>,
}

impl History {
    pub fn file(data: &Path, account_id: &str) -> PathBuf {
        data.join("chat").join(format!("{account_id}.json"))
    }

    fn unread_file(&self) -> PathBuf {
        self.path.with_extension("unread.json")
    }

    pub fn load(data: &Path, account_id: &str) -> Self {
        fn read<T: serde::de::DeserializeOwned + Default>(path: &Path) -> T {
            std::fs::read(path)
                .ok()
                .and_then(|b| serde_json::from_slice(&b).ok())
                .unwrap_or_default()
        }
        let path = Self::file(data, account_id);
        let mut h = Self {
            by_friend: read(&path),
            path,
            unread: BTreeMap::new(),
        };
        h.unread = read(&h.unread_file());
        h
    }

    /// Unread messages per friend (friends with none left out).
    pub fn unread(&self) -> &BTreeMap<String, u32> {
        &self.unread
    }

    /// The talk with a friend was opened; `true` when something was unread.
    pub fn read(&mut self, friend: &str) -> bool {
        self.unread.remove(friend).is_some()
    }

    pub fn of(&self, friend: &str) -> &[ChatMessage] {
        self.by_friend.get(friend).map_or(&[], Vec::as_slice)
    }

    /// The newest message with each friend (for the list).
    pub fn last(&self) -> BTreeMap<String, ChatMessage> {
        self.by_friend
            .iter()
            .filter_map(|(f, l)| Some((f.clone(), l.last()?.clone())))
            .collect()
    }

    /// Adds a message unless one with its id is already there; `true` when added.
    pub fn add(&mut self, friend: &str, msg: ChatMessage) -> bool {
        let list = self.by_friend.entry(friend.to_owned()).or_default();
        if list.iter().any(|m| m.id == msg.id) {
            return false;
        }
        if !msg.mine {
            *self.unread.entry(friend.to_owned()).or_default() += 1;
        }
        list.push(msg);
        list.sort_by_key(|m| m.sent);
        if list.len() > KEEP {
            list.drain(..list.len() - KEEP);
        }
        true
    }

    /// Marks one of mine as taken by the server.
    pub fn delivered(&mut self, friend: &str, id: &str) {
        if let Some(m) = self
            .by_friend
            .get_mut(friend)
            .and_then(|l| l.iter_mut().find(|m| m.id == id))
        {
            m.pending = false;
        }
    }

    /// Marks one of mine as refused for good: not sent again, shown as not sent.
    pub fn refused(&mut self, friend: &str, id: &str) {
        if let Some(m) = self
            .by_friend
            .get_mut(friend)
            .and_then(|l| l.iter_mut().find(|m| m.id == id))
        {
            m.pending = false;
            m.failed = true;
        }
    }

    /// Mine that the server hasn't taken yet, oldest first.
    pub fn pending(&self) -> Vec<(String, ChatMessage)> {
        let mut out: Vec<_> = self
            .by_friend
            .iter()
            .flat_map(|(f, l)| {
                l.iter()
                    .filter(|m| m.pending)
                    .map(move |m| (f.clone(), m.clone()))
            })
            .collect();
        out.sort_by_key(|(_, m)| m.sent);
        out
    }

    /// Forgets the talk with one friend (after a block, or when asked).
    pub fn clear(&mut self, friend: &str) {
        self.by_friend.remove(friend);
        self.unread.remove(friend);
    }

    pub fn save(&self) -> Result<()> {
        let bytes =
            serde_json::to_vec(&self.by_friend).map_err(|e| Error::Invalid(e.to_string()))?;
        if let Some(dir) = self.path.parent() {
            std::fs::create_dir_all(dir).map_err(|e| Error::io(dir, e))?;
        }
        crate::util::fs::atomic_write_sync(&self.path, &bytes)?;
        let unread = serde_json::to_vec(&self.unread).map_err(|e| Error::Invalid(e.to_string()))?;
        crate::util::fs::atomic_write_sync(&self.unread_file(), &unread)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn msg(id: &str, sent: i64, mine: bool) -> ChatMessage {
        ChatMessage {
            id: id.into(),
            mine,
            text: "hi".into(),
            sent,
            pending: mine,
            failed: false,
        }
    }

    #[test]
    fn keeps_order_drops_duplicates_and_survives_a_restart() {
        let dir = tempfile::tempdir().unwrap();
        let mut h = History::load(dir.path(), "acc");
        assert!(h.add("f", msg("b", 2, false)));
        assert!(h.add("f", msg("a", 1, true)));
        assert!(!h.add("f", msg("b", 2, false)), "a message fetched twice");
        assert_eq!(h.pending().len(), 1);
        h.delivered("f", "a");
        assert!(h.pending().is_empty());
        h.add("f", msg("c", 3, true));
        h.refused("f", "c");
        assert!(h.pending().is_empty(), "a refused one isn't sent again");
        assert!(h.of("f")[2].failed);
        h.save().unwrap();
        let again = History::load(dir.path(), "acc");
        let ids: Vec<_> = again.of("f").iter().map(|m| m.id.as_str()).collect();
        assert_eq!(ids, ["a", "b", "c"]);
        assert_eq!(again.last()["f"].id, "c");
        assert!(again.of("f")[2].failed, "kept as not sent after a restart");
        assert_eq!(
            again.unread().get("f"),
            Some(&1),
            "only theirs count, kept on disk"
        );
    }

    #[test]
    fn reading_and_clearing_forget_the_unread() {
        let dir = tempfile::tempdir().unwrap();
        let mut h = History::load(dir.path(), "acc");
        h.add("f", msg("a", 1, false));
        h.add("f", msg("b", 2, false));
        h.add("g", msg("c", 3, false));
        assert_eq!(h.unread().get("f"), Some(&2));
        assert!(h.read("f"));
        assert!(!h.read("f"), "nothing left to read");
        h.clear("g");
        assert!(h.unread().is_empty());
    }
}
