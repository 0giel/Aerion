//! `cloud.json`: which worlds go up, how many copies stay, and the per-instance "every world"
//! choice.

use std::collections::{BTreeMap, BTreeSet};
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::error::Result;

/// Settings of the cloud backups (`cloud.json`); nothing secret.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct CloudConfig {
    /// Set while a refresh token is stored.
    pub connected: bool,
    pub email: Option<String>,
    pub folder_id: Option<String>,
    /// Copies kept per world.
    pub keep: u32,
    /// Upload the chosen worlds when a game closes.
    pub auto_upload: bool,
    /// `<instance id>/<world folder>` of the worlds that go up.
    pub worlds: BTreeSet<String>,
    /// Same keys: the world's `level.dat` time (unix ms) when it was last uploaded.
    pub uploaded: BTreeMap<String, i64>,
    /// The sign-in ended and the player has to connect again.
    pub needs_reconnect: bool,
    /// Instances whose every world goes up, new ones included.
    pub every: BTreeSet<String>,
    /// World keys of those instances already seen, so a world turned off by hand stays off.
    pub known: BTreeSet<String>,
}

impl Default for CloudConfig {
    fn default() -> Self {
        Self {
            connected: false,
            email: None,
            folder_id: None,
            keep: 5,
            auto_upload: true,
            worlds: BTreeSet::new(),
            uploaded: BTreeMap::new(),
            needs_reconnect: false,
            every: BTreeSet::new(),
            known: BTreeSet::new(),
        }
    }
}

/// Where a world's cloud copy stands, as far as this computer knows.
#[derive(Debug, Clone, Copy, Serialize, PartialEq, Eq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum WorldSync {
    /// The last upload has the world as it is now.
    Synced,
    /// Played since the last upload.
    Pending,
    /// Never uploaded from this computer.
    Never,
    /// Being uploaded right now.
    Uploading,
    /// The world (or its instance) isn't on this computer.
    Missing,
}

/// The local date and time of a copy, for the name of a world restored beside the current one.
pub fn copy_label(created_millis: i64) -> String {
    chrono::DateTime::from_timestamp_millis(created_millis)
        .map(|t| {
            t.with_timezone(&chrono::Local)
                .format("%d.%m.%Y %H.%M")
                .to_string()
        })
        .unwrap_or_else(|| created_millis.to_string())
}

/// The packed world while it is on its way to the Drive, in the instance's folder. The name says
/// when it was made: one left by a launcher that was closed meanwhile is of no use.
pub fn upload_zip(instance_dir: &Path, created_millis: i64) -> PathBuf {
    instance_dir.join(format!("{UPLOAD_ZIP}{created_millis}.zip"))
}

/// When this file was packed for an upload; `None` for any other file.
pub fn upload_zip_time(name: &str) -> Option<i64> {
    let made = name.strip_prefix(UPLOAD_ZIP)?.strip_suffix(".zip")?;
    made.parse().ok()
}

const UPLOAD_ZIP: &str = ".cloud-";

pub fn world_key(instance_id: &str, folder: &str) -> String {
    format!("{instance_id}/{folder}")
}

impl CloudConfig {
    pub fn file(root: &Path) -> PathBuf {
        root.join("cloud.json")
    }

    pub async fn load(root: &Path) -> Self {
        crate::util::fs::read_json_or_keep(Self::file(root)).await
    }

    pub async fn save(&self, root: &Path) -> Result<()> {
        crate::util::fs::write_json(Self::file(root), self).await
    }

    /// `changed` is the world's [`crate::instances::worlds::last_change`] (`None`: no such world).
    pub fn sync_state(&self, instance_id: &str, folder: &str, changed: Option<i64>) -> WorldSync {
        let Some(changed) = changed else {
            return WorldSync::Missing;
        };
        match self.uploaded.get(&world_key(instance_id, folder)) {
            None => WorldSync::Never,
            Some(&at) if at == changed => WorldSync::Synced,
            Some(_) => WorldSync::Pending,
        }
    }

    /// With every world of the instance going up: chooses the worlds not seen before. Returns
    /// whether anything changed.
    pub fn add_new(&mut self, instance_id: &str, folders: &[String]) -> bool {
        if !self.every.contains(instance_id) {
            return false;
        }
        let mut changed = false;
        for f in folders {
            let key = world_key(instance_id, f);
            if self.known.insert(key.clone()) {
                self.worlds.insert(key);
                changed = true;
            }
        }
        changed
    }

    /// Every world of the instance up (now and new ones), or none of them.
    pub fn set_every(&mut self, instance_id: &str, on: bool, folders: &[String]) {
        let prefix = format!("{instance_id}/");
        if on {
            self.every.insert(instance_id.to_owned());
            for f in folders {
                let key = world_key(instance_id, f);
                self.known.insert(key.clone());
                self.worlds.insert(key);
            }
        } else {
            self.every.remove(instance_id);
            self.known.retain(|k| !k.starts_with(&prefix));
            self.worlds.retain(|k| !k.starts_with(&prefix));
        }
    }

    /// Chosen worlds of one instance.
    pub fn worlds_of(&self, instance_id: &str) -> Vec<String> {
        let prefix = format!("{instance_id}/");
        self.worlds
            .iter()
            .filter_map(|k| k.strip_prefix(&prefix).map(str::to_owned))
            .collect()
    }
}
