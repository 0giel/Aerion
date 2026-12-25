//! The picture behind an instance's preview: its island (nothing set), one of its screenshots or
//! the player's own image, copied into the instance folder.

use std::path::{Path, PathBuf};

use super::{Instance, InstanceManager};
use crate::error::{Error, IoContext, Result};
use crate::util::image::ImageKind;

/// `shot:<screenshot file name>`.
const SHOT: &str = "shot:";
/// `file:banner-<millis>.<ext>`; a new name per change keeps cached images from going stale.
const FILE: &str = "file:";
const PREFIX: &str = "banner-";
const MAX_BYTES: u64 = 8 * 1024 * 1024;

/// `banner-<digits>.<png|jpg|webp|gif>`.
pub fn is_banner_file(name: &str) -> bool {
    name.strip_prefix(PREFIX)
        .and_then(|rest| rest.split_once('.'))
        .is_some_and(|(stamp, ext)| {
            !stamp.is_empty()
                && stamp.bytes().all(|b| b.is_ascii_digit())
                && ImageKind::from_ext(ext).is_some_and(|k| k.ext() == ext)
        })
}

/// A screenshot is only ever a plain file name inside the screenshots folder.
fn is_shot(name: &str) -> bool {
    !name.is_empty() && name != "." && name != ".." && !name.contains(['/', '\\', '\0'])
}

impl InstanceManager {
    /// Show a screenshot of the instance (`shot:<name>`) or, with `None`, its island again.
    pub async fn set_banner(&self, id: &str, banner: Option<String>) -> Result<Instance> {
        if let Some(b) = &banner
            && !b.strip_prefix(SHOT).is_some_and(is_shot)
        {
            return Err(Error::Invalid(format!("invalid banner {b:?}")));
        }
        let inst = self.modify(id, |i| i.banner = banner).await?;
        self.remove_banner_files(id, None).await;
        Ok(inst)
    }

    /// Copy a player-picked image (at most 8 MB) into the instance folder and show it.
    pub async fn import_banner(&self, id: &str, source: &Path) -> Result<Instance> {
        let dir = self.dir(id)?;
        self.get(id).await?;
        let meta = tokio::fs::metadata(source).await.at(source)?;
        if meta.len() > MAX_BYTES {
            return Err(Error::FileTooLarge {
                max_kb: MAX_BYTES / 1024,
            });
        }
        let bytes = tokio::fs::read(source).await.at(source)?;
        let kind = ImageKind::sniff(&bytes).ok_or(Error::UnsupportedImage)?;
        let name = format!("{PREFIX}{}.{}", crate::util::now_millis(), kind.ext());
        let path = dir.join(&name);
        tokio::fs::write(&path, &bytes).await.at(&path)?;
        let inst = self
            .modify(id, |i| i.banner = Some(format!("{FILE}{name}")))
            .await?;
        self.remove_banner_files(id, Some(&name)).await;
        Ok(inst)
    }

    /// Path of a banner file (validated name) for serving it to the UI.
    pub fn banner_file(&self, id: &str, name: &str) -> Result<PathBuf> {
        if !is_banner_file(name) {
            return Err(Error::Invalid(format!("invalid banner file {name:?}")));
        }
        Ok(self.dir(id)?.join(name))
    }

    async fn remove_banner_files(&self, id: &str, keep: Option<&str>) {
        let Ok(dir) = self.dir(id) else { return };
        let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
            return;
        };
        while let Ok(Some(e)) = rd.next_entry().await {
            let name = e.file_name().to_string_lossy().into_owned();
            if is_banner_file(&name) && Some(name.as_str()) != keep {
                let _ = tokio::fs::remove_file(e.path()).await;
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::instances::NewInstance;
    use crate::loaders::LoaderKind;

    #[tokio::test]
    async fn banner_is_a_screenshot_an_own_image_or_nothing() {
        let tmp = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(tmp.path().join("instances"));
        let spec: NewInstance = serde_json::from_value(serde_json::json!({
            "name": "A", "gameVersion": "1.21.11", "loader": LoaderKind::Vanilla,
            "loaderVersion": null, "icon": null, "group": null
        }))
        .unwrap();
        let id = m.create(spec).await.unwrap().id;

        let shot = m
            .set_banner(&id, Some("shot:a b.png".into()))
            .await
            .unwrap();
        assert_eq!(shot.banner.as_deref(), Some("shot:a b.png"));
        for bad in ["shot:../x.png", "shot:", "file:banner-1.png", "x"] {
            assert!(m.set_banner(&id, Some(bad.into())).await.is_err(), "{bad}");
        }

        let source = tmp.path().join("mine.png");
        std::fs::write(&source, b"\x89PNG\r\n\x1a\n0000").unwrap();
        let own = m.import_banner(&id, &source).await.unwrap();
        let file = own
            .banner
            .unwrap()
            .strip_prefix("file:")
            .unwrap()
            .to_owned();
        assert!(m.banner_file(&id, &file).unwrap().is_file());
        assert!(m.banner_file(&id, "../instance.json").is_err());

        // Saving other edits keeps it; going back to the island removes the copy.
        let mut edited = m.get(&id).await.unwrap();
        edited.banner = None;
        assert!(m.update(edited).await.unwrap().banner.is_some());
        assert_eq!(m.set_banner(&id, None).await.unwrap().banner, None);
        assert!(!m.banner_file(&id, &file).unwrap().exists());
    }
}
