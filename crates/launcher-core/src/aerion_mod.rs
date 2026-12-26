//! The Aerion mod (`mod/` in the repository): a small Fabric mod that draws the game's menus in
//! the launcher's theme. The launcher keeps the jar and the current theme in `<root>/aerion-mod`
//! and loads the jar with `-Dfabric.addMods`, so it never appears in the player's mods folder.

pub mod badge_choice;
pub mod badges;
pub mod game_mods;
pub mod handover;
pub mod hud;
pub mod page;
pub mod update;

use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::error::{IoContext, Result};
use crate::loaders::LoaderKind;
use crate::paths::{Paths, display_path};

/// Game versions the bundled jars are built for (one jar each).
pub const GAME_VERSIONS: &[&str] = &["26.4", "26.3", "1.21.11"];

/// Game versions the mod runs on: the bundled ones and any a downloaded update adds.
pub fn game_versions(paths: &Paths) -> Vec<String> {
    let mut out: Vec<String> = GAME_VERSIONS.iter().map(|v| (*v).to_owned()).collect();
    for v in update::installed(paths)
        .map(|s| s.game_versions)
        .unwrap_or_default()
    {
        if !out.contains(&v) {
            out.push(v);
        }
    }
    out
}

fn jar_name(game_version: &str) -> String {
    format!("aerion-ui-{game_version}.jar")
}

/// Colours the mod uses, resolved by the launcher from the active theme (the mod parses no CSS).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct GameTheme {
    pub name: String,
    /// `dark` or `light`.
    pub base: String,
    pub bg: String,
    pub surface: String,
    pub surface2: String,
    pub border: String,
    pub text: String,
    pub text_muted: String,
    pub accent: String,
    pub accent_text: String,
    /// Background gradient stops (`#rrggbb`), top to bottom; empty = `bg`.
    pub gradient: Vec<String>,
    /// Corner radius of medium controls in CSS pixels.
    pub radius: u32,
    /// The player's choices ([`crate::settings::GameUiPrefs`]); particles carry the theme's kind
    /// (`sparkles`, `dust`, `snow`) or `none`.
    pub colors: bool,
    pub particles: String,
    pub logo: bool,
    /// Springy menus and fading modules, from the theme's `motion.effects`; the HUD file's own
    /// `animations` overrides it.
    #[serde(default = "yes")]
    pub animations: bool,
    /// The theme's background picture for the menus: a theme asset's file name (PNG, JPEG or
    /// GIF, animated or not), or none for the gradient.
    #[serde(default)]
    pub background_asset: Option<String>,
    /// How much the picture is darkened behind the menus, 0–1.
    #[serde(default)]
    pub background_dim: f32,
    /// Absolute path of that picture for the mod; set by [`write_theme`], ignored from callers.
    #[serde(default)]
    pub background_file: Option<String>,
    /// The launcher's id of this theme, so the mod can mark it among `choices`.
    #[serde(default)]
    pub id: String,
    /// Every theme the player has, for picking one in the game's menu (the mod asks for it with
    /// [`THEME_REQUEST`]; the launcher switches and writes this file again).
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub choices: Vec<GameThemeChoice>,
    /// This theme as a code to share (`aerion1:…`, see the launcher's `shareCode.ts`), for the
    /// game's "Copy code"; its presence also tells the mod the launcher takes codes back.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub code: Option<String>,
}

/// A theme the game's menu offers: enough to draw its tile.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct GameThemeChoice {
    pub id: String,
    pub name: String,
    pub bg: String,
    pub surface: String,
    pub accent: String,
}

/// The file the mod writes to ask the launcher for another theme: `{"id": "<theme id>"}` to
/// switch, or `{"code": "aerion1:…"}` to add the theme in a code someone shared and switch to it.
pub const THEME_REQUEST: &str = "theme-request.json";

