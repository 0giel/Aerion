use std::path::{Path, PathBuf};

use base64::Engine as _;
use launcher_core::ErrorInfo;
use launcher_core::paths::Paths;
use serde::{Deserialize, Serialize};
use specta::Type;
use tauri::State;

use super::CmdResult;
use crate::state::AppState;
use crate::themes::{content_type, valid_asset, valid_id};

#[derive(Debug, Clone, Serialize, Deserialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct ThemeFile {
    pub id: String,
    /// Raw theme JSON (validated by the UI against the token schema).
    pub json: String,
    pub css: Option<String>,
}

fn bad(msg: &str) -> ErrorInfo {
    ErrorInfo::msg("theme.invalid", msg)
}

fn io(path: &std::path::Path, e: std::io::Error) -> ErrorInfo {
    launcher_core::Error::io(path, e).into()
}

#[tauri::command]
#[specta::specta]
pub async fn list_user_themes(state: State<'_, AppState>) -> CmdResult<Vec<ThemeFile>> {
    let dir = state.paths.themes_dir();
    let mut out = Vec::new();
    let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
        return Ok(out);
    };
    while let Ok(Some(e)) = rd.next_entry().await {
        let p = e.path();
        let Some(id) = p.file_stem().and_then(|s| s.to_str()).map(str::to_owned) else {
            continue;
        };
        if p.extension().is_none_or(|x| x != "json") || !valid_id(&id) {
            continue;
        }
        let Ok(json) = tokio::fs::read_to_string(&p).await else {
            continue;
        };
        let css = tokio::fs::read_to_string(dir.join(format!("{id}.css")))
            .await
            .ok();
        out.push(ThemeFile { id, json, css });
    }
    out.sort_by(|a, b| a.id.cmp(&b.id));
    Ok(out)
}

#[tauri::command]
#[specta::specta]
pub async fn save_user_theme(state: State<'_, AppState>, theme: ThemeFile) -> CmdResult<()> {
    if !valid_id(&theme.id) {
        return Err(bad("theme id may contain a-z, 0-9, - and _"));
    }
    if theme.json.len() > 512 * 1024 || theme.css.as_ref().is_some_and(|c| c.len() > 512 * 1024) {
        return Err(bad("theme is too large"));
    }
    serde_json::from_str::<serde_json::Map<String, serde_json::Value>>(&theme.json)
        .map_err(|e| bad(&e.to_string()))?;
    let dir = state.paths.themes_dir();
    let file = dir.join(format!("{}.json", theme.id));
    let before = background_of(&file).await;
    launcher_core::util::fs::atomic_write(&file, theme.json.as_bytes()).await?;
    if let Some(asset) = before {
        remove_unused_asset(&state.paths, &asset).await;
    }
    let css_path = dir.join(format!("{}.css", theme.id));
    match theme.css.filter(|c| !c.trim().is_empty()) {
        Some(css) => launcher_core::util::fs::atomic_write(&css_path, css.as_bytes()).await?,
        None => {
            let _ = tokio::fs::remove_file(&css_path).await;
        }
    }
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn delete_user_theme(state: State<'_, AppState>, id: String) -> CmdResult<()> {
    if !valid_id(&id) {
        return Err(bad("invalid id"));
    }
    let dir = state.paths.themes_dir();
    let background = background_of(&dir.join(format!("{id}.json"))).await;
    for ext in ["json", "css"] {
        let _ = tokio::fs::remove_file(dir.join(format!("{id}.{ext}"))).await;
    }
    if let Some(asset) = background {
        remove_unused_asset(&state.paths, &asset).await;
    }
    Ok(())
}

/// The picture or video a theme file has in its background.
async fn background_of(theme: &Path) -> Option<String> {
    let json = tokio::fs::read(theme).await.ok()?;
    let map: serde_json::Value = serde_json::from_slice(&json).ok()?;
    let asset = map.pointer("/background/asset")?.as_str()?;
    valid_asset(asset).then(|| asset.to_owned())
}

/// Removes a background no theme has any more (videos take up to 200 MB), with the frames made
/// from it for the game.
async fn remove_unused_asset(paths: &Paths, asset: &str) {
    let dir = paths.themes_dir();
    let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
        return;
    };
    while let Ok(Some(e)) = rd.next_entry().await {
        let theme = e.path();
        if theme.extension().is_none_or(|x| x != "json") {
            continue;
        }
        // Looked for in the text, so a theme with a mistake in it keeps its picture too.
        match tokio::fs::read_to_string(&theme).await {
            Ok(text) if !text.contains(asset) => {}
            _ => return,
        }
    }
    let _ = tokio::fs::remove_file(paths.theme_assets_dir().join(asset)).await;
    if let Some(frames) = launcher_core::aerion_mod::video_frames_dir(paths, asset) {
        let _ = tokio::fs::remove_dir_all(frames).await;
    }
}

