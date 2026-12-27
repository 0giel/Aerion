//! Instances: isolated game directories with a human-editable `instance.json`.
//!
//! ```text
//! instances/<id>/instance.json   settings (this module)
//! instances/<id>/content.json    installed mods/packs with their origin (mods module)
//! instances/<id>/.backups/       snapshots made before "update all"
//! instances/<id>/minecraft/      the game directory (mods, config, saves, ...)
//! ```

pub mod banner;
mod duplicate;
pub mod launch;
pub mod options;
pub mod schematics;
pub mod screenshots;
pub mod servers;
pub mod settings_copy;
pub mod shortcut;
pub mod worlds;

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};
use tokio::sync::Mutex;

use crate::error::{Error, IoContext, Result};
use crate::java::flags::JvmPreset;
use crate::loaders::LoaderKind;
use crate::settings::{Resolution, validate_launch_overrides};
use crate::util::fs::{copy_dir_sync, read_json, write_json};
use crate::util::image::ImageKind;
use crate::util::names::{folder_name, validate_display_name};
use crate::util::now_secs;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ModpackInfo {
    /// `modrinth`, `curseforge` or `local`.
    pub provider: String,
    pub project_id: Option<String>,
    pub version_id: Option<String>,
    pub name: String,
    pub version_name: Option<String>,
}

/// Islands the home screen can show for an instance.
pub const ISLANDS: [&str; 4] = ["meadow", "snow", "desert", "nether"];

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct Instance {
    /// Folder name; always taken from the directory, never trusted from the file.
    pub id: String,
    pub name: String,
    pub game_version: String,
    pub loader: LoaderKind,
    pub loader_version: Option<String>,
    /// Launchable version id once the loader is installed (e.g. `fabric-loader-0.20.1-26.3`).
    pub version_id: Option<String>,
    pub java_path: Option<PathBuf>,
    pub max_memory_mb: Option<u32>,
    pub min_memory_mb: Option<u32>,
    pub jvm_preset: Option<JvmPreset>,
    pub jvm_args: Vec<String>,
    pub game_args: Vec<String>,
    pub env_vars: BTreeMap<String, String>,
    pub wrapper: Option<String>,
    pub resolution: Option<Resolution>,
    /// `None` = the launcher-wide setting.
    pub fullscreen: Option<bool>,
    /// `None` = the launcher-wide setting.
    pub after_launch: Option<crate::settings::AfterLaunch>,
    pub join_server: Option<String>,
    /// World to enter right after start: a folder in `saves/`, or `@last` for the last played one.
    /// `None` = stay in the main menu.
    pub join_world: Option<String>,
    /// Game folder (worlds, mods, screenshots) outside the launcher's data, e.g. on another drive.
    /// `None` = `instances/<id>/minecraft`.
    pub game_dir: Option<PathBuf>,
    /// Built-in icon key (`grass`, `diamond`, …) or `file:<name>` inside the instance folder.
    pub icon: Option<String>,
    /// The island the player stands on in the launcher's home screen while this instance is
    /// chosen: one of [`ISLANDS`]; `None` = picked from the instance's name.
    pub island: Option<String>,
    /// What the instance's preview shows behind its name instead of the island: see [`banner`].
    #[serde(default)]
    pub banner: Option<String>,
    /// Pinned by the user: listed first and shown under "Favourites".
    pub favorite: bool,
    pub group: Option<String>,
    pub tags: Vec<String>,
    pub notes: Option<String>,
    pub created_at: i64,
    pub last_played: Option<i64>,
    pub play_time_secs: u64,
    /// Number of game sessions (for statistics).
    pub launches: u32,
    pub modpack: Option<ModpackInfo>,
    /// Load the Aerion mod (launcher theme in the game's menus) where it supports the version.
    pub aerion_mod: bool,
    /// Take the shared game settings before starting and give changes back after (controls,
    /// video, sound…); see [`options::pull_shared`].
    pub shared_options: bool,
}

