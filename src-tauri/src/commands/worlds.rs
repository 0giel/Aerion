//! Worlds (with backups), screenshots, schematics and the server list of an instance.

use launcher_core::instances::options::{self, KeyBinding, OptionsTemplate};
use launcher_core::instances::schematics::{self, Schematic};
use launcher_core::instances::screenshots::{self, GalleryShot, Screenshot};
use launcher_core::instances::servers::{self, SavedServer};
use launcher_core::instances::settings_copy::{self, SettingsFile};
use launcher_core::instances::worlds::{self, WorldBackup, WorldInfo};
use launcher_core::net::mcping::{self, ServerStatus};
use tauri::{AppHandle, State};
use tauri_plugin_opener::OpenerExt;

use super::CmdResult;
use crate::state::AppState;

/// Run blocking file work off the async runtime.
async fn blocking<T: Send + 'static>(
    f: impl FnOnce() -> launcher_core::Result<T> + Send + 'static,
) -> CmdResult<T> {
    Ok(launcher_core::util::blocking(f).await?)
}

fn not_running(state: &AppState, id: &str) -> CmdResult<()> {
    if state.games.is_running(id) {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn list_worlds(state: State<'_, AppState>, id: String) -> CmdResult<Vec<WorldInfo>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || Ok(worlds::list_worlds(&game))).await
}

/// The data packs in one world (file and folder names).
#[tauri::command]
#[specta::specta]
pub async fn world_datapacks(
    state: State<'_, AppState>,
    id: String,
    folder: String,
) -> CmdResult<Vec<String>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || worlds::world_datapacks(&game, &folder)).await
}

/// Puts a data pack from the instance's library into these worlds and out of the others. Allowed
/// while the game runs: a world picks it up when it is next opened.
#[tauri::command]
#[specta::specta]
pub async fn set_datapack_worlds(
    state: State<'_, AppState>,
    id: String,
    file: String,
    worlds: Vec<String>,
) -> CmdResult<()> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || worlds::set_datapack_worlds(&game, &file, &worlds)).await
}

#[tauri::command]
#[specta::specta]
pub async fn list_world_backups(
    state: State<'_, AppState>,
    id: String,
) -> CmdResult<Vec<WorldBackup>> {
    let dir = state.instances.dir(&id)?;
    blocking(move || Ok(worlds::list_backups(&dir))).await
}

#[tauri::command]
#[specta::specta]
pub async fn backup_world(
    state: State<'_, AppState>,
    id: String,
    folder: String,
) -> CmdResult<WorldBackup> {
    let (dir, game) = (state.instances.dir(&id)?, state.instances.game_dir(&id)?);
    blocking(move || worlds::backup_world(&dir, &game, &folder, false)).await
}

/// Restore a backup (the world's current state is backed up first). Returns the world folder.
#[tauri::command]
#[specta::specta]
pub async fn restore_world_backup(
    state: State<'_, AppState>,
    id: String,
    file: String,
) -> CmdResult<String> {
    not_running(&state, &id)?;
    let (dir, game) = (state.instances.dir(&id)?, state.instances.game_dir(&id)?);
    blocking(move || worlds::restore(&dir, &game, &file)).await
}

#[tauri::command]
#[specta::specta]
pub async fn delete_world_backup(
    state: State<'_, AppState>,
    id: String,
    file: String,
) -> CmdResult<()> {
    let dir = state.instances.dir(&id)?;
    blocking(move || worlds::delete_backup(&dir, &file)).await
}

#[tauri::command]
#[specta::specta]
pub async fn list_screenshots(
    state: State<'_, AppState>,
    id: String,
) -> CmdResult<Vec<Screenshot>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || Ok(screenshots::list(&game))).await
}

#[tauri::command]
#[specta::specta]
pub async fn delete_screenshot(
    state: State<'_, AppState>,
    id: String,
    name: String,
) -> CmdResult<()> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || screenshots::delete(&game, &name)).await
}

