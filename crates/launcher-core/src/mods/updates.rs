//! Applying mod updates, and taking the last ones back.
//!
//! Each update keeps the replaced files and the `content.json` of that moment in
//! `.backups/<id>`. Taking it back touches only what the update changed: mods added since stay.

use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use super::content::{ContentEntry, ContentManager, DISABLED, Manifest, UpdateInfo};
use super::model::VersionFile;
use crate::error::{IoContext, Result};
use crate::net::download::{DownloadItem, Downloader, VerifyMode};
use crate::progress::TaskCtx;
use crate::util::fs::{read_json, safe_file_name, write_json};
use crate::util::now_secs;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BackupInfo {
    pub id: String,
    pub created: i64,
    /// The replaced files, as `mods/name.jar`.
    pub files: Vec<String>,
}

/// One file to replace: what is there now and what comes in its place.
struct Swap {
    old: ContentEntry,
    update: UpdateInfo,
    file: VersionFile,
}

/// The name a replaced file has in [`BackupInfo::files`].
fn listed_name(e: &ContentEntry) -> String {
    format!("{}/{}", e.kind.folder(), e.file_name)
}

/// The entry an updated file has now: the same project, or the same file name for files whose
/// project isn't known.
fn updated_entry(now: &Manifest, old: &ContentEntry) -> Option<usize> {
    let same_project = |e: &&ContentEntry| {
        e.kind == old.kind
            && old.project_id.is_some()
            && e.provider == old.provider
            && e.project_id == old.project_id
    };
    let find = |f: &dyn Fn(&&ContentEntry) -> bool| now.entries.iter().position(|e| f(&e));
    find(&same_project).or_else(|| find(&|e| e.kind == old.kind && e.file_name == old.file_name))
}

/// The new version in the list of installed files.
fn note_update(m: &mut Manifest, swap: Swap) {
    let Swap { old, update, file } = swap;
    let entry = m
        .entries
        .iter_mut()
        .find(|e| e.kind == old.kind && e.file_name == old.file_name);
    if let Some(e) = entry {
        e.file_name = file.filename;
        e.version_id = Some(update.version.id);
        e.version_number = Some(update.version.version_number);
        e.release = Some(update.version.kind);
        e.sha1 = file.sha1.unwrap_or_default();
        e.size = file.size;
        e.modified = 0;
    }
}

impl ContentManager {
    fn backups_dir(&self) -> PathBuf {
        self.instance_dir.join(crate::paths::INSTANCE_BACKUPS)
    }

    /// Apply updates; the replaced files and `content.json` are kept in `.backups/<id>`
    /// so [`ContentManager::undo_last_update`] can restore them.
    pub async fn apply_updates(
        &self,
        downloader: &Downloader,
        updates: &[UpdateInfo],
        ctx: &TaskCtx,
    ) -> Result<BackupInfo> {
        self.bisect_guard()?;
        let id = chrono::Utc::now().format("%Y%m%d-%H%M%S").to_string();
        let backup = self.backups_dir().join(&id);
        let mut m = self.load().await;
        let swaps = match self.fetch(downloader, updates, ctx, &m, &backup).await {
            Ok(swaps) => swaps,
            Err(e) => {
                // Nothing in the game's folder has changed yet.
                let _ = tokio::fs::remove_dir_all(&backup).await;
                return Err(e);
            }
        };

        let mut files = Vec::new();
        let mut failed = None;
        for swap in swaps {
            match self.put_in_place(&swap, &backup).await {
                Ok(()) => {
                    files.push(listed_name(&swap.old));
                    note_update(&mut m, swap);
                }
                Err(e) => failed = Some(e),
            }
        }
        // Noted also when one file failed: what was replaced can still be taken back.
        self.save(&m).await?;
        let info = BackupInfo {
            id,
            created: now_secs(),
            files,
        };
        write_json(backup.join("backup.json"), &info).await?;
        match failed {
            Some(e) => Err(e),
            None => Ok(info),
        }
    }

