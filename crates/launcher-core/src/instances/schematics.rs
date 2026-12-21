//! Schematics in `<game>/schematics` (the folder Litematica reads), with sub-folders.

use std::path::{Path, PathBuf};

use serde::Serialize;

use crate::error::{Error, IoContext, Result};
use crate::util::fs::{safe_file_name, safe_join};

/// Litematica's own files plus the other formats it can load.
pub const EXTENSIONS: [&str; 4] = ["litematic", "schem", "schematic", "nbt"];

/// Folders this deep below `schematics` are not listed (a guard against huge trees).
const MAX_DEPTH: usize = 6;

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct Schematic {
    /// Path inside `schematics`, with `/` between folders (`houses/castle.litematic`).
    pub path: String,
    pub size_bytes: u64,
    /// Unix seconds.
    pub modified: i64,
}

fn folder(game_dir: &Path) -> PathBuf {
    game_dir.join("schematics")
}

fn has_extension(name: &str) -> bool {
    let lower = name.to_ascii_lowercase();
    EXTENSIONS.iter().any(|e| {
        lower
            .strip_suffix(e)
            .is_some_and(|s| s.len() > 1 && s.ends_with('.'))
    })
}

/// A schematic path from the UI: a listed file, never outside the folder or through a link.
pub fn path(game_dir: &Path, rel: &str) -> Result<PathBuf> {
    let unsafe_path = || Error::UnsafePath(rel.to_owned());
    let parts: Vec<&str> = rel.split('/').collect();
    if parts.len() > MAX_DEPTH + 1
        || parts.iter().any(|p| safe_file_name(p).is_err())
        || !has_extension(parts[parts.len() - 1])
    {
        return Err(unsafe_path());
    }
    let base = folder(game_dir);
    let full = safe_join(&base, rel)?;
    // A linked folder could lead anywhere: the list skips them, so does this.
    let mut at = base;
    for p in &parts {
        at.push(p);
        if std::fs::symlink_metadata(&at).is_ok_and(|m| m.file_type().is_symlink()) {
            return Err(unsafe_path());
        }
    }
    Ok(full)
}

/// Newest first.
pub fn list(game_dir: &Path) -> Vec<Schematic> {
    let mut out = Vec::new();
    walk(&folder(game_dir), "", 0, &mut out);
    out.sort_by(|a, b| b.modified.cmp(&a.modified).then(a.path.cmp(&b.path)));
    out
}

fn walk(dir: &Path, prefix: &str, depth: usize, out: &mut Vec<Schematic>) {
    for e in std::fs::read_dir(dir).into_iter().flatten().flatten() {
        let Some(name) = e.file_name().to_str().map(str::to_owned) else {
            continue;
        };
        if name.starts_with('.') {
            continue;
        }
        // `DirEntry::metadata` does not follow links, so linked files and folders are skipped.
        let Ok(meta) = e.metadata() else { continue };
        let rel = format!("{prefix}{name}");
        if meta.is_dir() {
            if depth < MAX_DEPTH {
                walk(&e.path(), &format!("{rel}/"), depth + 1, out);
            }
        } else if meta.is_file() && has_extension(&name) {
            out.push(Schematic {
                path: rel,
                size_bytes: meta.len(),
                modified: meta.modified().map(crate::util::unix_secs).unwrap_or(0),
            });
        }
    }
}

/// Copy schematic files into the folder (top level). A name that is taken gets ` (2)`, ` (3)`…
/// Files of other kinds are skipped. Returns how many were copied.
pub fn add(game_dir: &Path, sources: &[PathBuf]) -> Result<u32> {
    let dir = folder(game_dir);
    let mut n = 0;
    for src in sources {
        let Some(name) = src.file_name().and_then(|n| n.to_str()) else {
            continue;
        };
        if safe_file_name(name).is_err() || !has_extension(name) || !src.is_file() {
            continue;
        }
        std::fs::create_dir_all(&dir).at(&dir)?;
        let dest = free_name(&dir, name);
        let tmp = dir.join(format!(".{name}.copying"));
        std::fs::copy(src, &tmp).at(src)?;
        std::fs::rename(&tmp, &dest).at(&dest)?;
        n += 1;
    }
    Ok(n)
}

fn free_name(dir: &Path, name: &str) -> PathBuf {
    let first = dir.join(name);
    if !first.exists() {
        return first;
    }
    let (stem, ext) = name.rsplit_once('.').unwrap_or((name, ""));
    (2..)
        .map(|i| dir.join(format!("{stem} ({i}).{ext}")))
        .find(|p| !p.exists())
        .unwrap_or(first)
}

pub fn delete(game_dir: &Path, rel: &str) -> Result<()> {
    let p = path(game_dir, rel)?;
    std::fs::remove_file(&p).at(&p)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lists_schematics_in_folders_newest_first() {
        let dir = tempfile::tempdir().unwrap();
        let s = dir.path().join("schematics");
        std::fs::create_dir_all(s.join("houses")).unwrap();
        std::fs::write(s.join("farm.litematic"), b"a").unwrap();
        std::fs::write(s.join("houses/Castle.SCHEM"), b"bb").unwrap();
        std::fs::write(s.join("notes.txt"), b"x").unwrap();
        std::fs::write(s.join(".hidden.litematic"), b"x").unwrap();
        let names: Vec<String> = list(dir.path()).into_iter().map(|s| s.path).collect();
        assert_eq!(names.len(), 2);
        assert!(names.contains(&"farm.litematic".to_owned()));
        assert!(names.contains(&"houses/Castle.SCHEM".to_owned()));
        delete(dir.path(), "houses/Castle.SCHEM").unwrap();
        assert_eq!(list(dir.path()).len(), 1);
    }

    #[test]
    fn paths_from_the_ui_are_checked() {
        let dir = tempfile::tempdir().unwrap();
        for bad in [
            "../options.txt",
            "../x.litematic",
            "a/../../x.litematic",
            "/etc/x.litematic",
            "notes.txt",
            ".litematic",
            "",
            "a//b.litematic",
        ] {
            assert!(path(dir.path(), bad).is_err(), "{bad}");
        }
        assert!(path(dir.path(), "houses/castle.litematic").is_ok());
    }

    #[test]
    fn adding_skips_other_files_and_keeps_both_on_a_clash() {
        let dir = tempfile::tempdir().unwrap();
        let src = tempfile::tempdir().unwrap();
        let a = src.path().join("base.litematic");
        let b = src.path().join("mod.jar");
        std::fs::write(&a, b"one").unwrap();
        std::fs::write(&b, b"jar").unwrap();
        assert_eq!(add(dir.path(), &[a.clone(), b]).unwrap(), 1);
        assert_eq!(add(dir.path(), &[a]).unwrap(), 1);
        let mut names: Vec<String> = list(dir.path()).into_iter().map(|s| s.path).collect();
        names.sort();
        assert_eq!(names, ["base (2).litematic", "base.litematic"]);
    }

    #[cfg(unix)]
    #[test]
    fn linked_folders_are_not_followed() {
        let dir = tempfile::tempdir().unwrap();
        let outside = tempfile::tempdir().unwrap();
        std::fs::write(outside.path().join("x.litematic"), b"x").unwrap();
        let s = dir.path().join("schematics");
        std::fs::create_dir_all(&s).unwrap();
        std::os::unix::fs::symlink(outside.path(), s.join("link")).unwrap();
        assert!(list(dir.path()).is_empty());
        assert!(delete(dir.path(), "link/x.litematic").is_err());
        assert!(outside.path().join("x.litematic").exists());
    }
}