impl Default for Instance {
    fn default() -> Self {
        Self {
            id: String::new(),
            name: String::new(),
            game_version: String::new(),
            loader: LoaderKind::Vanilla,
            loader_version: None,
            version_id: None,
            java_path: None,
            max_memory_mb: None,
            min_memory_mb: None,
            jvm_preset: None,
            jvm_args: vec![],
            game_args: vec![],
            env_vars: BTreeMap::new(),
            wrapper: None,
            resolution: None,
            fullscreen: None,
            after_launch: None,
            join_server: None,
            join_world: None,
            game_dir: None,
            icon: None,
            island: None,
            banner: None,
            favorite: false,
            group: None,
            tags: vec![],
            notes: None,
            created_at: 0,
            last_played: None,
            play_time_secs: 0,
            launches: 0,
            modpack: None,
            aerion_mod: false,
            shared_options: false,
        }
    }
}

#[derive(Debug, Clone, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct NewInstance {
    pub name: String,
    pub game_version: String,
    pub loader: LoaderKind,
    pub loader_version: Option<String>,
    pub icon: Option<String>,
    pub group: Option<String>,
    /// Put the game folder here instead of the launcher's data folder (must be empty or new).
    #[serde(default)]
    pub game_dir: Option<PathBuf>,
    /// Use `game_dir` as it is (another launcher's folder): it may hold files, gets no marker
    /// and is therefore never deleted with the instance.
    #[serde(default)]
    pub link_existing: bool,
    /// "Fabric + Aerion": start with the Aerion mod switched on (Fabric only).
    #[serde(default)]
    pub aerion_mod: bool,
    #[serde(default)]
    pub shared_options: bool,
}

pub struct InstanceManager {
    root: PathBuf,
    lock: Mutex<()>,
}

const FILE: &str = "instance.json";
/// Custom icons are files named `icon-<millis>.<ext>` in the instance folder; a new name per
/// change keeps cached images from going stale.
const ICON_PREFIX: &str = "icon-";
const MAX_ICON_BYTES: u64 = 2 * 1024 * 1024;
/// Written into game folders the launcher created outside its data folder. Only folders that
/// carry it are ever deleted with their instance.
const GAME_DIR_MARKER: &str = ".aerion-instance";

/// Entries of a game folder the game or its loader writes for this machine and recreates when
/// missing (logs, crash dumps, extracted natives, loader caches); never worth copying or sharing.
pub fn regenerated_by_game(name: &str) -> bool {
    matches!(
        name,
        "logs" | "crash-reports" | "natives" | ".cache" | ".fabric" | ".quilt"
    ) || name.starts_with("hs_err_pid")
}

/// A user-chosen game folder must be absolute and empty (or not exist yet), so the launcher never
/// mixes an instance into, or later deletes, a folder holding other files.
fn prepare_external_game_dir(dir: &Path, id: &str) -> Result<()> {
    if !dir.is_absolute() {
        return Err(Error::Invalid(
            "the game folder must be an absolute path".into(),
        ));
    }
    if dir.exists() {
        let mut entries = std::fs::read_dir(dir).at(dir)?;
        if entries.next().is_some() {
            return Err(Error::FolderNotEmpty(dir.to_path_buf()));
        }
    }
    std::fs::create_dir_all(dir).at(dir)?;
    let marker = dir.join(GAME_DIR_MARKER);
    std::fs::write(&marker, id).at(&marker)
}

/// Whether the launcher created this game folder for the instance `id` (its marker names it).
fn belongs_to(game_dir: &Path, id: &str) -> bool {
    std::fs::read_to_string(game_dir.join(GAME_DIR_MARKER)).is_ok_and(|owner| owner.trim() == id)
}

/// A game or loader version as it may appear in a folder or file name (`versions/<id>/<id>.jar`).
/// Versions come from instance codes and modpacks too, so nothing that leaves a folder: letters,
/// digits, spaces (old ids like "1.14 Pre-Release 1") and `._+-_`, never `..`.
fn validate_version(v: &str) -> Result<()> {
    let ok = !v.trim().is_empty()
        && v.len() <= 64
        && !v.contains("..")
        && v.chars()
            .all(|c| c.is_ascii_alphanumeric() || " ._+-_".contains(c));
    if ok {
        Ok(())
    } else {
        Err(Error::Invalid(format!("invalid version {v:?}")))
    }
}