    /// Download the new files next to the old ones, all or none. A new file of the same name
    /// takes the old one's place, so the old one is copied to the backup first.
    async fn fetch(
        &self,
        downloader: &Downloader,
        updates: &[UpdateInfo],
        ctx: &TaskCtx,
        installed: &Manifest,
        backup: &Path,
    ) -> Result<Vec<Swap>> {
        write_json(backup.join("content.json"), installed).await?;
        let mut swaps = Vec::new();
        let mut items = Vec::new();
        for u in updates {
            let old = installed
                .entries
                .iter()
                .find(|e| e.kind == u.kind && e.file_name == u.file_name);
            let (Some(old), Some(file)) = (old, u.version.primary_file()) else {
                continue;
            };
            let Some(url) = &file.url else { continue };
            safe_file_name(&file.filename)?;
            items.push(
                DownloadItem::new(url, self.folder(u.kind).join(&file.filename))
                    .hash(file.hash())
                    .size(Some(file.size)),
            );
            let src = old.path(&self.game_dir);
            if file.filename == old.file_name && src.is_file() {
                let kept = kept_at(backup, old, &src).await?;
                tokio::fs::copy(&src, &kept).await.at(&kept)?;
            }
            swaps.push(Swap {
                old: old.clone(),
                update: u.clone(),
                file: file.clone(),
            });
        }
        ctx.stage("stage.updateContent", None);
        downloader
            .run_together(items, &self.waiting_dir(), VerifyMode::Full, ctx)
            .await?;
        Ok(swaps)
    }

    /// Move the old file to the backup. When that fails (a running game may hold it), the new
    /// one goes: two versions of a mod side by side would stop the game from starting.
    async fn put_in_place(&self, swap: &Swap, backup: &Path) -> Result<()> {
        let Swap { old, file, .. } = swap;
        let src = old.path(&self.game_dir);
        let new_path = self.folder(old.kind).join(&file.filename);
        if file.filename != old.file_name && src.is_file() {
            let kept = kept_at(backup, old, &src).await?;
            if let Err(e) = tokio::fs::rename(&src, &kept).await {
                let _ = tokio::fs::remove_file(&new_path).await;
                return Err(crate::Error::io(&src, e));
            }
        }
        // A mod that is switched off stays off.
        if !old.enabled {
            let off = new_path.with_file_name(format!("{}{DISABLED}", file.filename));
            let _ = tokio::fs::rename(&new_path, off).await;
        }
        Ok(())
    }

    pub async fn backups(&self) -> Vec<BackupInfo> {
        let mut out = Vec::new();
        let Ok(mut rd) = tokio::fs::read_dir(self.backups_dir()).await else {
            return out;
        };
        while let Ok(Some(e)) = rd.next_entry().await {
            if let Ok(Some(b)) = read_json::<BackupInfo>(e.path().join("backup.json")).await {
                out.push(b);
            }
        }
        out.sort_by_key(|b| std::cmp::Reverse(b.created));
        out
    }

    /// Bring back the files the most recent update replaced. Everything else in the instance,
    /// such as mods added since, stays as it is.
    pub async fn undo_last_update(&self) -> Result<bool> {
        self.bisect_guard()?;
        let Some(latest) = self.backups().await.into_iter().next() else {
            return Ok(false);
        };
        let backup = self.backups_dir().join(&latest.id);
        let before: Manifest = read_json(backup.join("content.json"))
            .await?
            .unwrap_or_default();
        let mut now = self.load().await;
        for old in before.entries {
            if !latest.files.contains(&listed_name(&old)) {
                continue;
            }
            let was_at = old.path(&self.game_dir);
            let kept = kept_path(&backup, &old, &was_at);
            if !kept.is_file() {
                continue;
            }
            if let Some(i) = updated_entry(&now, &old) {
                let updated = now.entries.remove(i);
                let _ = tokio::fs::remove_file(updated.path(&self.game_dir)).await;
            }
            tokio::fs::rename(&kept, &was_at).await.at(&was_at)?;
            now.entries.push(old);
        }
        self.save(&now).await?;
        tokio::fs::remove_dir_all(&backup).await.at(&backup)?;
        Ok(true)
    }
}

/// Where a replaced file lies in the backup.
fn kept_path(backup: &Path, old: &ContentEntry, file: &Path) -> PathBuf {
    backup
        .join(old.kind.folder())
        .join(file.file_name().unwrap_or_default())
}

