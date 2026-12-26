//! Downloads that only make sense together, such as a mod and the libraries it requires.
//!
//! The files wait in a folder of their own until every one of them is there and checked, and only
//! then move into place. A cancelled, failed or killed download therefore changes nothing in the
//! game's folder; the next attempt picks up what has already arrived.

use std::collections::HashSet;
use std::path::Path;

use crate::error::{Error, IoContext, Result};
use crate::net::download::{DownloadItem, Downloader, VerifyMode};
use crate::net::file_locks;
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
        let mut wanted = Vec::new();
        for item in items {
            // mods/x.jar waits as <waiting>/mods/x.jar: files of different folders can't clash.
            let (Some(folder), Some(name)) = (
                item.dest.parent().and_then(Path::file_name),
                item.dest.file_name(),
            ) else {
                return Err(Error::Invalid(format!("bad path {}", item.dest.display())));
            };
            wanted.push((waiting.join(folder).join(name), item));
        }
        let files = wanted.iter().map(|(held, _)| held.clone());
        let locks = tokio::select! {
            l = file_locks::lock(files) => l,
            _ = ctx.cancel.cancelled() => return Err(Error::Cancelled),
        };

        let mut seen = HashSet::new();
        let mut downloads = Vec::new();
        let mut moves = Vec::new();
        for (held, item) in wanted {
            // Checked with the lock held: a library both need may have just arrived.
            if !seen.insert(item.dest.clone()) || !Self::is_needed(&item, mode).await {
                continue;
            }
            moves.push((held.clone(), item.dest.clone()));
            downloads.push(DownloadItem { dest: held, ..item });
        }
        self.run(downloads, VerifyMode::Full, ctx).await?;
        for (held, dest) in &moves {
            move_file(held, dest).await?;
        }
        drop(locks);
        let folders: HashSet<_> = moves
            .iter()
            .filter_map(|(held, _)| held.parent().map(Path::to_path_buf))
            .collect();
        file_locks::remove_unused(waiting, folders);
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

    /// Two mods installed at the same moment, both with the same library.
    #[tokio::test]
    async fn installs_at_once_share_a_library() {
        let server = MockServer::start().await;
        for name in ["one.jar", "two.jar", "library.jar"] {
            Mock::given(path(format!("/{name}")))
                .respond_with(
                    ResponseTemplate::new(200)
                        .set_body_bytes(name.as_bytes().to_vec())
                        .set_delay(std::time::Duration::from_millis(60)),
                )
                .mount(&server)
                .await;
        }
        let dir = tempfile::tempdir().unwrap();
        let (mods, waiting) = (dir.path().join("mods"), dir.path().join("waiting"));
        let install = |name: &str| {
            let items: Vec<_> = [name, "library.jar"]
                .map(|n| {
                    DownloadItem::new(format!("{}/{n}", server.uri()), mods.join(n))
                        .sha1(Some(&sha1_hex(n.as_bytes())))
                })
                .into();
            let waiting = waiting.clone();
            async move {
                let d = Downloader::new(Http::new(&NetConfig::default()).unwrap(), 4);
                d.run_together(items, &waiting, VerifyMode::Full, &TaskCtx::new())
                    .await
            }
        };
        let (one, two) = tokio::join!(install("one.jar"), install("two.jar"));
        one.unwrap();
        two.unwrap();
        for name in ["one.jar", "two.jar", "library.jar"] {
            assert_eq!(std::fs::read(mods.join(name)).unwrap(), name.as_bytes());
        }
        assert!(!waiting.exists());
        let fetched = server.received_requests().await.unwrap();
        let library = fetched.iter().filter(|r| r.url.path() == "/library.jar");
        assert_eq!(library.count(), 1, "fetched once for both");
    }
}