/// `mc:<texture>` (a Minecraft item/block texture, e.g. `mc:item/diamond`),
/// `file:icon-<millis>.<ext>`, or an older built-in key (`grass`, `diamond`, …).
fn validate_icon(icon: &str) -> Result<()> {
    let ok = match icon.strip_prefix("file:") {
        Some(file) => is_icon_file(file),
        None if icon.starts_with("mc:") => crate::game::textures::valid_texture(&icon[3..]),
        None => {
            !icon.is_empty()
                && icon.len() <= 32
                && icon
                    .bytes()
                    .all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-')
        }
    };
    if ok {
        Ok(())
    } else {
        Err(Error::Invalid(format!("invalid icon {icon:?}")))
    }
}

/// `icon-<digits>.<png|jpg|webp|gif>`.
fn is_icon_file(name: &str) -> bool {
    name.strip_prefix(ICON_PREFIX)
        .and_then(|rest| rest.split_once('.'))
        .is_some_and(|(stamp, ext)| {
            !stamp.is_empty()
                && stamp.bytes().all(|b| b.is_ascii_digit())
                && ImageKind::from_ext(ext).is_some_and(|k| k.ext() == ext)
        })
}

impl InstanceManager {
    pub fn new(root: PathBuf) -> Self {
        Self {
            root,
            lock: Mutex::new(()),
        }
    }

    pub fn dir(&self, id: &str) -> Result<PathBuf> {
        // On Windows also ':': "C:" would replace the base folder instead of joining it (made ids
        // never have one; on Linux a folder made by hand may, and stays reachable).
        if id.is_empty()
            || id.contains(['/', '\\', '\0'])
            || (cfg!(windows) && id.contains(':'))
            || id == "."
            || id == ".."
        {
            return Err(Error::InstanceNotFound(id.to_owned()));
        }
        Ok(self.root.join(id))
    }

    /// The game folder: the instance's own location if set, otherwise `<id>/minecraft`.
    /// Reads `instance.json` (small) so every caller sees a relocated folder.
    pub fn game_dir(&self, id: &str) -> Result<PathBuf> {
        let dir = self.dir(id)?;
        let custom = std::fs::read(dir.join(FILE))
            .ok()
            .and_then(|b| serde_json::from_slice::<Instance>(&b).ok())
            .and_then(|i| i.game_dir);
        Self::game_dir_in(dir, custom)
    }

    /// [`Self::game_dir`] of an instance just read.
    pub fn game_dir_of(&self, inst: &Instance) -> Result<PathBuf> {
        Self::game_dir_in(self.dir(&inst.id)?, inst.game_dir.clone())
    }

    fn game_dir_in(dir: PathBuf, custom: Option<PathBuf>) -> Result<PathBuf> {
        Ok(custom
            .filter(|p| p.is_absolute())
            .unwrap_or_else(|| dir.join("minecraft")))
    }

    /// Mods, packs and their manifest for an instance.
    pub fn content(&self, id: &str) -> Result<crate::mods::content::ContentManager> {
        Ok(crate::mods::content::ContentManager::new(
            self.dir(id)?,
            self.game_dir(id)?,
        ))
    }

    /// Back up every world (before a change that could break them, like mod updates).
    pub async fn backup_worlds(&self, id: &str) -> Result<Vec<worlds::WorldBackup>> {
        let (dir, game) = (self.dir(id)?, self.game_dir(id)?);
        crate::util::blocking(move || worlds::backup_all(&dir, &game)).await
    }

    pub async fn list(&self) -> Vec<Instance> {
        let mut out = Vec::new();
        let Ok(mut rd) = tokio::fs::read_dir(&self.root).await else {
            return out;
        };
        while let Ok(Some(e)) = rd.next_entry().await {
            let id = e.file_name().to_string_lossy().into_owned();
            match self.get(&id).await {
                Ok(i) => out.push(i),
                Err(Error::InstanceNotFound(_)) => {}
                Err(err) => tracing::warn!(%id, error = %err, "skipping unreadable instance"),
            }
        }
        out.sort_by(|a, b| {
            b.last_played
                .cmp(&a.last_played)
                .then_with(|| a.name.to_lowercase().cmp(&b.name.to_lowercase()))
        });
        out
    }