/// Show a screenshot selected in the system file manager.
#[tauri::command]
#[specta::specta]
pub async fn reveal_screenshot(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    name: String,
) -> CmdResult<()> {
    let path = screenshots::path(&state.instances.game_dir(&id)?, &name)?;
    app.opener()
        .reveal_item_in_dir(&path)
        .map_err(|e| launcher_core::Error::Invalid(e.to_string()))?;
    Ok(())
}

/// Copy a screenshot to a place the player picked in the save dialog (to share it).
#[tauri::command]
#[specta::specta]
pub async fn save_screenshot_copy(
    state: State<'_, AppState>,
    id: String,
    name: String,
    dest: String,
) -> CmdResult<()> {
    let path = screenshots::path(&state.instances.game_dir(&id)?, &name)?;
    blocking(move || {
        std::fs::copy(&path, &dest)
            .map_err(|e| launcher_core::Error::Invalid(format!("{dest}: {e}")))?;
        Ok(())
    })
    .await
}

/// Screenshots of every instance, newest first (the gallery page).
#[tauri::command]
#[specta::specta]
pub async fn all_screenshots(state: State<'_, AppState>) -> CmdResult<Vec<GalleryShot>> {
    let mut dirs = Vec::new();
    for i in state.instances.list().await {
        if let Ok(dir) = state.instances.game_dir_of(&i) {
            dirs.push((i.id, i.name, dir));
        }
    }
    blocking(move || Ok(screenshots::gallery(&dirs))).await
}

/// Open a screenshot in the system image viewer.
#[tauri::command]
#[specta::specta]
pub async fn open_screenshot(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    name: String,
) -> CmdResult<()> {
    let path = screenshots::path(&state.instances.game_dir(&id)?, &name)?;
    app.opener()
        .open_path(path.display().to_string(), None::<&str>)
        .map_err(|e| launcher_core::Error::Invalid(e.to_string()))?;
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn list_servers(state: State<'_, AppState>, id: String) -> CmdResult<Vec<SavedServer>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || servers::list(&game)).await
}

#[tauri::command]
#[specta::specta]
pub async fn add_server(
    state: State<'_, AppState>,
    id: String,
    name: String,
    address: String,
) -> CmdResult<()> {
    mcping::parse_address(&address)?;
    let game = state.instances.game_dir(&id)?;
    blocking(move || servers::add(&game, &name, &address)).await
}

#[tauri::command]
#[specta::specta]
pub async fn remove_server(
    state: State<'_, AppState>,
    id: String,
    address: String,
) -> CmdResult<()> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || servers::remove(&game, &address)).await
}

/// Live status of a server (players, MOTD, icon, ping).
#[tauri::command]
#[specta::specta]
pub async fn server_status(address: String) -> CmdResult<ServerStatus> {
    Ok(mcping::status(&address).await?)
}

/// Settings files (game options, mod configs, servers…) an instance has, for choosing what to copy.
#[tauri::command]
#[specta::specta]
pub async fn list_settings_files(
    state: State<'_, AppState>,
    id: String,
) -> CmdResult<Vec<SettingsFile>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || Ok(settings_copy::list(&game))).await
}

/// Copy the chosen settings files from one instance to others. Returns how many received them.
#[tauri::command]
#[specta::specta]
pub async fn copy_settings_files(
    state: State<'_, AppState>,
    from: String,
    to: Vec<String>,
    paths: Vec<String>,
) -> CmdResult<u32> {
    let src = state.instances.game_dir(&from)?;
    let mut targets = Vec::new();
    for id in to.iter().filter(|id| **id != from) {
        not_running(&state, id)?;
        targets.push(state.instances.game_dir(id)?);
    }
    blocking(move || {
        let mut n = 0;
        for t in &targets {
            if settings_copy::copy(&src, t, &paths)? > 0 {
                n += 1;
            }
        }
        Ok(n)
    })
    .await
}

#[tauri::command]
#[specta::specta]
pub async fn save_options_template(
    state: State<'_, AppState>,
    from: String,
) -> CmdResult<OptionsTemplate> {
    let inst = state.instances.get(&from).await?;
    let (src, dir) = (
        state.instances.game_dir(&from)?,
        state.paths.options_template_dir(),
    );
    blocking(move || options::save_template(&src, &dir, &inst.name)).await
}

