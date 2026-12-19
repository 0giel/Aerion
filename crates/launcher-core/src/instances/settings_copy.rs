//! Copy chosen settings files (game options, mod configs, server list…) from one instance's
//! game folder to others. Only files on a fixed list can be listed or copied: worlds, mods,
//! logs and the like never go this way, whatever the caller asks for.

use std::path::Path;

use serde::Serialize;

use crate::error::{Error, IoContext, Result};
use crate::util::fs::safe_join;

/// Root files that are settings.
const ROOT_FILES: [&str; 6] = [
    "options.txt",
    "optionsof.txt",
    "optionsshaders.txt",
    "servers.dat",
    "aerion-mirrors.json",
    "aerion-waypoints.json",
];
/// Mod configs: everything under it.
const CONFIG: &str = "config";
/// Enough for any real config folder; stops a runaway listing.
const MAX_FILES: usize = 5000;
const MAX_DEPTH: usize = 8;

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum SettingsGroup {
    /// Controls, video, sound (options.txt, OptiFine's, shaders').
    Game,
    /// Saved servers.
    Servers,
    /// Aerion's own (map waypoints, mirrors).
    Aerion,
    /// Files under `config/`.
    Mods,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct SettingsFile {
    /// Relative to the game folder, with `/`.
    pub path: String,
    pub size: u64,
    pub group: SettingsGroup,
}

fn group_of(path: &str) -> Option<SettingsGroup> {
    if let Some(rest) = path.strip_prefix("config/") {
        return (!rest.is_empty()).then_some(SettingsGroup::Mods);
    }
    match path {
        "options.txt" | "optionsof.txt" | "optionsshaders.txt" => Some(SettingsGroup::Game),
        "servers.dat" => Some(SettingsGroup::Servers),
        p if ROOT_FILES.contains(&p) => Some(SettingsGroup::Aerion),
        _ => None,
    }
}

/// Whether `path` (relative, `/`) is a settings file that may be copied.
fn allowed(path: &str) -> bool {
    !path.contains('\\')
        && !path
            .split('/')
            .any(|c| c.is_empty() || c == "." || c == "..")
        && group_of(path).is_some()
}

/// The settings files present in `game`, sorted by group then path. Links are skipped.
pub fn list(game: &Path) -> Vec<SettingsFile> {
    let mut out = Vec::new();
    for f in ROOT_FILES {
        if let Ok(m) = std::fs::symlink_metadata(game.join(f))
            && m.is_file()
        {
            out.push(SettingsFile {
                path: f.to_owned(),
                size: m.len(),
                group: group_of(f).unwrap_or(SettingsGroup::Aerion),
            });
        }
    }
    walk(&game.join(CONFIG), CONFIG, 0, &mut out);
    out.sort_by(|a, b| a.group.cmp(&b.group).then_with(|| a.path.cmp(&b.path)));
    out
}

fn walk(dir: &Path, rel: &str, depth: usize, out: &mut Vec<SettingsFile>) {
    if depth > MAX_DEPTH {
        return;
    }
    let Ok(rd) = std::fs::read_dir(dir) else {
        return;
    };
    for e in rd.flatten() {
        if out.len() >= MAX_FILES {
            return;
        }
        let Ok(ft) = e.file_type() else { continue };
        let name = e.file_name().to_string_lossy().into_owned();
        let path = format!("{rel}/{name}");
        if ft.is_dir() {
            walk(&e.path(), &path, depth + 1, out);
        } else if ft.is_file() && allowed(&path) {
            let size = e.metadata().map(|m| m.len()).unwrap_or(0);
            out.push(SettingsFile {
                path,
                size,
                group: SettingsGroup::Mods,
            });
        }
    }
}

/// Copy the chosen files from `from` into `to`, replacing what's there. Missing sources are
/// skipped. Returns how many were copied.
pub fn copy(from: &Path, to: &Path, paths: &[String]) -> Result<usize> {
    if from == to {
        return Ok(0);
    }
    let mut n = 0;
    for p in paths {
        if !allowed(p) {
            return Err(Error::UnsafePath(p.clone()));
        }
        let src = safe_join(from, p)?;
        match std::fs::symlink_metadata(&src) {
            Ok(m) if m.is_file() => {}
            _ => continue,
        }
        let dst = safe_join(to, p)?;
        if let Some(parent) = dst.parent() {
            std::fs::create_dir_all(parent).at(parent)?;
        }
        // Never write through a link the target may have in place.
        if std::fs::symlink_metadata(&dst).is_ok_and(|m| m.file_type().is_symlink()) {
            std::fs::remove_file(&dst).at(&dst)?;
        }
        std::fs::copy(&src, &dst).at(&dst)?;
        n += 1;
    }
    Ok(n)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn put(base: &Path, rel: &str, body: &str) {
        let p = base.join(rel);
        std::fs::create_dir_all(p.parent().unwrap()).unwrap();
        std::fs::write(p, body).unwrap();
    }

    #[test]
    fn lists_only_settings() {
        let d = tempfile::tempdir().unwrap();
        let g = d.path();
        put(g, "options.txt", "fov:1");
        put(g, "servers.dat", "x");
        put(g, "config/sodium-options.json", "{}");
        put(g, "config/a/b/c.toml", "k=1");
        put(g, "saves/w/level.dat", "x");
        put(g, "mods/m.jar", "x");
        put(g, "usercache.json", "[]");
        put(g, "servers.dat_old", "x");
        let paths: Vec<_> = list(g).into_iter().map(|f| f.path).collect();
        assert_eq!(
            paths,
            [
                "options.txt",
                "servers.dat",
                "config/a/b/c.toml",
                "config/sodium-options.json"
            ]
        );
    }

    #[test]
    fn copies_chosen_files_into_new_folders() {
        let d = tempfile::tempdir().unwrap();
        let (a, b) = (d.path().join("a"), d.path().join("b"));
        put(&a, "options.txt", "fov:1");
        put(&a, "config/x/y.json", "{}");
        put(&a, "config/skip.json", "{}");
        put(&b, "options.txt", "fov:0");
        let n = copy(
            &a,
            &b,
            &[
                "options.txt".into(),
                "config/x/y.json".into(),
                "config/gone.json".into(),
            ],
        )
        .unwrap();
        assert_eq!(n, 2);
        assert_eq!(
            std::fs::read_to_string(b.join("options.txt")).unwrap(),
            "fov:1"
        );
        assert!(b.join("config/x/y.json").is_file());
        assert!(!b.join("config/skip.json").exists());
    }

    #[test]
    fn refuses_other_paths() {
        let d = tempfile::tempdir().unwrap();
        let (a, b) = (d.path().join("a"), d.path().join("b"));
        put(&a, "saves/w/level.dat", "x");
        for bad in [
            "saves/w/level.dat",
            "../x",
            "config/../mods/m.jar",
            "config/",
            "/etc/passwd",
            "config\\x",
        ] {
            assert!(copy(&a, &b, &[bad.into()]).is_err(), "{bad}");
        }
    }
}
