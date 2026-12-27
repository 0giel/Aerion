//! Copying an instance: its worlds, mods and settings under a new name.
//!
//! A copy counts as an instance only once every file is there: `instance.json` is written last.
//! One that fails is removed; one cut off (launcher closed, power cut) is found by the
//! [`UNFINISHED`] mark and removed later. Until then it isn't on the list, so nobody can play or
//! delete it by mistake.

use std::path::Path;

use super::{FILE, GAME_DIR_MARKER, Instance, InstanceManager, regenerated_by_game};
use crate::cloud::upload_zip_time;
use crate::error::{IoContext, Result};
use crate::util::fs::copy_dir_sync;
use crate::util::names::validate_display_name;
use crate::util::now_secs;

/// Lies in the folder of a copy that isn't complete yet.
const UNFINISHED: &str = ".copying";

/// Where the game folder is inside an instance's own folder.
const GAME: &str = "minecraft";

impl InstanceManager {
    /// Copy an instance (worlds, mods, configs) under a new name.
    pub async fn clone_instance(&self, id: &str, new_name: &str) -> Result<Instance> {
        let name = validate_display_name(new_name)?;
        let src = self.get(id).await?;
        let _g = self.lock.lock().await;
        self.remove_unfinished().await;
        let name = self.free_name(&name).await;
        let new_id = self.unique_id(&name);
        let from = self.dir(id)?;
        let from_game = self.game_dir_of(&src)?;
        let to = self.root.join(&new_id);
        let copy = Instance {
            id: new_id,
            name,
            created_at: now_secs(),
            last_played: None,
            play_time_secs: 0,
            launches: 0,
            // A game folder elsewhere is copied into the new instance's own folder.
            game_dir: None,
            ..src
        };

        let target = to.clone();
        let copied = crate::util::blocking(move || copy_files(&from, &from_game, &target)).await;
        let done = match copied {
            Ok(()) => self.write(&copy).await,
            Err(e) => Err(e),
        };
        if let Err(e) = done {
            let _ = tokio::fs::remove_dir_all(&to).await;
            return Err(e);
        }
        let _ = tokio::fs::remove_file(to.join(UNFINISHED)).await;
        Ok(copy)
    }

    /// Remove what a launcher closed half-way left (called when the launcher starts): copies of
    /// instances cut off, and worlds packed for Google Drive.
    pub async fn remove_leftovers(&self) {
        let started = crate::util::now_millis();
        {
            let _g = self.lock.lock().await;
            self.remove_unfinished().await;
        }
        for inst in self.list().await {
            let Ok(dir) = self.dir(&inst.id) else {
                continue;
            };
            let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
                continue;
            };
            while let Ok(Some(e)) = rd.next_entry().await {
                let made = upload_zip_time(&e.file_name().to_string_lossy());
                if made.is_some_and(|at| at < started) {
                    let _ = tokio::fs::remove_file(e.path()).await;
                }
            }
        }
    }

    async fn remove_unfinished(&self) {
        let Ok(mut rd) = tokio::fs::read_dir(&self.root).await else {
            return;
        };
        while let Ok(Some(e)) = rd.next_entry().await {
            let dir = e.path();
            // With `instance.json` the copy is complete; only the mark was left.
            if dir.join(UNFINISHED).is_file() && !dir.join(FILE).exists() {
                tracing::info!(folder = %dir.display(), "removing an unfinished copy");
                let _ = tokio::fs::remove_dir_all(&dir).await;
            }
        }
    }
}