/// [`kept_path`], with its folder made.
async fn kept_at(backup: &Path, old: &ContentEntry, file: &Path) -> Result<PathBuf> {
    let kept = kept_path(backup, old, file);
    if let Some(folder) = kept.parent() {
        tokio::fs::create_dir_all(folder).await.at(folder)?;
    }
    Ok(kept)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::net::client::{Http, NetConfig};
    use crate::util::hash::sha1_hex;
    use wiremock::{Mock, MockServer, ResponseTemplate, matchers::any};

    const NEW: &[u8] = b"new";

    struct Setup {
        _dir: tempfile::TempDir,
        mods: PathBuf,
        content: ContentManager,
        downloader: Downloader,
        server: MockServer,
    }

    /// An instance with one mod, and a server that answers everything with [`NEW`].
    async fn with_mod(name: &str) -> Setup {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path().join("game");
        let mods = game.join("mods");
        std::fs::create_dir_all(&mods).unwrap();
        std::fs::write(mods.join(name), b"old").unwrap();
        let content = ContentManager::new(dir.path().into(), game);
        content.scan().await.unwrap();
        let server = MockServer::start().await;
        Mock::given(any())
            .respond_with(ResponseTemplate::new(200).set_body_bytes(NEW))
            .mount(&server)
            .await;
        Setup {
            _dir: dir,
            mods,
            content,
            downloader: Downloader::new(Http::new(&NetConfig::default()).unwrap(), 2),
            server,
        }
    }

    impl Setup {
        async fn update(&self, old: &str, new: &str) {
            let update: UpdateInfo = serde_json::from_value(serde_json::json!({
                "fileName": old, "kind": "mod", "title": "A", "current": "1",
                "version": {
                    "provider": "modrinth", "id": "v2", "projectId": "p", "name": "2",
                    "versionNumber": "2", "kind": "release", "gameVersions": [], "loaders": [],
                    "published": "", "downloads": 0, "dependencies": [], "pageUrl": null,
                    "files": [{
                        "url": format!("{}/{new}", self.server.uri()), "filename": new,
                        "size": NEW.len(), "sha1": sha1_hex(NEW), "sha512": null, "primary": true
                    }]
                }
            }))
            .unwrap();
            self.content
                .apply_updates(&self.downloader, &[update], &TaskCtx::new())
                .await
                .unwrap();
        }

        /// The mod files and what is in them.
        fn files(&self) -> Vec<(String, String)> {
            let mut out: Vec<_> = std::fs::read_dir(&self.mods)
                .unwrap()
                .flatten()
                .map(|e| {
                    let text = std::fs::read_to_string(e.path()).unwrap();
                    (e.file_name().to_string_lossy().into_owned(), text)
                })
                .collect();
            out.sort();
            out
        }

        async fn listed(&self) -> Vec<String> {
            let mut names: Vec<_> = self.content.entries().await;
            names.sort_by(|a, b| a.file_name.cmp(&b.file_name));
            names.into_iter().map(|e| e.file_name).collect()
        }
    }

    fn file(name: &str, text: &str) -> (String, String) {
        (name.to_owned(), text.to_owned())
    }

    #[tokio::test]
    async fn undo_keeps_mods_added_since() {
        let s = with_mod("a-1.jar").await;
        // The project is known, as for every mod an update was found for.
        let mut m = s.content.load().await;
        m.entries[0].provider = Some(crate::mods::model::Provider::Modrinth);
        m.entries[0].project_id = Some("p".into());
        s.content.save(&m).await.unwrap();

        s.update("a-1.jar", "a-2.jar").await;
        assert_eq!(s.files(), [file("a-2.jar", "new")]);
        std::fs::write(s.mods.join("mine.jar"), b"mine").unwrap();
        s.content.scan().await.unwrap();

        assert!(s.content.undo_last_update().await.unwrap());
        assert_eq!(
            s.files(),
            [file("a-1.jar", "old"), file("mine.jar", "mine")]
        );
        assert_eq!(s.listed().await, ["a-1.jar", "mine.jar"]);
        assert!(!s.content.undo_last_update().await.unwrap(), "only once");
    }

    #[tokio::test]
    async fn undo_when_the_file_name_stays() {
        for name in ["a.jar", "a.jar.disabled"] {
            let s = with_mod(name).await;
            s.update("a.jar", "a.jar").await;
            assert_eq!(s.files(), [file(name, "new")]);
            assert!(s.content.undo_last_update().await.unwrap());
            assert_eq!(s.files(), [file(name, "old")]);
        }
    }
}