#[tauri::command]
#[specta::specta]
pub async fn options_template(state: State<'_, AppState>) -> CmdResult<Option<OptionsTemplate>> {
    Ok(options::template(&state.paths.options_template_dir()))
}

#[tauri::command]
#[specta::specta]
pub async fn clear_options_template(state: State<'_, AppState>) -> CmdResult<()> {
    let dir = state.paths.options_template_dir();
    blocking(move || options::clear_template(&dir)).await
}

/// Whether switching the shared settings on for this instance would change its own settings.
#[tauri::command]
#[specta::specta]
pub async fn shared_options_differ(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<bool> {
    let (shared, game) = (
        state.paths.shared_options_dir(),
        state.instances.game_dir(&instance_id)?,
    );
    blocking(move || Ok(options::would_change(&shared, &game))).await
}

/// This instance's settings (key bindings, video, sound…) become the shared ones. Refused while a
/// game that uses them runs: it would give its own back when it closes.
#[tauri::command]
#[specta::specta]
pub async fn share_instance_options(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<()> {
    if state.games.is_running(&instance_id) || shared_game_running(&state).await {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    let (shared, game) = (
        state.paths.shared_options_dir(),
        state.instances.game_dir(&instance_id)?,
    );
    blocking(move || options::push_shared(&game, &shared).map(|_| ())).await
}

/// Switch the shared settings on or off for one instance (Settings → Game lists them all). On,
/// with `keep_mine`, this instance's settings become the shared ones first. Refused while its game
/// runs: it would give its settings back, or not, by what it started with.
#[tauri::command]
#[specta::specta]
pub async fn set_instance_shared_options(
    state: State<'_, AppState>,
    instance_id: String,
    on: bool,
    keep_mine: bool,
) -> CmdResult<launcher_core::instances::Instance> {
    if state.games.is_running(&instance_id) {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    if on && keep_mine {
        share_instance_options(state.clone(), instance_id.clone()).await?;
    }
    Ok(state.instances.set_shared_options(&instance_id, on).await?)
}

async fn shared_game_running(state: &AppState) -> bool {
    for g in state.games.running() {
        if state
            .instances
            .get(&g.instance_id)
            .await
            .is_ok_and(|i| i.shared_options)
        {
            return true;
        }
    }
    false
}

/// Upload the crash report (or the latest log) of an instance to mclo.gs and return the link.
/// Only files inside the instance's game folder are accepted.
#[tauri::command]
#[specta::specta]
pub async fn share_game_log(
    state: State<'_, AppState>,
    id: String,
    report: Option<String>,
) -> CmdResult<String> {
    let game = state.instances.game_dir(&id)?;
    let report = report.map(std::path::PathBuf::from).filter(|p| {
        p.starts_with(&game)
            && !p
                .components()
                .any(|c| matches!(c, std::path::Component::ParentDir))
    });
    let Some(path) = launcher_core::game::share::pick_log(&game, report.as_deref()) else {
        return Err(launcher_core::Error::Invalid("no log to share".into()).into());
    };
    let http = state.engine.read().await.http.clone();
    let url = launcher_core::game::share::upload(&http, &path).await?;
    tracing::info!(%url, "shared game log");
    Ok(url)
}

/// Where key bindings are read and written: an instance's game folder, or the shared settings.
async fn bindings_dir(
    state: &AppState,
    instance_id: Option<&str>,
) -> launcher_core::error::Result<std::path::PathBuf> {
    match instance_id {
        Some(id) => state.instances.game_dir(id),
        None => Ok(state.paths.shared_options_dir()),
    }
}

/// Changes to the game's video settings for more FPS (the performance page's fixes); what is left
/// out stays as it is.
#[derive(Debug, Default, serde::Deserialize, specta::Type)]
#[serde(rename_all = "camelCase", default)]
pub struct VideoChange {
    pub render_distance: Option<u32>,
    pub simulation_distance: Option<u32>,
    /// No frame limit and no VSync.
    pub uncap: bool,
}

impl VideoChange {
    /// The lines of `options.txt` to write.
    fn options(&self) -> Vec<(&'static str, String)> {
        let mut out = Vec::new();
        if let Some(n) = self.render_distance {
            out.push(("renderDistance", n.clamp(2, 32).to_string()));
        }
        if let Some(n) = self.simulation_distance {
            out.push(("simulationDistance", n.clamp(5, 32).to_string()));
        }
        if self.uncap {
            out.push(("enableVsync", "false".into()));
            // The end of the game's own slider: "unlimited".
            out.push(("maxFps", "260".into()));
        }
        out
    }
}

/// Change the game's video settings for an instance (and the shared settings when it uses them,
/// or the next start would bring the old values back). Refused while the game runs: it writes
/// its own.
#[tauri::command]
#[specta::specta]
pub async fn set_video(
    state: State<'_, AppState>,
    instance_id: String,
    change: VideoChange,
) -> CmdResult<()> {
    if state.games.is_running(&instance_id) {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    let inst = state.instances.get(&instance_id).await?;
    let mut dirs = vec![state.instances.game_dir(&instance_id)?];
    if inst.shared_options {
        dirs.push(state.paths.shared_options_dir());
    }
    launcher_core::util::blocking(move || {
        for d in &dirs {
            for (key, value) in change.options() {
                options::set_value(d, key, &value)?;
            }
        }
        Ok(())
    })
    .await?;
    Ok(())
}

/// The key bindings of an instance (`instanceId`), or of the shared settings (`null`).
#[tauri::command]
#[specta::specta]
pub async fn key_bindings(
    state: State<'_, AppState>,
    instance_id: Option<String>,
) -> CmdResult<Vec<KeyBinding>> {
    let dir = bindings_dir(&state, instance_id.as_deref()).await?;
    Ok(
        tokio::task::spawn_blocking(move || options::read_bindings(&dir))
            .await
            .unwrap_or_default(),
    )
}

/// Change key bindings. Refused while a game uses those settings: it would write its own back.
#[tauri::command]
#[specta::specta]
pub async fn set_key_bindings(
    state: State<'_, AppState>,
    instance_id: Option<String>,
    bindings: Vec<KeyBinding>,
) -> CmdResult<()> {
    let busy = match &instance_id {
        Some(id) => state.games.is_running(id),
        None => shared_game_running(&state).await,
    };
    if busy {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    let dir = bindings_dir(&state, instance_id.as_deref()).await?;
    launcher_core::util::blocking(move || options::write_bindings(&dir, &bindings)).await?;
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn list_schematics(state: State<'_, AppState>, id: String) -> CmdResult<Vec<Schematic>> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || Ok(schematics::list(&game))).await
}

/// Copy schematic files (picked or dropped) into the instance. Returns how many were copied.
#[tauri::command]
#[specta::specta]
pub async fn add_schematics(
    state: State<'_, AppState>,
    id: String,
    paths: Vec<String>,
) -> CmdResult<u32> {
    let game = state.instances.game_dir(&id)?;
    let paths: Vec<std::path::PathBuf> = paths.into_iter().map(Into::into).collect();
    blocking(move || schematics::add(&game, &paths)).await
}

#[tauri::command]
#[specta::specta]
pub async fn delete_schematic(
    state: State<'_, AppState>,
    id: String,
    path: String,
) -> CmdResult<()> {
    let game = state.instances.game_dir(&id)?;
    blocking(move || schematics::delete(&game, &path)).await
}

/// Show a schematic selected in the system file manager.
#[tauri::command]
#[specta::specta]
pub async fn reveal_schematic(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    path: String,
) -> CmdResult<()> {
    let path = schematics::path(&state.instances.game_dir(&id)?, &path)?;
    app.opener()
        .reveal_item_in_dir(&path)
        .map_err(|e| launcher_core::Error::Invalid(e.to_string()))?;
    Ok(())
}