/// The instance's own files and its game folder (which may lie elsewhere), without what belongs
/// only to the original: its `instance.json`, update backups, and what the game makes itself.
fn copy_files(from: &Path, from_game: &Path, to: &Path) -> Result<()> {
    std::fs::create_dir_all(to).at(to)?;
    let mark = to.join(UNFINISHED);
    std::fs::write(&mark, b"").at(&mark)?;

    // Only entries right in these two folders are left out: a world or a mod's settings deeper
    // down may well be called "logs".
    let is_in = |folder: &Path, p: &Path| p.parent() == Some(folder);
    copy_dir_sync(from, to, &|p| {
        is_in(from, p)
            && p.file_name().is_some_and(|n| {
                [FILE, GAME, UNFINISHED, crate::paths::INSTANCE_BACKUPS]
                    .iter()
                    .any(|own| n == *own)
                    || upload_zip_time(&n.to_string_lossy()).is_some()
            })
    })?;
    if from_game.is_dir() {
        copy_dir_sync(from_game, &to.join(GAME), &|p| {
            is_in(from_game, p)
                && p.file_name().is_some_and(|n| {
                    n == GAME_DIR_MARKER || regenerated_by_game(&n.to_string_lossy())
                })
        })?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::super::tests::spec;
    use super::*;

    /// An instance with a world in a folder outside the launcher's data.
    async fn with_folder_elsewhere(root: &Path) -> (InstanceManager, Instance, std::path::PathBuf) {
        let m = InstanceManager::new(root.join("instances"));
        let game = root.join("other-drive/game");
        let mut s = spec("Original");
        s.game_dir = Some(game.clone());
        let inst = m.create(s).await.unwrap();
        std::fs::create_dir_all(game.join("saves/World")).unwrap();
        std::fs::write(game.join("saves/World/level.dat"), b"precious").unwrap();
        (m, inst, game)
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn a_failed_copy_leaves_nothing_behind() {
        use std::os::unix::fs::PermissionsExt;
        let t = tempfile::tempdir().unwrap();
        let (m, original, game) = with_folder_elsewhere(t.path()).await;
        // Stands for a full disk: the copy stops half-way.
        let unreadable = game.join("zz");
        std::fs::write(&unreadable, b"x").unwrap();
        std::fs::set_permissions(&unreadable, std::fs::Permissions::from_mode(0o000)).unwrap();
        if std::fs::read(&unreadable).is_ok() {
            return; // Run as root: nothing is unreadable.
        }

        m.clone_instance(&original.id, "Copy").await.unwrap_err();
        let ids: Vec<_> = m.list().await.into_iter().map(|i| i.id).collect();
        assert_eq!(ids, [original.id]);
        assert!(!m.dir("Copy").unwrap().exists());
        assert!(game.join("saves/World/level.dat").is_file());
    }

    /// Older versions left half-copies that point at the original's folder.
    #[tokio::test]
    async fn deleting_never_takes_another_instances_folder() {
        let t = tempfile::tempdir().unwrap();
        let (m, original, game) = with_folder_elsewhere(t.path()).await;
        let broken = m.dir("Original (2)").unwrap();
        std::fs::create_dir_all(&broken).unwrap();
        std::fs::copy(m.dir(&original.id).unwrap().join(FILE), broken.join(FILE)).unwrap();

        m.delete("Original (2)").await.unwrap();
        assert!(game.join("saves/World/level.dat").is_file());
        m.delete(&original.id).await.unwrap();
        assert!(!game.exists(), "its own instance does take it");
    }

    #[tokio::test]
    async fn a_copy_cut_off_is_cleared_away() {
        let t = tempfile::tempdir().unwrap();
        let (m, original, _) = with_folder_elsewhere(t.path()).await;
        let cut_off = m.dir("Cut off").unwrap();
        std::fs::create_dir_all(cut_off.join(GAME)).unwrap();
        std::fs::write(cut_off.join(UNFINISHED), b"").unwrap();
        let packed = crate::cloud::upload_zip(&m.dir(&original.id).unwrap(), 1);
        std::fs::write(&packed, b"").unwrap();
        let copy = m.clone_instance(&original.id, "Copy").await.unwrap();
        let copy_dir = m.dir(&copy.id).unwrap();
        assert!(!crate::cloud::upload_zip(&copy_dir, 1).exists());
        assert!(!copy_dir.join(UNFINISHED).exists());

        std::fs::create_dir_all(&cut_off).unwrap();
        std::fs::write(cut_off.join(UNFINISHED), b"").unwrap();
        m.remove_leftovers().await;
        assert!(!cut_off.exists() && !packed.exists());
        assert!(m.get(&copy.id).await.is_ok() && m.get(&original.id).await.is_ok());
    }

    #[tokio::test]
    async fn only_the_games_own_logs_are_left_out() {
        let t = tempfile::tempdir().unwrap();
        let (m, original, game) = with_folder_elsewhere(t.path()).await;
        for f in [
            "logs/latest.log",
            "config/shop/logs/a.txt",
            "saves/natives/level.dat",
        ] {
            let f = game.join(f);
            std::fs::create_dir_all(f.parent().unwrap()).unwrap();
            std::fs::write(f, b"x").unwrap();
        }
        let copy = m.clone_instance(&original.id, "Copy").await.unwrap();
        let g = m.game_dir(&copy.id).unwrap();
        assert!(!g.join("logs").exists());
        assert!(g.join("config/shop/logs/a.txt").is_file());
        assert!(g.join("saves/natives/level.dat").is_file());
        assert!(g.join("saves/World/level.dat").is_file());
        assert_eq!(copy.game_dir, None);
    }
}