/// Copy an image/video into the themes asset folder; returns the asset name.
#[tauri::command]
#[specta::specta]
pub async fn add_theme_asset(state: State<'_, AppState>, path: String) -> CmdResult<String> {
    let src = PathBuf::from(&path);
    let meta = tokio::fs::metadata(&src).await.map_err(|e| io(&src, e))?;
    if meta.len() > 200 * 1024 * 1024 {
        return Err(bad("file is larger than 200 MB"));
    }
    let ext = src
        .extension()
        .and_then(|e| e.to_str())
        .unwrap_or("")
        .to_ascii_lowercase();
    if content_type(&format!("x.{ext}")) == "application/octet-stream" {
        return Err(bad("unsupported file type"));
    }
    let name = format!(
        "bg-{}.{ext}",
        &uuid::Uuid::new_v4().simple().to_string()[..12]
    );
    let dir = state.paths.theme_assets_dir();
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| io(&dir, e))?;
    tokio::fs::copy(&src, dir.join(&name))
        .await
        .map_err(|e| io(&src, e))?;
    Ok(name)
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct Bundle {
    #[serde(flatten)]
    theme: serde_json::Map<String, serde_json::Value>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    custom_css: Option<String>,
    /// `asset name → data URI`
    #[serde(default, skip_serializing_if = "std::collections::BTreeMap::is_empty")]
    embedded_assets: std::collections::BTreeMap<String, String>,
}

/// Export one self-contained file: theme JSON + custom CSS + background asset (data URI).
#[tauri::command]
#[specta::specta]
pub async fn export_theme(
    state: State<'_, AppState>,
    theme: ThemeFile,
    path: String,
) -> CmdResult<()> {
    let map: serde_json::Map<String, serde_json::Value> =
        serde_json::from_str(&theme.json).map_err(|e| bad(&e.to_string()))?;
    let mut embedded = std::collections::BTreeMap::new();
    if let Some(asset) = map
        .get("background")
        .and_then(|b| b.get("asset"))
        .and_then(|a| a.as_str())
        && valid_asset(asset)
    {
        let p = state.paths.theme_assets_dir().join(asset);
        if let Ok(bytes) = tokio::fs::read(&p).await {
            let b64 = base64::engine::general_purpose::STANDARD.encode(bytes);
            embedded.insert(
                asset.to_owned(),
                format!("data:{};base64,{b64}", content_type(asset)),
            );
        }
    }
    let bundle = Bundle {
        theme: map,
        custom_css: theme.css.filter(|c| !c.trim().is_empty()),
        embedded_assets: embedded,
    };
    let bytes = serde_json::to_vec_pretty(&bundle).map_err(|e| bad(&e.to_string()))?;
    let dest = PathBuf::from(&path);
    tokio::fs::write(&dest, bytes)
        .await
        .map_err(|e| io(&dest, e))
}

