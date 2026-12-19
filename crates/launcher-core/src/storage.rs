//! Disk space: how much each instance and the shared game files take, and which files can go
//! without losing anything (old logs, crash reports, caches the game or the launcher rebuilds).

use std::path::{Path, PathBuf};

use serde::Serialize;

use crate::paths::Paths;
use crate::util::fs::dir_size_sync;

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct InstanceUsage {
    pub id: String,
    pub name: String,
    pub bytes: u64,
    /// Of which can be cleaned.
    pub cleanable: u64,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct StorageReport {
    /// Biggest first.
    pub instances: Vec<InstanceUsage>,
    /// Minecraft versions, libraries and assets shared by the instances.
    pub game: u64,
    /// Java runtimes the launcher downloaded.
    pub java: u64,
    /// The launcher's own caches and logs.
    pub launcher: u64,
    pub launcher_cleanable: u64,
}

/// Launcher logs kept when cleaning (the newest).
const KEEP_LOGS: usize = 5;

/// Files in a game folder that can go: logs but the current ones, crash reports, profiler dumps
/// and Fabric's cache of prepared mods (made again at the next start).
pub fn instance_junk(game_dir: &Path) -> Vec<PathBuf> {
    let mut out = Vec::new();
    if let Ok(rd) = std::fs::read_dir(game_dir.join("logs")) {
        for e in rd.flatten() {
            let name = e.file_name().to_string_lossy().into_owned();
            if e.path().is_file() && name != "latest.log" && name != "debug.log" {
                out.push(e.path());
            }
        }
    }
    for dir in ["crash-reports", "debug", ".fabric/processedMods"] {
        let p = game_dir.join(dir);
        if p.is_dir() {
            out.push(p);
        }
    }
    out
}

/// The launcher's files that can go: downloaded pictures, leftovers of downloads, mod loader
/// installers (fetched again if ever needed) and old logs.
pub fn launcher_junk(paths: &Paths) -> Vec<PathBuf> {
    let mut out: Vec<PathBuf> = [
        paths.image_cache_dir(),
        paths.temp_dir(),
        paths.installers_dir(),
    ]
    .into_iter()
    .filter(|p| p.is_dir())
    .collect();
    if let Ok(rd) = std::fs::read_dir(paths.logs_dir()) {
        let mut logs: Vec<(std::time::SystemTime, PathBuf)> = rd
            .flatten()
            .filter(|e| e.path().is_file())
            .filter_map(|e| Some((e.metadata().ok()?.modified().ok()?, e.path())))
            .collect();
        logs.sort_by_key(|l| std::cmp::Reverse(l.0));
        out.extend(logs.into_iter().skip(KEEP_LOGS).map(|(_, p)| p));
    }
    out
}

fn size(p: &Path) -> u64 {
    if p.is_dir() {
        dir_size_sync(p)
    } else {
        p.metadata().map(|m| m.len()).unwrap_or(0)
    }
}

pub fn total(list: &[PathBuf]) -> u64 {
    list.iter().map(|p| size(p)).sum()
}

/// Delete the files; returns the bytes freed (what couldn't be deleted is skipped).
pub fn remove(list: &[PathBuf]) -> u64 {
    let mut freed = 0;
    for p in list {
        let n = size(p);
        let ok = if p.is_dir() {
            std::fs::remove_dir_all(p).is_ok()
        } else {
            std::fs::remove_file(p).is_ok()
        };
        if ok {
            freed += n;
        }
    }
    freed
}

/// `instances`: (id, name, instance folder, game folder). Reads the whole disk tree: run it off
/// the async threads.
pub fn report(paths: &Paths, instances: &[(String, String, PathBuf, PathBuf)]) -> StorageReport {
    let mut list: Vec<InstanceUsage> = instances
        .iter()
        .map(|(id, name, dir, game)| {
            // A game folder kept elsewhere (another launcher's) counts too.
            let mut bytes = size(dir);
            if !game.starts_with(dir) {
                bytes += size(game);
            }
            InstanceUsage {
                id: id.clone(),
                name: name.clone(),
                bytes,
                cleanable: total(&instance_junk(game)),
            }
        })
        .collect();
    list.sort_by_key(|i| std::cmp::Reverse(i.bytes));
    let launcher_parts = [
        paths.http_cache_dir(),
        paths.image_cache_dir(),
        paths.texture_cache_dir(),
        paths.temp_dir(),
        paths.installers_dir(),
        paths.logs_dir(),
    ];
    StorageReport {
        instances: list,
        game: [
            paths.versions_dir(),
            paths.libraries_dir(),
            paths.assets_dir(),
        ]
        .iter()
        .map(|p| size(p))
        .sum(),
        java: size(&paths.runtimes_dir()),
        launcher: launcher_parts.iter().map(|p| size(p)).sum(),
        launcher_cleanable: total(&launcher_junk(paths)),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn junk_keeps_current_logs_and_player_files() {
        let dir = tempfile::tempdir().unwrap();
        let g = dir.path();
        for f in [
            "logs/latest.log",
            "logs/debug.log",
            "logs/2026-12-01-1.log.gz",
            "crash-reports/crash-1.txt",
            ".fabric/processedMods/x.jar",
            "saves/World/level.dat",
            "screenshots/a.png",
            "options.txt",
        ] {
            let p = g.join(f);
            std::fs::create_dir_all(p.parent().unwrap()).unwrap();
            std::fs::write(&p, b"12345").unwrap();
        }
        let junk = instance_junk(g);
        assert_eq!(junk.len(), 3);
        assert_eq!(total(&junk), 15);
        assert_eq!(remove(&junk), 15);
        for kept in [
            "logs/latest.log",
            "logs/debug.log",
            "saves/World/level.dat",
            "screenshots/a.png",
            "options.txt",
        ] {
            assert!(g.join(kept).is_file(), "{kept}");
        }
        assert!(!g.join("crash-reports").exists() && !g.join(".fabric/processedMods").exists());
    }
}