    /// Every instance's id and game folder.
    pub async fn game_dirs(&self) -> Vec<(String, PathBuf)> {
        let list = self.list().await;
        list.into_iter()
            .filter_map(|i| Some((i.id.clone(), self.game_dir_of(&i).ok()?)))
            .collect()
    }

    pub async fn get(&self, id: &str) -> Result<Instance> {
        let dir = self.dir(id)?;
        let mut inst: Instance = read_json(dir.join(FILE))
            .await?
            .ok_or_else(|| Error::InstanceNotFound(id.to_owned()))?;
        inst.id = id.to_owned();
        Ok(inst)
    }

    async fn write(&self, inst: &Instance) -> Result<()> {
        write_json(self.dir(&inst.id)?.join(FILE), inst).await
    }

    fn unique_id(&self, name: &str) -> String {
        let base = folder_name(name);
        let mut id = base.clone();
        let mut n = 2;
        while self.root.join(&id).exists() {
            id = format!("{base} ({n})");
            n += 1;
        }
        id
    }

    /// Two instances of one name can't be told apart: the later one gets a number.
    async fn free_name(&self, name: &str) -> String {
        let names: std::collections::HashSet<String> = self
            .list()
            .await
            .into_iter()
            .map(|i| i.name.to_lowercase())
            .collect();
        crate::util::names::free_name(name, |n| names.contains(&n.to_lowercase()))
    }

    pub async fn create(&self, spec: NewInstance) -> Result<Instance> {
        let name = validate_display_name(&spec.name)?;
        if let Some(icon) = &spec.icon {
            validate_icon(icon)?;
        }
        if spec.game_version.trim().is_empty() {
            return Err(Error::Invalid("missing game version".into()));
        }
        validate_version(&spec.game_version)?;
        if let Some(lv) = &spec.loader_version {
            validate_version(lv)?;
        }
        // Horizon reimplements exactly one version.
        if spec.loader == LoaderKind::Horizon
            && spec.game_version.trim() != crate::horizon::MINECRAFT
        {
            return Err(Error::Invalid(format!(
                "Horizon plays Minecraft {} only",
                crate::horizon::MINECRAFT
            )));
        }
        let _g = self.lock.lock().await;
        let name = self.free_name(&name).await;
        let id = self.unique_id(&name);
        let dir = self.root.join(&id);
        let game_dir = spec.game_dir.clone().filter(|p| !p.as_os_str().is_empty());
        match &game_dir {
            Some(g) if spec.link_existing => {
                if !g.is_absolute() || !g.is_dir() {
                    return Err(Error::Invalid(format!("{} is not a folder", g.display())));
                }
                tokio::fs::create_dir_all(&dir).await.at(&dir)?;
            }
            Some(g) => {
                let (g, i) = (g.clone(), id.clone());
                crate::util::blocking(move || prepare_external_game_dir(&g, &i)).await?;
                tokio::fs::create_dir_all(&dir).await.at(&dir)?;
            }
            None => tokio::fs::create_dir_all(dir.join("minecraft"))
                .await
                .at(&dir)?,
        }
        let inst = Instance {
            id,
            name,
            game_version: spec.game_version.trim().to_owned(),
            loader: spec.loader,
            loader_version: spec.loader_version.filter(|v| !v.is_empty()),
            icon: spec.icon.filter(|i| !i.starts_with("file:")),
            game_dir,
            group: spec.group.filter(|g| !g.trim().is_empty()),
            aerion_mod: spec.aerion_mod && spec.loader == LoaderKind::Fabric,
            shared_options: spec.shared_options,
            created_at: now_secs(),
            ..Instance::default()
        };
        self.write(&inst).await?;
        Ok(inst)
    }