/// The longest theme code taken (as the launcher's `shareCode.ts`).
const MAX_CODE: usize = 24_000;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ThemeRequest {
    Switch(String),
    Add(String),
}

/// What the game asked for, if it did: the request is read once and removed.
pub fn take_theme_request(paths: &Paths) -> Option<ThemeRequest> {
    let path = paths.aerion_mod_dir().join(THEME_REQUEST);
    let text = std::fs::read_to_string(&path).ok()?;
    let _ = std::fs::remove_file(&path);
    let value: serde_json::Value = serde_json::from_str(&text).ok()?;
    if let Some(code) = value.get("code").and_then(|c| c.as_str()) {
        let code = code.trim();
        let ok = code.len() <= MAX_CODE
            && code.strip_prefix("aerion1:").is_some_and(|b| {
                !b.is_empty()
                    && b.bytes()
                        .all(|c| c.is_ascii_alphanumeric() || c == b'-' || c == b'_')
            });
        return ok.then(|| ThemeRequest::Add(code.to_owned()));
    }
    let id = value.get("id")?.as_str()?;
    (!id.is_empty() && id.len() <= 64 && !id.contains(['/', '\\', '\0']))
        .then(|| ThemeRequest::Switch(id.to_owned()))
}

fn yes() -> bool {
    true
}

/// Picture formats the mod can read (Java's own decoders); videos and WebP keep the gradient.
const PICTURES: &[&str] = &["png", "jpg", "jpeg", "gif"];

/// Frames made from a video background for the game's menus, which can't play videos: JPEG
/// pictures and a `frames.json` (delay between them), in the mod's folder rather than the
/// themes folder (which is watched, and would reload for every frame written).
pub fn video_frames_dir(paths: &Paths, video: &str) -> Option<PathBuf> {
    crate::util::fs::safe_join(
        &paths.aerion_mod_dir().join("backgrounds"),
        &format!("{video}.frames"),
    )
    .ok()
}

/// The picture file for the mod: an existing theme asset of a supported format, or the finished
/// frames of a video (`<video>.frames`), nothing else.
fn background_file(paths: &Paths, asset: Option<&str>) -> Option<String> {
    let name = asset?;
    if let Some(video) = name.strip_suffix(".frames") {
        let dir = video_frames_dir(paths, video)?;
        return dir
            .join("frames.json")
            .is_file()
            .then(|| display_path(&dir));
    }
    let ext = name.rsplit_once('.')?.1.to_ascii_lowercase();
    if !PICTURES.contains(&ext.as_str()) {
        return None;
    }
    let path = crate::util::fs::safe_join(&paths.theme_assets_dir(), name).ok()?;
    path.is_file().then(|| display_path(&path))
}

fn theme_file(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("theme.json")
}

fn supports(paths: &Paths, loader: LoaderKind, game_version: &str) -> bool {
    loader == LoaderKind::Fabric && game_versions(paths).iter().any(|v| v == game_version)
}

/// Write a bundled jar unless the same bytes are already there.
pub fn install_jar(paths: &Paths, game_version: &str, bytes: &[u8]) -> Result<PathBuf> {
    let dir = paths.aerion_mod_dir();
    std::fs::create_dir_all(&dir).at(&dir)?;
    let name = jar_name(game_version);
    let jar = dir.join(&name);
    if std::fs::read(&jar).ok().as_deref() != Some(bytes) {
        let tmp = dir.join(format!("{name}.tmp"));
        std::fs::write(&tmp, bytes).at(&tmp)?;
        std::fs::rename(&tmp, &jar).at(&jar)?;
    }
    // The single jar of 0.1.x–0.2.x is no longer used.
    let _ = std::fs::remove_file(dir.join("aerion-ui.jar"));
    Ok(jar)
}

/// Save the theme where running games pick it up (they poll the file once a second).
pub async fn write_theme(paths: &Paths, theme: &GameTheme) -> Result<()> {
    let mut theme = theme.clone();
    theme.background_file = background_file(paths, theme.background_asset.as_deref());
    theme.background_dim = theme.background_dim.clamp(0.0, 1.0);
    crate::util::fs::write_json(theme_file(paths), &theme).await
}

