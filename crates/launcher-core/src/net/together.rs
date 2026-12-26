//! Downloads that only make sense together, such as a mod and the libraries it requires.
//!
//! The files wait in a folder of their own until every one of them is there and checked, and only
//! then move into place. A cancelled, failed or killed download therefore changes nothing in the
//! game's folder; the next attempt picks up what has already arrived.

use std::collections::HashSet;
use std::path::Path;

use crate::error::{Error, IoContext, Result};
use crate::net::download::{DownloadItem, Downloader, VerifyMode};
use crate::progress::TaskCtx;

impl Downloader {
    /// Like [`Downloader::run`], but all or nothing. `waiting` is best on the same disk as the
    /// destinations, so that moving the files is instant.
    pub async fn run_together(
        &self,
        items: Vec<DownloadItem>,
        waiting: &Path,
        mode: VerifyMode,
        ctx: &TaskCtx,
    ) -> Result<()> {
        let mut seen = HashSet::new();
        let mut downloads = Vec::new();
        let mut moves = Vec::new();
        for item in items {
            if !seen.insert(item.dest.clone()) || !Self::is_needed(&item, mode).await {
                continue;
            }
            // mods/x.jar waits as <waiting>/mods/x.jar: files of different folders can't clash.
            let (Some(folder), Some(name)) = (
                item.dest.parent().and_then(Path::file_name),
                item.dest.file_name(),
            ) else {
                return Err(Error::Invalid(format!("bad path {}", item.dest.display())));
            };
            let held = waiting.join(folder).join(name);
            moves.push((held.clone(), item.dest.clone()));
            downloads.push(DownloadItem { dest: held, ..item });
        }
        self.run(downloads, VerifyMode::Full, ctx).await?;
        for (held, dest) in &moves {
            move_file(held, dest).await?;
        }
        remove_if_empty(waiting, &moves).await;
        Ok(())
    }
}

/// Move a file into place, also onto another disk (a `mods` folder may be a link to one).
async fn move_file(from: &Path, to: &Path) -> Result<()> {
    if let Some(parent) = to.parent() {
        tokio::fs::create_dir_all(parent).await.at(parent)?;
    }
    if tokio::fs::rename(from, to).await.is_ok() {
        return Ok(());
    }
    tokio::fs::copy(from, to).await.at(to)?;
    let _ = tokio::fs::remove_file(from).await;
    Ok(())
}

/// Tidy up the waiting folder; one that another download still uses isn't empty and stays.
async fn remove_if_empty(waiting: &Path, moves: &[(std::path::PathBuf, std::path::PathBuf)]) {
    let folders: HashSet<_> = moves.iter().filter_map(|(held, _)| held.parent()).collect();
    for folder in folders {
        let _ = tokio::fs::remove_dir(folder).await;
    }
    let _ = tokio::fs::remove_dir(waiting).await;
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::net::client::{Http, NetConfig};
    use crate::util::hash::sha1_hex;
    use wiremock::matchers::path;
    use wiremock::{Mock, MockServer, ResponseTemplate};

    async fn serve(server: &MockServer, name: &str, status: u16) {
        Mock::given(path(format!("/{name}")))
            .respond_with(ResponseTemplate::new(status).set_body_bytes(name.as_bytes().to_vec()))
            .mount(server)
            .await;
    }

    #[tokio::test]
    async fn nothing_moves_in_until_all_of_it_is_there() {
        let server = MockServer::start().await;
        serve(&server, "mod.jar", 200).await;
        let dir = tempfile::tempdir().unwrap();
        let (mods, waiting) = (dir.path().join("mods"), dir.path().join("waiting"));
        let item = |name: &str| {
            DownloadItem::new(format!("{}/{name}", server.uri()), mods.join(name))
                .sha1(Some(&sha1_hex(name.as_bytes())))
        };
        // One at a time, so that the mod has arrived when its library fails (404).
        let d = Downloader::new(Http::new(&NetConfig::default()).unwrap(), 1);
        let both = vec![item("mod.jar"), item("library.jar")];
        let ctx = TaskCtx::new();
        d.run_together(both.clone(), &waiting, VerifyMode::Full, &ctx)
            .await
            .unwrap_err();
        assert!(!mods.join("mod.jar").exists(), "a mod without its library");

        serve(&server, "library.jar", 200).await;
        d.run_together(both, &waiting, VerifyMode::Full, &TaskCtx::new())
            .await
            .unwrap();
        assert!(mods.join("mod.jar").is_file() && mods.join("library.jar").is_file());
        assert!(!waiting.exists(), "the waiting folder is tidied up");
        let fetched = server.received_requests().await.unwrap();
        let mod_requests = fetched.iter().filter(|r| r.url.path() == "/mod.jar");
        assert_eq!(mod_requests.count(), 1, "what had arrived is used again");
    }
}
