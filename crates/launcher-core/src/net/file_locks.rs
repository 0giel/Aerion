//! Locks on files that downloads share. Two mods installed at the same moment often need the
//! same library: the second waits for the first instead of writing into the same file.

use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::{Arc, LazyLock, Mutex, MutexGuard, Weak};

use tokio::sync::OwnedMutexGuard;

type Locks = HashMap<PathBuf, Weak<tokio::sync::Mutex<()>>>;

/// Every file locked now, in the whole launcher.
static LOCKS: LazyLock<Mutex<Locks>> = LazyLock::new(Mutex::default);

fn locks() -> MutexGuard<'static, Locks> {
    LOCKS.lock().unwrap_or_else(|e| e.into_inner())
}

/// Holds its files until dropped.
pub struct FileLocks(#[allow(dead_code)] Vec<OwnedMutexGuard<()>>);

/// Waits until nobody else holds any of `files`, then holds them all.
pub async fn lock(files: impl IntoIterator<Item = PathBuf>) -> FileLocks {
    let mut files: Vec<PathBuf> = files.into_iter().collect();
    // Always in the same order, so two downloads can't wait for each other.
    files.sort();
    files.dedup();
    let wanted: Vec<Arc<tokio::sync::Mutex<()>>> = {
        let mut all = locks();
        all.retain(|_, l| l.strong_count() > 0);
        let mut one = |f: PathBuf| {
            let known = all.get(&f).and_then(Weak::upgrade);
            known.unwrap_or_else(|| {
                let new = Arc::default();
                all.insert(f, Arc::downgrade(&new));
                new
            })
        };
        files.into_iter().map(&mut one).collect()
    };
    let mut held = Vec::with_capacity(wanted.len());
    for l in wanted {
        held.push(l.lock_owned().await);
    }
    FileLocks(held)
}

/// Removes `folder` and its subfolders `inside` if they are empty and no download uses them
/// (one may be about to put its first file there).
pub fn remove_unused(folder: &Path, inside: impl IntoIterator<Item = PathBuf>) {
    let all = locks();
    let in_use = |dir: &Path| {
        all.iter()
            .any(|(f, l)| l.strong_count() > 0 && f.starts_with(dir))
    };
    for dir in inside.into_iter().chain([folder.to_path_buf()]) {
        if !in_use(&dir) {
            let _ = std::fs::remove_dir(dir);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Duration;

    #[tokio::test]
    async fn only_shared_files_wait() {
        let file = |n: &str| PathBuf::from(format!("/file-locks-test/{n}"));
        let first = lock([file("a"), file("library")]).await;
        // Nothing in common: at once.
        drop(lock([file("b")]).await);
        let waiting = tokio::spawn(lock([file("library"), file("c")]));
        tokio::time::sleep(Duration::from_millis(30)).await;
        assert!(!waiting.is_finished());
        drop(first);
        waiting.await.unwrap();
    }
}
