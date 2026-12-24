//! The chat history, kept on this computer only (the server forgets a message once delivered):
//! one file per account, `<data>/chat/<account id>.json`, the newest [`KEEP`] messages per friend.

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
}

pub struct History {
    path: PathBuf,
    by_friend: BTreeMap<String, Vec<ChatMessage>>,
}

impl History {
    pub fn file(data: &Path, account_id: &str) -> PathBuf {
        data.join("chat").join(format!("{account_id}.json"))
    }

    pub fn load(data: &Path, account_id: &str) -> Self {
        let path = Self::file(data, account_id);
        let by_friend = std::fs::read(&path)
            .ok()
            .and_then(|b| serde_json::from_slice(&b).ok())
            .unwrap_or_default();
        Self { path, by_friend }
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
    }

    pub fn save(&self) -> Result<()> {
        let bytes =
            serde_json::to_vec(&self.by_friend).map_err(|e| Error::Invalid(e.to_string()))?;
        if let Some(dir) = self.path.parent() {
            std::fs::create_dir_all(dir).map_err(|e| Error::io(dir, e))?;
        }
        crate::util::fs::atomic_write_sync(&self.path, &bytes)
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
        h.save().unwrap();
        let again = History::load(dir.path(), "acc");
        let ids: Vec<_> = again.of("f").iter().map(|m| m.id.as_str()).collect();
        assert_eq!(ids, ["a", "b"]);
        assert_eq!(again.last()["f"].id, "b");
    }
}