    /// Save user edits. Identity and statistics are kept from disk.
    pub async fn update(&self, mut edited: Instance) -> Result<Instance> {
        let _g = self.lock.lock().await;
        let current = self.get(&edited.id).await?;
        edited.name = validate_display_name(&edited.name)?;
        validate_version(&edited.game_version)?;
        if let Some(lv) = &edited.loader_version {
            validate_version(lv)?;
        }
        validate_launch_overrides(
            &edited.jvm_args,
            &edited.game_args,
            [edited.max_memory_mb, edited.min_memory_mb],
            &edited.env_vars,
        )?;
        if let Some(icon) = &edited.icon {
            validate_icon(icon)?;
        }
        if let Some(island) = &edited.island
            && !ISLANDS.contains(&island.as_str())
        {
            return Err(Error::Invalid(format!("unknown island {island}")));
        }
        // Changing version or loader invalidates the installed profile.
        if edited.game_version != current.game_version
            || edited.loader != current.loader
            || edited.loader_version != current.loader_version
        {
            edited.version_id = None;
        }
        // The game folder only moves through `move_game_dir`.
        edited.game_dir = current.game_dir;
        // The banner only changes through `set_banner` and `import_banner`.
        edited.banner = current.banner;
        edited.created_at = current.created_at;
        edited.play_time_secs = current.play_time_secs;
        edited.launches = current.launches;
        edited.last_played = current.last_played;
        self.write(&edited).await?;
        Ok(edited)
    }

    /// Internal updates (installed version id, statistics) without validation.
    pub async fn modify(&self, id: &str, f: impl FnOnce(&mut Instance)) -> Result<Instance> {
        let _g = self.lock.lock().await;
        let mut inst = self.get(id).await?;
        f(&mut inst);
        self.write(&inst).await?;
        Ok(inst)
    }

    pub async fn set_favorite(&self, id: &str, favorite: bool) -> Result<Instance> {
        self.modify(id, |i| i.favorite = favorite).await
    }

    /// Whether the instance uses the shared game settings (see [`options::pull_shared`]).
    pub async fn set_shared_options(&self, id: &str, on: bool) -> Result<Instance> {
        self.modify(id, |i| i.shared_options = on).await
    }

    /// Built-in icon key, or `None` for the default icon. Custom image files are removed.
    pub async fn set_icon(&self, id: &str, icon: Option<String>) -> Result<Instance> {
        if let Some(i) = &icon {
            if i.starts_with("file:") {
                return Err(Error::Invalid("use import_icon for image files".into()));
            }
            validate_icon(i)?;
        }
        let inst = self.modify(id, |i| i.icon = icon).await?;
        self.remove_icon_files(id, None).await;
        Ok(inst)
    }

    /// Copy a user-picked image (PNG, JPEG, WebP or GIF, at most 2 MB) into the instance
    /// folder and use it as the icon.
    pub async fn import_icon(&self, id: &str, source: &Path) -> Result<Instance> {
        let dir = self.dir(id)?;
        self.get(id).await?;
        let meta = tokio::fs::metadata(source).await.at(source)?;
        if meta.len() > MAX_ICON_BYTES {
            return Err(Error::FileTooLarge {
                max_kb: MAX_ICON_BYTES / 1024,
            });
        }
        let bytes = tokio::fs::read(source).await.at(source)?;
        let kind = ImageKind::sniff(&bytes).ok_or(Error::UnsupportedImage)?;
        let millis = crate::util::now_millis();
        let name = format!("{ICON_PREFIX}{millis}.{}", kind.ext());
        let path = dir.join(&name);
        tokio::fs::write(&path, &bytes).await.at(&path)?;
        let inst = self
            .modify(id, |i| i.icon = Some(format!("file:{name}")))
            .await?;
        self.remove_icon_files(id, Some(&name)).await;
        Ok(inst)
    }

    /// Path of a custom icon file (validated name) for serving it to the UI.
    pub fn icon_file(&self, id: &str, name: &str) -> Result<PathBuf> {
        if !is_icon_file(name) {
            return Err(Error::Invalid(format!("invalid icon file {name:?}")));
        }
        Ok(self.dir(id)?.join(name))
    }