/// Import a theme file (plain theme JSON or an exported bundle). Returns the stored theme.
#[tauri::command]
#[specta::specta]
pub async fn import_theme(state: State<'_, AppState>, path: String) -> CmdResult<ThemeFile> {
    let src = PathBuf::from(&path);
    let meta = tokio::fs::metadata(&src).await.map_err(|e| io(&src, e))?;
    if meta.len() > 300 * 1024 * 1024 {
        return Err(bad("file too large"));
    }
    let bytes = tokio::fs::read(&src).await.map_err(|e| io(&src, e))?;
    let mut bundle: Bundle = serde_json::from_slice(&bytes).map_err(|e| bad(&e.to_string()))?;
    let themes = state.paths.themes_dir();
    let assets = state.paths.theme_assets_dir();
    for (name, uri) in &bundle.embedded_assets {
        if !valid_asset(name) {
            continue;
        }
        let Some((_, data)) = uri.split_once(";base64,") else {
            continue;
        };
        let Ok(decoded) = base64::engine::general_purpose::STANDARD.decode(data) else {
            continue;
        };
        tokio::fs::create_dir_all(&assets)
            .await
            .map_err(|e| io(&assets, e))?;
        tokio::fs::write(assets.join(name), decoded)
            .await
            .map_err(|e| io(&assets, e))?;
    }
    let base: String = bundle
        .theme
        .get("name")
        .and_then(|n| n.as_str())
        .unwrap_or("theme")
        .to_lowercase()
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() { c } else { '-' })
        .collect::<String>()
        .trim_matches('-')
        .chars()
        .take(40)
        .collect();
    let base = if base.is_empty() || !valid_id(&base) {
        "theme".to_owned()
    } else {
        base
    };
    let mut id = base.clone();
    let mut n = 2;
    while themes.join(format!("{id}.json")).exists() {
        id = format!("{base}-{n}");
        n += 1;
    }
    bundle
        .theme
        .insert("id".into(), serde_json::Value::String(id.clone()));
    let json = serde_json::to_string_pretty(&bundle.theme).map_err(|e| bad(&e.to_string()))?;
    let file = ThemeFile {
        id,
        json,
        css: bundle.custom_css.take(),
    };
    save_user_theme(state, file.clone()).await?;
    Ok(file)
}

/// Community theme gallery: an index and theme files in the project's GitHub repository.
const GALLERY: &str = "https://raw.githubusercontent.com/0giel/Aerion/main/themes/";

#[derive(Debug, Clone, Serialize, Deserialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct GalleryPreview {
    pub bg: String,
    pub surface: String,
    pub text: String,
    pub accent: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct GalleryTheme {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub author: String,
    #[serde(default)]
    pub description: String,
    pub file: String,
    pub preview: Option<GalleryPreview>,
}

#[derive(Deserialize)]
struct GalleryIndex {
    themes: Vec<GalleryTheme>,
}

/// The gallery's file names are `<id>.json` and nothing else (they become URL paths).
fn gallery_file_ok(t: &GalleryTheme) -> bool {
    valid_id(&t.id) && t.file == format!("{}.json", t.id)
}

#[tauri::command]
#[specta::specta]
pub async fn gallery_themes(state: State<'_, AppState>) -> CmdResult<Vec<GalleryTheme>> {
    let engine = state.engine().await;
    let index: GalleryIndex = engine
        .http
        .get_json(&format!("{GALLERY}index.json"))
        .await?;
    Ok(index
        .themes
        .into_iter()
        .filter(gallery_file_ok)
        .take(200)
        .collect())
}

/// Download a gallery theme into the user's themes (JSON only: gallery themes carry no CSS).
#[tauri::command]
#[specta::specta]
pub async fn install_gallery_theme(state: State<'_, AppState>, id: String) -> CmdResult<String> {
    if !valid_id(&id) {
        return Err(bad("invalid theme id"));
    }
    let bytes = state
        .engine()
        .await
        .http
        .get_bytes(&format!("{GALLERY}{id}.json"))
        .await?;
    if bytes.len() > 512 * 1024 {
        return Err(bad("theme is too large"));
    }
    let mut json: serde_json::Map<String, serde_json::Value> =
        serde_json::from_slice(&bytes).map_err(|e| bad(&e.to_string()))?;
    json.insert("id".into(), serde_json::Value::String(id.clone()));
    json.remove("$schema");
    let text = serde_json::to_string_pretty(&json).map_err(|e| bad(&e.to_string()))?;
    save_user_theme(
        state,
        ThemeFile {
            id: id.clone(),
            json: text,
            css: None,
        },
    )
    .await?;
    Ok(id)
}

/// Save the active theme's colours for running and future games with the Aerion mod.
fn frames_dir(state: &AppState, video: &str) -> CmdResult<PathBuf> {
    let is_video = matches!(
        video
            .rsplit('.')
            .next()
            .map(str::to_ascii_lowercase)
            .as_deref(),
        Some("mp4" | "m4v" | "webm" | "ogv")
    );
    if !valid_asset(video) || !is_video {
        return Err(bad("not a video"));
    }
    launcher_core::aerion_mod::video_frames_dir(&state.paths, video).ok_or_else(|| bad("bad name"))
}

/// Whether the game already has finished frames of this video background.
#[tauri::command]
#[specta::specta]
pub async fn video_frames_ready(state: State<'_, AppState>, video: String) -> CmdResult<bool> {
    Ok(frames_dir(&state, &video)?.join("frames.json").is_file())
}

