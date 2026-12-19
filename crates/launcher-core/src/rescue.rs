//! Startup rescue: last good copies of the launcher's own data files, and what to do when one
//! is damaged (restore the copy, or start that part over).
//!
//! Covered: `settings.json`, `accounts.json` (no tokens: those live in the keyring) and every
//! instance's `instance.json`. A copy is made only of a file that read fine and has no open
//! problem, so defaults written after damage never replace the good copy.
//!
//! A problem stays open while the file doesn't read, or while its `.broken` copy (made when
//! the damage was found) sits next to it. Solving it renames that copy to `.broken-<time>`.
//!
//! ```text
//! <root>/backups/settings/<unix secs>.json
//! <root>/backups/accounts/<unix secs>.json
//! <root>/backups/instances/<id>/<unix secs>.json
//! ```

use std::path::{Path, PathBuf};

use serde::{Serialize, de::DeserializeOwned};

use crate::accounts::AccountsState;
use crate::error::{IoContext, Result};
use crate::instances::Instance;
use crate::paths::Paths;
use crate::settings::Settings;

/// Copies kept per file.
const KEEP: usize = 3;
/// A new copy at most this often (unless the newest is gone).
const EVERY_SECS: i64 = 12 * 3600;
const INSTANCE_FILE: &str = "instance.json";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum DataFile {
    Settings,
    Accounts,
    Instance,
}

/// A damaged file found at startup.
#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct StartupIssue {
    pub file: DataFile,
    /// The instance's folder name, for [`DataFile::Instance`].
    pub id: Option<String>,
    /// When the newest good copy was made (Unix seconds), if there is one.
    pub backup_at: Option<i64>,
}

fn broken_of(file: &Path) -> PathBuf {
    let mut s = file.as_os_str().to_owned();
    s.push(".broken");
    PathBuf::from(s)
}

fn reads_as<T: DeserializeOwned>(bytes: &[u8]) -> bool {
    serde_json::from_slice::<T>(bytes).is_ok()
}

/// The copies of one file, newest first.
fn copies(dir: &Path) -> Vec<(i64, PathBuf)> {
    let mut out: Vec<(i64, PathBuf)> = std::fs::read_dir(dir)
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| {
            let name = e.file_name().to_string_lossy().into_owned();
            let stamp = name.strip_suffix(".json")?.parse::<i64>().ok()?;
            Some((stamp, e.path()))
        })
        .collect();
    out.sort_by_key(|(s, _)| std::cmp::Reverse(*s));
    out
}

/// Copy `bytes` as the newest good copy, unless a recent or identical one exists.
fn keep_copy(dir: &Path, bytes: &[u8], now: i64) -> Result<()> {
    let list = copies(dir);
    if let Some((stamp, newest)) = list.first()
        && (now - stamp < EVERY_SECS || std::fs::read(newest).is_ok_and(|b| b == bytes))
    {
        return Ok(());
    }
    std::fs::create_dir_all(dir).at(dir)?;
    crate::util::fs::atomic_write_sync(&dir.join(format!("{now}.json")), bytes)?;
    for (_, old) in copies(dir).into_iter().skip(KEEP) {
        let _ = std::fs::remove_file(old);
    }
    Ok(())
}

struct Watched {
    file: DataFile,
    id: Option<String>,
    path: PathBuf,
    copies: PathBuf,
    reads: fn(&[u8]) -> bool,
}

fn watched(root: &Path, instances: &Path) -> Vec<Watched> {
    let backups = root.join("backups");
    let mut out = vec![
        Watched {
            file: DataFile::Settings,
            id: None,
            path: root.join("settings.json"),
            copies: backups.join("settings"),
            reads: reads_as::<Settings>,
        },
        Watched {
            file: DataFile::Accounts,
            id: None,
            path: root.join("accounts.json"),
            copies: backups.join("accounts"),
            reads: reads_as::<AccountsState>,
        },
    ];
    let mut ids: Vec<String> = std::fs::read_dir(instances)
        .into_iter()
        .flatten()
        .flatten()
        .filter(|e| e.file_type().is_ok_and(|t| t.is_dir()))
        .map(|e| e.file_name().to_string_lossy().into_owned())
        .filter(|id| !id.starts_with('.'))
        .collect();
    ids.sort();
    for id in ids {
        out.push(Watched {
            file: DataFile::Instance,
            path: instances.join(&id).join(INSTANCE_FILE),
            copies: backups.join("instances").join(&id),
            id: Some(id),
            reads: reads_as::<Instance>,
        });
    }
    out
}

/// Find damaged files and refresh the good copies of the rest. Call after the settings are
/// loaded (their loader sets a damaged file aside as `.broken` itself) and before anything
/// else reads the others: a damaged one gets its `.broken` copy here.
pub fn scan(root: &Path, instances: &Path) -> Vec<StartupIssue> {
    let now = crate::util::now_secs();
    let mut issues = Vec::new();
    // Copies of deleted instances go with them.
    for e in std::fs::read_dir(root.join("backups").join("instances"))
        .into_iter()
        .flatten()
        .flatten()
    {
        if !instances.join(e.file_name()).is_dir() {
            let _ = std::fs::remove_dir_all(e.path());
        }
    }
    for w in watched(root, instances) {
        let bytes = match std::fs::read(&w.path) {
            Ok(b) => b,
            // Never made yet (fresh install, instance being created).
            Err(_) if !broken_of(&w.path).exists() => continue,
            Err(_) => Vec::new(),
        };
        let broken = broken_of(&w.path);
        let reads = !bytes.is_empty() && (w.reads)(&bytes);
        if reads && !broken.exists() {
            if let Err(e) = keep_copy(&w.copies, &bytes, now) {
                tracing::warn!(file = %w.path.display(), error = %e, "couldn't keep a copy");
            }
            continue;
        }
        if !reads && !broken.exists() && !bytes.is_empty() {
            let _ = std::fs::write(&broken, &bytes);
        }
        tracing::warn!(file = %w.path.display(), "damaged data file");
        issues.push(StartupIssue {
            file: w.file,
            id: w.id,
            backup_at: copies(&w.copies).first().map(|(s, _)| *s),
        });
    }
    issues
}