    async fn remove_icon_files(&self, id: &str, keep: Option<&str>) {
        let Ok(dir) = self.dir(id) else { return };
        let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
            return;
        };
        while let Ok(Some(e)) = rd.next_entry().await {
            let name = e.file_name().to_string_lossy().into_owned();
            if is_icon_file(&name) && Some(name.as_str()) != keep {
                let _ = tokio::fs::remove_file(e.path()).await;
            }
        }
    }

    pub async fn record_play(&self, id: &str, started: i64, secs: u64) -> Result<()> {
        self.modify(id, |i| {
            i.last_played = Some(started);
            i.play_time_secs += secs;
            i.launches += 1;
        })
        .await
        .map(|_| ())
    }

    pub async fn delete(&self, id: &str) -> Result<()> {
        let _g = self.lock.lock().await;
        let dir = self.dir(id)?;
        if !dir.join(FILE).is_file() {
            return Err(Error::InstanceNotFound(id.to_owned()));
        }
        let external = self.get(id).await?.game_dir;
        tokio::fs::remove_dir_all(&dir).await.at(&dir)?;
        // A folder elsewhere goes only if the launcher created it for this very instance.
        if let Some(g) = external.filter(|g| belongs_to(g, id)) {
            tokio::fs::remove_dir_all(&g).await.at(&g)?;
        }
        Ok(())
    }

    /// Move the game folder to `target` (an empty or new folder), or back into the launcher's
    /// data with `None`. Files are moved (renamed, or copied then removed across drives).
    pub async fn move_game_dir(&self, id: &str, target: Option<PathBuf>) -> Result<Instance> {
        let _g = self.lock.lock().await;
        let inst = self.get(id).await?;
        let from = self.game_dir(id)?;
        let default = self.dir(id)?.join("minecraft");
        let to = target.clone().unwrap_or_else(|| default.clone());
        if to == from {
            return Ok(inst);
        }
        let (f, t, i, external) = (from.clone(), to.clone(), id.to_owned(), target.is_some());
        crate::util::blocking(move || -> Result<()> {
            if external {
                prepare_external_game_dir(&t, &i)?;
            } else if t.exists() {
                std::fs::remove_dir(&t).map_err(|_| Error::FolderNotEmpty(t.clone()))?;
            }
            // The new folder is empty but for the marker: out of the way for the rename.
            let _ = std::fs::remove_file(t.join(GAME_DIR_MARKER));
            let _ = std::fs::remove_dir(&t);
            // Same drive: one rename. Otherwise copy, then delete the source.
            if std::fs::rename(&f, &t).is_err() {
                if let Err(e) = copy_dir_sync(&f, &t, &|_| false) {
                    // Half a copy would only be in the way of another try.
                    let _ = std::fs::remove_dir_all(&t);
                    return Err(e);
                }
                // Everything is in the new place: leftovers in the old one don't undo the move.
                if let Err(e) = std::fs::remove_dir_all(&f) {
                    tracing::warn!(folder = %f.display(), error = %e, "old game folder not removed");
                }
            }
            let marker = t.join(GAME_DIR_MARKER);
            if external {
                std::fs::write(&marker, &i).at(&marker)?;
            } else {
                let _ = std::fs::remove_file(&marker);
            }
            Ok(())
        })
        .await?;
        let mut inst = inst;
        inst.game_dir = target;
        self.write(&inst).await?;
        Ok(inst)
    }

    /// Create an instance and fill it in (files from a pack or another launcher); one that fails
    /// half-way leaves no instance behind.
    pub async fn create_with<T, Fut>(
        &self,
        spec: NewInstance,
        fill: impl FnOnce(Instance) -> Fut,
    ) -> Result<T>
    where
        Fut: std::future::Future<Output = Result<T>>,
    {
        let inst = self.create(spec).await?;
        let id = inst.id.clone();
        let result = fill(inst).await;
        if result.is_err() {
            let _ = self.delete(&id).await;
        }
        result
    }

    /// All group names in use, for the UI's group picker.
    pub async fn groups(&self) -> Vec<String> {
        let mut g: Vec<String> = self
            .list()
            .await
            .into_iter()
            .filter_map(|i| i.group)
            .collect();
        g.sort_by_key(|s| s.to_lowercase());
        g.dedup();
        g
    }
}

