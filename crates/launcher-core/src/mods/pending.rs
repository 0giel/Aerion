//! Changes to a running game's mods that wait for it to close (`pending.json` next to
//! `content.json`): Windows doesn't let a loaded jar be renamed or deleted, and a mod whose jar
//! changes under it can crash the game. Added from the game's menu, applied when the game closes
//! and before it starts.

use std::collections::HashSet;

use serde::{Deserialize, Serialize};

use super::content::{ContentManager, UpdateInfo};
use super::model::ContentKind;
use crate::error::Result;
use crate::util::fs::{read_json, write_json};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PendingChange {
    /// The jar in `mods/`.
    pub file: String,
    pub action: PendingAction,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum PendingAction {
    Off,
    Remove,
    Update(Box<UpdateInfo>),
}

impl PendingAction {
    pub fn name(&self) -> &'static str {
        match self {
            PendingAction::Off => "off",
            PendingAction::Remove => "remove",
            PendingAction::Update(_) => "update",
        }
    }
}

/// The jars that won't be loaded any more once the changes are applied.
pub fn leaving(changes: &[PendingChange]) -> HashSet<String> {
    changes
        .iter()
        .filter(|c| !matches!(c.action, PendingAction::Update(_)))
        .map(|c| c.file.clone())
        .collect()
}

impl ContentManager {
    /// The changes waiting for the game to close.
    pub async fn pending(&self) -> Vec<PendingChange> {
        read_json(self.pending_path())
            .await
            .ok()
            .flatten()
            .unwrap_or_default()
    }

    /// Plan a change for a file, in place of one it already had; `None` takes it back.
    pub async fn set_pending(&self, file: &str, action: Option<PendingAction>) -> Result<()> {
        crate::util::fs::safe_file_name(file)?;
        let mut all = self.pending().await;
        all.retain(|c| c.file != file);
        if let Some(action) = action {
            all.push(PendingChange {
                file: file.to_owned(),
                action,
            });
        }
        self.save_pending(&all).await
    }

    async fn save_pending(&self, all: &[PendingChange]) -> Result<()> {
        if all.is_empty() {
            let _ = tokio::fs::remove_file(self.pending_path()).await;
            return Ok(());
        }
        write_json(self.pending_path(), &all).await
    }

    /// Switch off and remove what was waiting. A file that is still held stays planned for the
    /// next time. The updates to install are handed over (and no longer wait: one that can't be
    /// downloaded must not hold up every start from now on).
    pub async fn apply_pending(&self) -> Result<Vec<UpdateInfo>> {
        let all = self.pending().await;
        if all.is_empty() {
            return Ok(Vec::new());
        }
        let mut updates = Vec::new();
        let mut held = Vec::new();
        for c in all {
            let done = match &c.action {
                PendingAction::Off => self.set_enabled(ContentKind::Mod, &c.file, false).await,
                PendingAction::Remove => self.remove(ContentKind::Mod, &c.file).await,
                PendingAction::Update(u) => {
                    updates.push((**u).clone());
                    Ok(())
                }
            };
            if let Err(e) = done {
                tracing::warn!(file = %c.file, error = %e, "a planned mod change has to wait");
                held.push(c);
            }
        }
        self.save_pending(&held).await?;
        // Only what is still there in the version the update was found for.
        let entries = self.scan().await?;
        updates.retain(|u| {
            entries
                .iter()
                .any(|e| e.kind == u.kind && e.file_name == u.file_name)
        });
        Ok(updates)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn changes_wait_and_then_apply() {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("minecraft/mods");
        std::fs::create_dir_all(&mods).unwrap();
        for f in ["a.jar", "b.jar", "c.jar"] {
            std::fs::write(mods.join(f), f).unwrap();
        }
        let m = ContentManager::new(dir.path().into(), dir.path().join("minecraft"));
        assert!(m.pending().await.is_empty());
        for f in ["a.jar", "b.jar", "c.jar", "gone.jar"] {
            m.set_pending(f, Some(PendingAction::Off)).await.unwrap();
        }
        m.set_pending("b.jar", Some(PendingAction::Remove))
            .await
            .unwrap();
        m.set_pending("c.jar", None).await.unwrap();
        assert!(
            m.set_pending("../x.jar", Some(PendingAction::Off))
                .await
                .is_err()
        );
        assert_eq!(m.pending().await.len(), 3);
        // Nothing on disk changes until the game has closed.
        assert!(mods.join("a.jar").is_file() && mods.join("b.jar").is_file());

        assert!(m.apply_pending().await.unwrap().is_empty());
        assert!(mods.join("a.jar.disabled").is_file() && !mods.join("a.jar").exists());
        assert!(!mods.join("b.jar").exists());
        assert!(mods.join("c.jar").is_file());
        assert!(m.pending().await.is_empty());
        assert!(!dir.path().join("pending.json").exists());
    }
}