/// What the player chose for every open problem.
#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum Rescue {
    /// Put the newest good copy back (where there is one; otherwise as `Reset`).
    Restore,
    /// Keep the defaults; a damaged instance is set aside and no longer listed.
    Reset,
}

/// Apply `how` to the issues. Returns whether any copy was restored (the launcher must then
/// restart to read it).
pub fn resolve(
    root: &Path,
    instances: &Path,
    issues: &[StartupIssue],
    how: Rescue,
) -> Result<bool> {
    let stamp = crate::util::now_secs();
    let aside = |p: &Path| {
        let mut s = p.as_os_str().to_owned();
        s.push(format!(".broken-{stamp}"));
        PathBuf::from(s)
    };
    let mut restored = false;
    for w in watched(root, instances) {
        if !issues.iter().any(|i| i.file == w.file && i.id == w.id) {
            continue;
        }
        let copy = copies(&w.copies).into_iter().next();
        let broken = broken_of(&w.path);
        match (how, copy) {
            (Rescue::Restore, Some((_, from))) => {
                let bytes = std::fs::read(&from).at(&from)?;
                crate::util::fs::atomic_write_sync(&w.path, &bytes)?;
                restored = true;
            }
            // No copy or not wanted: a damaged instance leaves the list (its file is kept);
            // settings and accounts keep the defaults their loaders wrote.
            _ if w.file == DataFile::Instance => {
                let bytes = std::fs::read(&w.path).unwrap_or_default();
                if w.path.exists() && !(w.reads)(&bytes) {
                    std::fs::rename(&w.path, aside(&w.path)).at(&w.path)?;
                    let _ = std::fs::remove_file(&broken);
                }
            }
            _ => {}
        }
        if broken.exists() {
            std::fs::rename(&broken, aside(&w.path)).at(&broken)?;
        }
    }
    Ok(restored)
}

/// [`scan`] for the launcher's paths.
pub fn scan_paths(paths: &Paths) -> Vec<StartupIssue> {
    scan(&paths.root, &paths.instances_dir())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn setup() -> (tempfile::TempDir, PathBuf, PathBuf) {
        let d = tempfile::tempdir().unwrap();
        let root = d.path().to_path_buf();
        let inst = root.join("instances");
        std::fs::create_dir_all(inst.join("a")).unwrap();
        (d, root, inst)
    }

    #[test]
    fn good_files_get_a_copy_and_no_issue() {
        let (_d, root, inst) = setup();
        std::fs::write(root.join("settings.json"), b"{}").unwrap();
        std::fs::write(inst.join("a/instance.json"), b"{\"name\":\"A\"}").unwrap();
        assert!(scan(&root, &inst).is_empty());
        assert_eq!(copies(&root.join("backups/settings")).len(), 1);
        assert_eq!(copies(&root.join("backups/instances/a")).len(), 1);
        // A second start soon after adds nothing.
        assert!(scan(&root, &inst).is_empty());
        assert_eq!(copies(&root.join("backups/settings")).len(), 1);
    }

    #[test]
    fn damage_is_reported_and_the_good_copy_survives_defaults() {
        let (_d, root, inst) = setup();
        let s = root.join("settings.json");
        std::fs::write(&s, b"{\"theme\":\"good\"}").unwrap();
        scan(&root, &inst);
        let good = std::fs::read(&copies(&root.join("backups/settings"))[0].1).unwrap();
        std::fs::write(&s, b"{not json").unwrap();
        let issues = scan(&root, &inst);
        assert_eq!(issues.len(), 1);
        assert_eq!(issues[0].file, DataFile::Settings);
        assert!(issues[0].backup_at.is_some());
        // The loader resets it; the next start must still see the problem and keep the copy.
        std::fs::write(&s, b"{}").unwrap();
        assert_eq!(scan(&root, &inst).len(), 1);
        let list = copies(&root.join("backups/settings"));
        assert_eq!(list.len(), 1);
        assert_eq!(std::fs::read(&list[0].1).unwrap(), good);
        // Restore puts it back and closes the problem.
        assert!(resolve(&root, &inst, &issues, Rescue::Restore).unwrap());
        assert_eq!(std::fs::read(&s).unwrap(), good);
        assert!(scan(&root, &inst).is_empty());
    }

    #[test]
    fn reset_sets_a_damaged_instance_aside() {
        let (_d, root, inst) = setup();
        let f = inst.join("a/instance.json");
        std::fs::write(&f, b"garbage").unwrap();
        let issues = scan(&root, &inst);
        assert_eq!(issues.len(), 1);
        assert_eq!(issues[0].id.as_deref(), Some("a"));
        assert_eq!(issues[0].backup_at, None);
        // No copy: restore falls back to setting it aside.
        assert!(!resolve(&root, &inst, &issues, Rescue::Restore).unwrap());
        assert!(!f.exists());
        assert!(scan(&root, &inst).is_empty());
    }
}