/// JVM arguments that load the mod into an instance, or nothing where it can't run.
pub fn jvm_args(
    paths: &Paths,
    instance_id: &str,
    loader: LoaderKind,
    game_version: &str,
) -> Vec<String> {
    // A newer mod downloaded since this launcher was built wins over the bundled one.
    let jar = update::jar(paths, game_version)
        .unwrap_or_else(|| paths.aerion_mod_dir().join(jar_name(game_version)));
    if !supports(paths, loader, game_version) || !jar.is_file() {
        return Vec::new();
    }
    vec![
        format!("-Dfabric.addMods={}", display_path(&jar)),
        format!("-Daerion.theme={}", display_path(&theme_file(paths))),
        format!("-Daerion.hud={}", display_path(&hud::file(paths))),
        format!("-Daerion.badges={}", display_path(&badges::file(paths))),
        format!(
            "-Daerion.status={}",
            display_path(&status_file(paths, instance_id))
        ),
        // This launcher starts the game again when the mod asks from the game
        // (`<status>.relaunch`, see [`take_relaunch`]); older ones would only see it close.
        "-Daerion.relaunch=1".to_owned(),
        // This launcher answers the mod's questions about the instance's mods there.
        format!(
            "-Daerion.mods={}",
            display_path(&game_mods::dir(paths, instance_id))
        ),
    ]
}

/// A file name for an instance id, which may hold any characters.
fn safe_id(instance_id: &str) -> String {
    let safe: String = instance_id
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() { c } else { '_' })
        .take(40)
        .collect();
    // FNV-1a keeps ids that differ only in replaced characters apart.
    let hash = instance_id.bytes().fold(0x811c_9dc5_u32, |h, b| {
        (h ^ u32::from(b)).wrapping_mul(0x0100_0193)
    });
    format!("{safe}-{hash:08x}")
}

/// Where the mod reports the game's FPS for an instance.
fn status_file(paths: &Paths, instance_id: &str) -> PathBuf {
    paths
        .aerion_mod_dir()
        .join("status")
        .join(format!("{}.json", safe_id(instance_id)))
}

/// Asks a running game's mod to close for a restart (mods changed while it ran): the mod notes
/// where the player is in `<status>.rejoin` and closes the game the normal way (saving the world).
pub fn request_restart(paths: &Paths, instance_id: &str) -> Result<()> {
    let status = status_file(paths, instance_id);
    let dir = status.parent().map(Path::to_path_buf).unwrap_or_default();
    std::fs::create_dir_all(&dir).at(&dir)?;
    let _ = std::fs::remove_file(sibling(&status, "rejoin"));
    let req = sibling(&status, "restart");
    std::fs::write(&req, b"").at(&req)
}

/// Takes back an unanswered restart request (the game closed some other way, or has no mod).
pub fn cancel_restart(paths: &Paths, instance_id: &str) {
    let _ = std::fs::remove_file(sibling(&status_file(paths, instance_id), "restart"));
}

/// Whether the game closed because the player asked from the game to restart it and come back
/// (the mod leaves `<status>.relaunch`, beside `<status>.rejoin`). Read once and removed.
pub fn take_relaunch(paths: &Paths, instance_id: &str) -> bool {
    std::fs::remove_file(sibling(&status_file(paths, instance_id), "relaunch")).is_ok()
}