#[cfg(test)]
mod tests {

    #[test]
    fn versions_stay_inside_their_folder() {
        for ok in [
            "1.21.11",
            "26.3",
            "1.14 Pre-Release 1",
            "0.16.9",
            "1.20.1-47.2.0",
            "0.26.4-beta.1",
            "21.1.77+fix",
            "1.14_combat-212796",
        ] {
            assert!(validate_version(ok).is_ok(), "{ok}");
        }
        for bad in ["", "../../x", "..", "a/b", "a\\b", "C:x", "1.21\0", "x..y"] {
            assert!(validate_version(bad).is_err(), "{bad:?}");
        }
    }

    use super::*;

    pub(super) fn spec(name: &str) -> NewInstance {
        NewInstance {
            name: name.into(),
            game_version: "26.3".into(),
            loader: LoaderKind::Fabric,
            loader_version: None,
            icon: None,
            group: Some("Survival".into()),
            game_dir: None,
            link_existing: false,
            aerion_mod: false,
            shared_options: false,
        }
    }

    #[tokio::test]
    async fn island_is_one_of_the_known_ones() {
        let dir = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(dir.path().join("instances"));
        let a = m.create(spec("A")).await.unwrap();
        assert_eq!(a.island, None);
        let snowy = m
            .update(Instance {
                island: Some("snow".into()),
                ..a.clone()
            })
            .await
            .unwrap();
        assert_eq!(snowy.island.as_deref(), Some("snow"));
        assert!(
            m.update(Instance {
                island: Some("moon".into()),
                ..a
            })
            .await
            .is_err()
        );
    }

    #[tokio::test]
    async fn fabric_plus_aerion() {
        let dir = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(dir.path().join("instances"));
        let a = m
            .create(NewInstance {
                aerion_mod: true,
                ..spec("A")
            })
            .await
            .unwrap();
        assert!(a.aerion_mod);
        // Only Fabric can load the mod.
        let v = m
            .create(NewInstance {
                aerion_mod: true,
                loader: LoaderKind::Vanilla,
                ..spec("V")
            })
            .await
            .unwrap();
        assert!(!v.aerion_mod);
    }

    #[tokio::test]
    async fn crud_clone_and_unique_ids() {
        let dir = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(dir.path().join("instances"));
        let a = m.create(spec("Mój świat")).await.unwrap();
        assert_eq!(a.id, "Mój świat");
        let b = m.create(spec("Mój świat")).await.unwrap();
        assert_eq!(b.id, "Mój świat (2)");
        assert_eq!(b.name, "Mój świat (2)");
        assert!(m.game_dir(&a.id).unwrap().is_dir());

        std::fs::create_dir_all(m.game_dir(&a.id).unwrap().join("saves/World 1")).unwrap();
        std::fs::write(
            m.game_dir(&a.id).unwrap().join("saves/World 1/level.dat"),
            b"x",
        )
        .unwrap();
        std::fs::create_dir_all(m.game_dir(&a.id).unwrap().join("logs")).unwrap();
        let c = m.clone_instance(&a.id, "Kopia").await.unwrap();
        assert!(
            m.game_dir(&c.id)
                .unwrap()
                .join("saves/World 1/level.dat")
                .is_file()
        );
        assert!(!m.game_dir(&c.id).unwrap().join("logs").exists());

        let mut edited = m.get(&a.id).await.unwrap();
        edited.version_id = Some("fabric-loader-x".into());
        let edited = m.update(edited).await.unwrap();
        let mut changed = edited.clone();
        changed.game_version = "1.21.11".into();
        assert!(
            m.update(changed).await.unwrap().version_id.is_none(),
            "version change resets profile"
        );

        let mut bad = m.get(&a.id).await.unwrap();
        bad.jvm_args = vec!["-cp".into()];
        assert!(m.update(bad).await.is_err());

        m.record_play(&a.id, 100, 30).await.unwrap();
        assert_eq!(m.get(&a.id).await.unwrap().play_time_secs, 30);
        assert_eq!(m.list().await.len(), 3);
        assert_eq!(m.groups().await, ["Survival"]);
        m.delete(&b.id).await.unwrap();
        assert_eq!(m.list().await.len(), 2);
        assert!(m.dir("../escape").unwrap_err().info().code == "instance.notFound");
    }