/// Start over: the frames of this video are made again (one per call of `save_video_frame`).
#[tauri::command]
#[specta::specta]
pub async fn begin_video_frames(state: State<'_, AppState>, video: String) -> CmdResult<()> {
    let dir = frames_dir(&state, &video)?;
    let _ = tokio::fs::remove_dir_all(&dir).await;
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| io(&dir, e))
}

/// One frame, a JPEG picture as base64, grabbed from the video by the window.
#[tauri::command]
#[specta::specta]
pub async fn save_video_frame(
    state: State<'_, AppState>,
    video: String,
    index: u32,
    jpeg: String,
) -> CmdResult<()> {
    let dir = frames_dir(&state, &video)?;
    if index >= 400 || jpeg.len() > 4 << 20 {
        return Err(bad("too many or too large frames"));
    }
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(jpeg.as_bytes())
        .map_err(|_| bad("not base64"))?;
    if !bytes.starts_with(&[0xFF, 0xD8]) {
        return Err(bad("not a JPEG picture"));
    }
    let path = dir.join(format!("frame-{index:04}.jpg"));
    tokio::fs::write(&path, bytes)
        .await
        .map_err(|e| io(&path, e))
}

/// The frames are complete: the game may use them now.
#[tauri::command]
#[specta::specta]
pub async fn finish_video_frames(
    state: State<'_, AppState>,
    video: String,
    delay_ms: u32,
    count: u32,
) -> CmdResult<()> {
    let dir = frames_dir(&state, &video)?;
    let info = serde_json::json!({ "delay": delay_ms.clamp(20, 1000), "count": count });
    let path = dir.join("frames.json");
    tokio::fs::write(&path, info.to_string())
        .await
        .map_err(|e| io(&path, e))
}

#[tauri::command]
#[specta::specta]
pub async fn set_game_theme(
    state: State<'_, AppState>,
    theme: launcher_core::aerion_mod::GameTheme,
) -> CmdResult<()> {
    Ok(launcher_core::aerion_mod::write_theme(&state.paths, &theme).await?)
}

/// HUD modules and client features of the Aerion mod (`hud.json`).
#[tauri::command]
#[specta::specta]
pub async fn get_hud_config(
    state: State<'_, AppState>,
) -> CmdResult<launcher_core::aerion_mod::hud::HudConfig> {
    Ok(launcher_core::aerion_mod::hud::load(&state.paths).await)
}

/// Save HUD settings; running games pick them up within a second.
#[tauri::command]
#[specta::specta]
pub async fn save_hud_config(
    state: State<'_, AppState>,
    config: launcher_core::aerion_mod::hud::HudConfig,
) -> CmdResult<()> {
    Ok(launcher_core::aerion_mod::hud::save(&state.paths, &config).await?)
}

/// The settings with another HUD profile in use (`current_name` names the layout in use when no
/// profile exists yet); not saved, the editor saves as usual.
#[tauri::command]
#[specta::specta]
pub fn switch_hud_profile(
    mut config: launcher_core::aerion_mod::hud::HudConfig,
    name: String,
    current_name: String,
) -> CmdResult<launcher_core::aerion_mod::hud::HudConfig> {
    config.switch_profile(&name, &current_name)?;
    Ok(config)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn a_background_goes_with_the_last_theme_that_has_it() {
        let root = tempfile::tempdir().unwrap();
        let paths = Paths::at(root.path().to_path_buf(), false);
        let dir = paths.themes_dir();
        std::fs::create_dir_all(paths.theme_assets_dir()).unwrap();
        let picture = paths.theme_assets_dir().join("bg-1.png");
        std::fs::write(&picture, b"").unwrap();
        for id in ["one", "copy"] {
            let json = r#"{"background":{"type":"image","asset":"bg-1.png"}}"#;
            std::fs::write(dir.join(format!("{id}.json")), json).unwrap();
        }
        let asset = background_of(&dir.join("one.json")).await.unwrap();
        assert_eq!(asset, "bg-1.png");

        std::fs::remove_file(dir.join("one.json")).unwrap();
        remove_unused_asset(&paths, &asset).await;
        assert!(picture.is_file());

        std::fs::remove_file(dir.join("copy.json")).unwrap();
        remove_unused_asset(&paths, &asset).await;
        assert!(!picture.exists());
    }
}