/// Where the mod said the player was when it closed for a restart: read once and removed. An
/// empty note means the menus.
pub fn take_rejoin(paths: &Paths, instance_id: &str) -> Option<crate::instances::launch::Join> {
    use crate::instances::launch::Join;
    let path = sibling(&status_file(paths, instance_id), "rejoin");
    let text = std::fs::read_to_string(&path).ok()?;
    let _ = std::fs::remove_file(&path);
    let value: serde_json::Value = serde_json::from_str(&text).ok()?;
    if value.as_object().is_some_and(|o| o.is_empty()) {
        return Some(Join::Menu);
    }
    let text_of = |k: &str| {
        value
            .get(k)
            .and_then(|v| v.as_str())
            .map(str::trim)
            .filter(|s| !s.is_empty() && s.len() <= 255)
            .map(str::to_owned)
    };
    if let Some(w) =
        text_of("world").filter(|w| !w.contains(['/', '\\', '\0']) && w != ".." && w != ".")
    {
        return Some(Join::World(w));
    }
    // A server address is `host[:port]`: nothing that could read as a second argument.
    text_of("server")
        .filter(|s| !s.starts_with('-') && !s.chars().any(|c| c.is_whitespace() || c.is_control()))
        .map(Join::Server)
}

fn sibling(status: &Path, suffix: &str) -> PathBuf {
    let mut name = status.file_name().unwrap_or_default().to_os_string();
    name.push(format!(".{suffix}"));
    status.with_file_name(name)
}

/// What the mod reports about the running game about once a second.
#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Status {
    pub fps: u32,
    /// Used Java heap (mods from 1.0.0 on).
    pub heap_mb: Option<u32>,
    pub heap_max_mb: Option<u32>,
    /// A world is open (not the menus).
    pub in_world: Option<bool>,
    /// The game slows itself on purpose: nobody plays, or its window isn't in front (mods from
    /// 1.29 on).
    #[serde(default)]
    pub held: bool,
    /// The most FPS the video settings allow (frame limit, VSync); 0 for no limit (mods from
    /// 1.29 on).
    pub fps_max: Option<u32>,
    /// Processor time of the mod's own parts per frame over the last second (mods from 1.3 on).
    pub cost_ms: Option<f32>,
    /// The biggest of those parts by id (HUD module or feature).
    #[serde(default)]
    pub cost_parts: std::collections::BTreeMap<String, f32>,
    /// Time on the mod's own threads per second (reading windows for the panels).
    pub background_ms: Option<f32>,
    /// The game has loaded and shows a world or a menu (mods from 1.12.0 on).
    #[serde(default)]
    pub started: bool,
    /// Milliseconds since the epoch when the mod wrote the file.
    time: i64,
}