    #[tokio::test]
    async fn game_folder_elsewhere() {
        let dir = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(dir.path().join("instances"));
        let external = dir.path().join("D/Gry/Survival");

        let mut s = spec("Daleko");
        s.game_dir = Some(external.clone());
        let a = m.create(s).await.unwrap();
        assert_eq!(m.game_dir(&a.id).unwrap(), external);
        assert!(external.join(GAME_DIR_MARKER).is_file());
        std::fs::create_dir_all(external.join("saves/W")).unwrap();

        // A folder with other files is refused.
        let busy = dir.path().join("busy");
        std::fs::create_dir_all(&busy).unwrap();
        std::fs::write(busy.join("photo.jpg"), b"x").unwrap();
        let mut s = spec("Zajęty");
        s.game_dir = Some(busy.clone());
        assert_eq!(
            m.create(s).await.unwrap_err().info().code,
            "instance.folderNotEmpty"
        );
        assert!(m.move_game_dir(&a.id, Some(busy.clone())).await.is_err());

        // Back into the launcher's folder and out again.
        let a = m.move_game_dir(&a.id, None).await.unwrap();
        assert!(a.game_dir.is_none());
        assert!(m.game_dir(&a.id).unwrap().join("saves/W").is_dir());
        assert!(!external.exists());
        let elsewhere = dir.path().join("E/Inne");
        m.move_game_dir(&a.id, Some(elsewhere.clone()))
            .await
            .unwrap();
        assert!(elsewhere.join("saves/W").is_dir());

        // Clones get their own copy; deleting removes only marked folders.
        let c = m.clone_instance(&a.id, "Kopia daleko").await.unwrap();
        assert!(c.game_dir.is_none());
        assert!(m.game_dir(&c.id).unwrap().join("saves/W").is_dir());
        m.delete(&a.id).await.unwrap();
        assert!(!elsewhere.exists());
        assert!(busy.join("photo.jpg").is_file());
    }

    #[tokio::test]
    async fn icons_and_favourites() {
        let dir = tempfile::tempdir().unwrap();
        let m = InstanceManager::new(dir.path().join("instances"));
        let mut s = spec("Ikony");
        s.icon = Some("diamond".into());
        let a = m.create(s).await.unwrap();
        assert_eq!(a.icon.as_deref(), Some("diamond"));
        let mut bad = spec("Zła");
        bad.icon = Some("../x".into());
        assert!(m.create(bad).await.is_err());

        let png = dir.path().join("pic.png");
        std::fs::write(&png, crate::util::image::test_png(32, 32)).unwrap();
        let a = m.import_icon(&a.id, &png).await.unwrap();
        let file = a
            .icon
            .as_deref()
            .unwrap()
            .strip_prefix("file:")
            .unwrap()
            .to_owned();
        assert!(m.icon_file(&a.id, &file).unwrap().is_file());
        assert!(m.icon_file(&a.id, "../instance.json").is_err());
        let txt = dir.path().join("note.txt");
        std::fs::write(&txt, b"hello").unwrap();
        assert_eq!(
            m.import_icon(&a.id, &txt).await.unwrap_err().info().code,
            "image.unsupported"
        );

        let a = m
            .set_icon(&a.id, Some("mc:item/diamond_sword".into()))
            .await
            .unwrap();
        assert_eq!(a.icon.as_deref(), Some("mc:item/diamond_sword"));
        assert!(
            m.set_icon(&a.id, Some("mc:entity/creeper".into()))
                .await
                .is_err()
        );
        assert!(
            !m.icon_file(&a.id, &file).unwrap().exists(),
            "old file removed"
        );
        assert!(
            m.set_icon(&a.id, Some("file:icon-1.png".into()))
                .await
                .is_err()
        );

        assert!(m.set_favorite(&a.id, true).await.unwrap().favorite);
        assert!(m.get(&a.id).await.unwrap().favorite);
    }
}