/// The mod's report from the last few seconds, if any.
pub fn read_status(paths: &Paths, instance_id: &str) -> Option<Status> {
    let s: Status =
        serde_json::from_slice(&std::fs::read(status_file(paths, instance_id)).ok()?).ok()?;
    let age = crate::util::now_millis().saturating_sub(s.time);
    (age < 3_000).then_some(s)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejoin_note_leads_back_where_the_player_was() {
        use crate::instances::launch::Join;
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        let note = sibling(&status_file(&paths, "i"), "rejoin");
        std::fs::create_dir_all(note.parent().unwrap()).unwrap();
        assert_eq!(take_rejoin(&paths, "i"), None);
        for (text, join) in [
            ("{}", Some(Join::Menu)),
            (r#"{"world":"Home"}"#, Some(Join::World("Home".into()))),
            (r#"{"server":"a.b:1"}"#, Some(Join::Server("a.b:1".into()))),
            (r#"{"world":"../x"}"#, None),
            ("not json", None),
        ] {
            std::fs::write(&note, text).unwrap();
            assert_eq!(take_rejoin(&paths, "i"), join, "{text}");
            assert!(!note.exists());
        }
    }

    #[test]
    fn theme_request_is_read_once() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        std::fs::create_dir_all(paths.aerion_mod_dir()).unwrap();
        let file = paths.aerion_mod_dir().join(THEME_REQUEST);
        std::fs::write(&file, r#"{"id":"emerald"}"#).unwrap();
        assert_eq!(
            take_theme_request(&paths),
            Some(ThemeRequest::Switch("emerald".into()))
        );
        assert!(!file.exists());
        assert_eq!(take_theme_request(&paths), None);
        std::fs::write(&file, r#"{"id":"../x"}"#).unwrap();
        assert_eq!(take_theme_request(&paths), None);
        // A shared code: only its own characters, never anything else in its place.
        std::fs::write(&file, r#"{"code":" aerion1:q1Yq-_0 "}"#).unwrap();
        assert_eq!(
            take_theme_request(&paths),
            Some(ThemeRequest::Add("aerion1:q1Yq-_0".into()))
        );
        for bad in [
            r#"{"code":"aerion1:a/b"}"#,
            r#"{"code":"other:abc"}"#,
            r#"{"code":"aerion1:"}"#,
        ] {
            std::fs::write(&file, bad).unwrap();
            assert_eq!(take_theme_request(&paths), None, "{bad}");
        }
    }

    #[test]
    fn background_only_for_existing_pictures() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        let assets = paths.themes_dir().join("assets");
        std::fs::create_dir_all(&assets).unwrap();
        for f in ["sky.gif", "sky.PNG", "clip.mp4", "pic.webp"] {
            std::fs::write(assets.join(f), b"x").unwrap();
        }
        assert!(
            background_file(&paths, Some("sky.gif"))
                .unwrap()
                .ends_with("sky.gif")
        );
        assert!(background_file(&paths, Some("sky.PNG")).is_some());
        assert_eq!(background_file(&paths, Some("clip.mp4")), None);
        assert_eq!(background_file(&paths, Some("pic.webp")), None);
        assert_eq!(background_file(&paths, Some("missing.gif")), None);
        assert_eq!(background_file(&paths, Some("../../etc/x.gif")), None);
        // A video's frames count once they are finished.
        let frames = video_frames_dir(&paths, "clip.mp4").unwrap();
        std::fs::create_dir_all(&frames).unwrap();
        assert_eq!(background_file(&paths, Some("clip.mp4.frames")), None);
        std::fs::write(frames.join("frames.json"), "{}").unwrap();
        assert!(background_file(&paths, Some("clip.mp4.frames")).is_some());
        assert_eq!(background_file(&paths, Some("../x.frames")), None);
        assert_eq!(background_file(&paths, None), None);
    }

    #[test]
    fn loads_only_where_supported() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        install_jar(&paths, "26.3", b"jar").unwrap();
        let args = jvm_args(&paths, "a", LoaderKind::Fabric, "26.3");
        assert_eq!(args.len(), 7);
        assert!(args.iter().any(|a| a == "-Daerion.relaunch=1"));
        assert!(
            args[0].starts_with("-Dfabric.addMods=") && args[0].ends_with("aerion-ui-26.3.jar")
        );
        // Supported, but its jar isn't installed in this test.
        assert!(jvm_args(&paths, "a", LoaderKind::Fabric, "1.21.11").is_empty());
        assert!(jvm_args(&paths, "a", LoaderKind::Fabric, "1.20.1").is_empty());
        assert!(jvm_args(&paths, "a", LoaderKind::Neoforge, "26.3").is_empty());
    }

    #[test]
    fn reads_fresh_status_only() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        let f = status_file(&paths, "Mój świat");
        assert!(
            f.file_name()
                .unwrap()
                .to_string_lossy()
                .starts_with("M_j__wiat-")
        );
        std::fs::create_dir_all(f.parent().unwrap()).unwrap();
        let now = crate::util::now_millis();
        std::fs::write(&f, format!(r#"{{"fps":144,"time":{now}}}"#)).unwrap();
        assert_eq!(read_status(&paths, "Mój świat").map(|s| s.fps), Some(144));
        std::fs::write(&f, format!(r#"{{"fps":144,"time":{}}}"#, now - 10_000)).unwrap();
        assert_eq!(read_status(&paths, "Mój świat").map(|s| s.fps), None);
    }
}
