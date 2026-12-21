//! World backups on Google Drive: connecting, choosing worlds, uploading (also after a game
//! closes) and bringing a backup back.

use std::collections::HashSet;
use std::time::{Duration, Instant};

use launcher_core::accounts::SecretStore;
use launcher_core::cloud::{
    self, BackupMeta, CloudBackup, CloudConfig, Drive, GoogleApp, GoogleEndpoints, GoogleLogin,
    WorldSync,
};
use launcher_core::instances::worlds;
use launcher_core::{Error, ErrorInfo, Result};
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager, State};
use tauri_plugin_opener::OpenerExt;
use tokio_util::sync::CancellationToken;

use super::CmdResult;
use crate::state::AppState;

/// Cloud state that lives as long as the launcher.
pub struct CloudRuntime {
    app: Option<GoogleApp>,
    ep: GoogleEndpoints,
    /// Access token and when it stops working.
    access: tokio::sync::Mutex<Option<(String, Instant)>>,
    /// Held around read-change-write of `cloud.json`.
    config: tokio::sync::Mutex<()>,
    /// Worlds being uploaded or restored right now.
    busy: std::sync::Mutex<HashSet<String>>,
    login: std::sync::Mutex<Option<CancellationToken>>,
}

/// Debug builds only: `AERION_DEV_GOOGLE=<base url>` sends every Google call to a local stand-in
/// (tests of the whole path without a Google account).
fn dev_endpoints() -> Option<GoogleEndpoints> {
    if !cfg!(debug_assertions) {
        return None;
    }
    let base = std::env::var("AERION_DEV_GOOGLE").ok()?;
    Some(GoogleEndpoints {
        auth: format!("{base}/auth"),
        token: format!("{base}/token"),
        revoke: format!("{base}/revoke"),
        api: format!("{base}/drive/v3"),
        upload: format!("{base}/upload/drive/v3"),
    })
}

impl CloudRuntime {
    pub fn new() -> Self {
        Self {
            app: GoogleApp::detect(),
            ep: dev_endpoints().unwrap_or_default(),
            access: tokio::sync::Mutex::new(None),
            config: tokio::sync::Mutex::new(()),
            busy: std::sync::Mutex::new(HashSet::new()),
            login: std::sync::Mutex::new(None),
        }
    }

    fn busy(&self) -> std::sync::MutexGuard<'_, HashSet<String>> {
        self.busy.lock().unwrap_or_else(|e| e.into_inner())
    }
}

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct CloudStatus {
    /// This copy of the launcher can talk to Google Drive.
    pub available: bool,
    pub connected: bool,
    pub email: Option<String>,
    pub keep: u32,
    pub auto_upload: bool,
    /// The sign-in ended; the player has to connect again.
    pub needs_reconnect: bool,
    /// Instances whose every world goes up, new ones included.
    pub every: Vec<String>,
}

fn status_of(state: &AppState, c: &CloudConfig) -> CloudStatus {
    CloudStatus {
        available: state.cloud.app.is_some(),
        connected: c.connected,
        email: c.email.clone(),
        keep: c.keep,
        auto_upload: c.auto_upload,
        needs_reconnect: c.needs_reconnect,
        every: c.every.iter().cloned().collect(),
    }
}

async fn load(state: &AppState) -> CloudConfig {
    CloudConfig::load(&state.paths.root).await
}

async fn change(state: &AppState, f: impl FnOnce(&mut CloudConfig)) -> Result<CloudConfig> {
    let _held = state.cloud.config.lock().await;
    let mut c = load(state).await;
    f(&mut c);
    c.save(&state.paths.root).await?;
    Ok(c)
}

fn google(state: &AppState) -> Result<&GoogleApp> {
    state.cloud.app.as_ref().ok_or(Error::CloudUnavailable)
}

async fn secret(state: &AppState, value: Option<String>) -> Result<Option<String>> {
    let k = state.keyring.clone();
    launcher_core::util::blocking(move || match value {
        Some(v) if v.is_empty() => k.delete(cloud::SECRET_KEY).map(|()| None),
        Some(v) => k.set(cloud::SECRET_KEY, &v).map(|()| None),
        None => k.get(cloud::SECRET_KEY),
    })
    .await
}

/// A working access token, refreshed when needed. An ended sign-in is remembered so the UI
/// asks to connect again instead of failing on every upload.
async fn token(state: &AppState) -> Result<String> {
    let app = google(state)?;
    let mut cached = state.cloud.access.lock().await;
    if let Some((t, until)) = cached.as_ref()
        && *until > Instant::now() + Duration::from_secs(60)
    {
        return Ok(t.clone());
    }
    let stored = secret(state, None).await.ok().flatten();
    let Some(refresh) = stored.or_else(|| dev_endpoints().map(|_| "dev".to_owned())) else {
        return Err(Error::CloudReconnect);
    };
    let http = state.engine().await.http;
    match cloud::refresh(&http, &state.cloud.ep, app, &refresh).await {
        Ok(t) => {
            *cached = Some((
                t.access_token.clone(),
                Instant::now() + Duration::from_secs(t.expires_in),
            ));
            Ok(t.access_token)
        }
        Err(Error::CloudReconnect) => {
            *cached = None;
            let _ = secret(state, Some(String::new())).await;
            let _ = change(state, |c| c.needs_reconnect = true).await;
            Err(Error::CloudReconnect)
        }
        Err(e) => Err(e),
    }
}

/// Forget the cached token when Drive refuses it, and mark the sign-in as ended.
async fn on_error(state: &AppState, e: Error) -> Error {
    if matches!(e, Error::CloudReconnect) {
        *state.cloud.access.lock().await = None;
        let _ = change(state, |c| c.needs_reconnect = true).await;
    }
    e
}

async fn aerion_folder(state: &AppState, drive: &Drive<'_>) -> Result<String> {
    let known = load(state).await.folder_id;
    let id = drive.folder(known.as_deref()).await?;
    if known.as_deref() != Some(id.as_str()) {
        let keep = id.clone();
        change(state, move |c| c.folder_id = Some(keep)).await?;
    }
    Ok(id)
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_status(state: State<'_, AppState>) -> CmdResult<CloudStatus> {
    Ok(status_of(&state, &load(&state).await))
}

/// Sign in to Google in the browser and keep the refresh token.
#[tauri::command]
#[specta::specta]
pub async fn cloud_connect(app: AppHandle) -> CmdResult<CloudStatus> {
    Ok(connect(&app).await?)
}

pub async fn connect(app: &AppHandle) -> Result<CloudStatus> {
    let state = app.state::<AppState>();
    let g = google(&state)?;
    let cancel = CancellationToken::new();
    if let Some(old) = state
        .cloud
        .login
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .replace(cancel.clone())
    {
        old.cancel();
    }
    let http = state.engine().await.http;
    let login = GoogleLogin::start(&state.cloud.ep, g).await?;
    app.opener()
        .open_url(login.auth_url.clone(), None::<&str>)
        .map_err(|e| Error::Invalid(e.to_string()))?;
    let t = login.finish(&http, &state.cloud.ep, g, &cancel).await?;
    secret(&state, Some(t.refresh_token.clone())).await?;
    *state.cloud.access.lock().await = Some((
        t.access_token.clone(),
        Instant::now() + Duration::from_secs(t.expires_in),
    ));
    let drive = Drive {
        http: &http,
        ep: &state.cloud.ep,
        token: &t.access_token,
    };
    let email = drive.email().await;
    let c = change(&state, |c| {
        c.connected = true;
        c.needs_reconnect = false;
        c.email = email;
    })
    .await?;
    Ok(status_of(&state, &c))
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_cancel_connect(state: State<'_, AppState>) -> CmdResult<()> {
    if let Some(t) = state
        .cloud
        .login
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .take()
    {
        t.cancel();
    }
    Ok(())
}

/// Forget the Google account (the backups stay on the Drive).
#[tauri::command]
#[specta::specta]
pub async fn cloud_disconnect(state: State<'_, AppState>) -> CmdResult<CloudStatus> {
    if let Ok(Some(refresh)) = secret(&state, None).await {
        let http = state.engine().await.http;
        cloud::revoke(&http, &state.cloud.ep, &refresh).await;
    }
    secret(&state, Some(String::new())).await?;
    *state.cloud.access.lock().await = None;
    let c = change(&state, |c| {
        c.connected = false;
        c.needs_reconnect = false;
        c.email = None;
        c.folder_id = None;
    })
    .await?;
    Ok(status_of(&state, &c))
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_set_options(
    state: State<'_, AppState>,
    keep: u32,
    auto_upload: bool,
) -> CmdResult<CloudStatus> {
    let c = change(&state, |c| {
        c.keep = keep.clamp(1, 50);
        c.auto_upload = auto_upload;
    })
    .await?;
    Ok(status_of(&state, &c))
}

/// Worlds of an instance that go to the cloud.
#[tauri::command]
#[specta::specta]
pub async fn cloud_worlds(state: State<'_, AppState>, id: String) -> CmdResult<Vec<String>> {
    Ok(load(&state).await.worlds_of(&id))
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_set_world(
    state: State<'_, AppState>,
    id: String,
    folder: String,
    on: bool,
) -> CmdResult<Vec<String>> {
    Ok(set_world(&state, &id, &folder, on).await?)
}

pub async fn set_world(state: &AppState, id: &str, folder: &str, on: bool) -> Result<Vec<String>> {
    worlds::check_folder(folder)?;
    let key = cloud::world_key(id, folder);
    let c = change(state, |c| {
        if on {
            c.worlds.insert(key);
        } else {
            c.worlds.remove(&key);
        }
    })
    .await?;
    Ok(c.worlds_of(id))
}

/// World folders of an instance on this computer (empty when it has none or is gone).
async fn folders_of(state: &AppState, id: &str) -> Vec<String> {
    let Ok(game) = state.instances.game_dir(id) else {
        return Vec::new();
    };
    launcher_core::util::blocking(move || {
        Ok(worlds::list_worlds(&game)
            .into_iter()
            .map(|w| w.folder)
            .collect())
    })
    .await
    .unwrap_or_default()
}

/// With every world of the instance going up: choose the new ones.
async fn sweep(state: &AppState, id: &str) {
    if !load(state).await.every.contains(id) {
        return;
    }
    let folders = folders_of(state, id).await;
    // Written only when something is new (checked on a copy first).
    if load(state).await.add_new(id, &folders) {
        let _ = change(state, |c| {
            c.add_new(id, &folders);
        })
        .await;
    }
}

/// Every world of an instance to the cloud, new ones included (`on`), or none of them.
#[tauri::command]
#[specta::specta]
pub async fn cloud_set_instance(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    on: bool,
) -> CmdResult<CloudStatus> {
    let c = set_every(&app, &state, &id, on).await?;
    Ok(status_of(&state, &c))
}

/// Every world of an instance on or off (`cloud_set_instance`, and the game's cloud page).
pub async fn set_every(
    app: &AppHandle,
    state: &AppState,
    id: &str,
    on: bool,
) -> Result<CloudConfig> {
    let folders = if on {
        folders_of(state, id).await
    } else {
        Vec::new()
    };
    let c = change(state, |c| c.set_every(id, on, &folders)).await?;
    // Like a single world switched on: what has no copy yet goes up right away.
    let game = state.instances.game_dir(id).ok();
    if let Some(game) =
        game.filter(|_| on && c.connected && !c.needs_reconnect && !state.games.is_running(id))
    {
        for f in &folders {
            let changed = worlds::last_change(&game, f);
            let behind = matches!(
                c.sync_state(id, f, changed),
                WorldSync::Never | WorldSync::Pending
            );
            if behind && let Err(e) = spawn_upload(app, state, id, f).await {
                tracing::warn!(error = %e, "couldn't start a cloud backup");
            }
        }
    }
    Ok(c)
}

/// Space on the Google Drive (bytes): used by everything on it, and its limit.
#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct CloudSpace {
    pub used: u64,
    /// `None`: no limit.
    pub limit: Option<u64>,
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_space(state: State<'_, AppState>) -> CmdResult<CloudSpace> {
    let result = async {
        let token = token(&state).await?;
        let http = state.engine().await.http;
        Drive {
            http: &http,
            ep: &state.cloud.ep,
            token: &token,
        }
        .space()
        .await
    }
    .await;
    match result {
        Ok((used, limit)) => Ok(CloudSpace { used, limit }),
        Err(e) => Err(on_error(&state, e).await.into()),
    }
}

/// A world chosen for the cloud and where its copy stands on this computer.
#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct CloudWorld {
    pub instance_id: String,
    /// `None` when the instance is gone.
    pub instance_name: Option<String>,
    pub folder: String,
    /// The world's name in the game, when it is on this computer.
    pub name: Option<String>,
    pub state: WorldSync,
}

/// Every world chosen for the cloud, in every instance, without asking Google (copies on the
/// Drive come from `cloud_backups`).
#[tauri::command]
#[specta::specta]
pub async fn cloud_overview(state: State<'_, AppState>) -> CmdResult<Vec<CloudWorld>> {
    for id in load(&state).await.every {
        sweep(&state, &id).await;
    }
    let c = load(&state).await;
    let mut out = Vec::new();
    let instances = state.instances.list().await;
    let mut by_instance: std::collections::BTreeMap<&str, Vec<&str>> = Default::default();
    for key in &c.worlds {
        if let Some((id, folder)) = key.split_once('/') {
            by_instance.entry(id).or_default().push(folder);
        }
    }
    for (id, folders) in by_instance {
        let inst = instances.iter().find(|i| i.id == id);
        let game = inst.and_then(|i| state.instances.game_dir_of(i).ok());
        let found = match game.clone() {
            Some(g) => launcher_core::util::blocking(move || Ok(worlds::list_worlds(&g)))
                .await
                .unwrap_or_default(),
            None => Vec::new(),
        };
        for folder in folders {
            let name = found
                .iter()
                .find(|w| w.folder == folder)
                .map(|w| w.name.clone());
            let changed = game.as_deref().and_then(|g| worlds::last_change(g, folder));
            let busy = state.cloud.busy().contains(&cloud::world_key(id, folder));
            out.push(CloudWorld {
                instance_id: id.to_owned(),
                instance_name: inst.map(|i| i.name.clone()),
                folder: folder.to_owned(),
                name,
                state: if busy {
                    WorldSync::Uploading
                } else {
                    c.sync_state(id, folder, changed)
                },
            });
        }
    }
    Ok(out)
}

/// What the game's world list shows: whether the cloud is on, and this instance's chosen worlds.
pub async fn for_game(app: &AppHandle, id: &str) -> Result<serde_json::Value> {
    let state = app.state::<AppState>();
    sweep(&state, id).await;
    let c = load(&state).await;
    let chosen = c.worlds_of(id);
    // Where each chosen world's copy stands, as the launcher shows it.
    let game = state.instances.game_dir(id).ok();
    let mut states = serde_json::Map::new();
    for folder in &chosen {
        let changed = game.as_deref().and_then(|g| worlds::last_change(g, folder));
        let st = if state.cloud.busy().contains(&cloud::world_key(id, folder)) {
            WorldSync::Uploading
        } else {
            c.sync_state(id, folder, changed)
        };
        states.insert(folder.clone(), serde_json::to_value(st).unwrap_or_default());
    }
    Ok(serde_json::json!({
        "available": state.cloud.app.is_some(),
        "connected": c.connected,
        "needsReconnect": c.needs_reconnect,
        "autoUpload": c.auto_upload,
        "every": c.every.contains(id),
        "instance": id,
        "worlds": chosen,
        "states": states,
    }))
}

/// Send a world now. Returns the task id (`None` when it is already on its way).
#[tauri::command]
#[specta::specta]
pub async fn cloud_upload(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    folder: String,
) -> CmdResult<Option<String>> {
    google(&state)?;
    worlds::check_folder(&folder)?;
    Ok(spawn_upload(&app, &state, &id, &folder).await?)
}

async fn spawn_upload(
    app: &AppHandle,
    state: &AppState,
    id: &str,
    folder: &str,
) -> Result<Option<String>> {
    let key = cloud::world_key(id, folder);
    if !state.cloud.busy().insert(key.clone()) {
        return Ok(None);
    }
    let prepared = async {
        let inst = state.instances.get(id).await?;
        let game = state.instances.game_dir(id)?;
        let dir = state.instances.dir(id)?;
        let g = game.clone();
        let f = folder.to_owned();
        let name = launcher_core::util::blocking(move || {
            Ok(worlds::list_worlds(&g)
                .into_iter()
                .find(|w| w.folder == f)
                .map(|w| w.name))
        })
        .await?
        .ok_or_else(|| Error::Invalid(format!("world {folder} not found")))?;
        Ok::<_, Error>((inst, game, dir, name))
    }
    .await;
    let (inst, game, dir, name) = match prepared {
        Ok(p) => p,
        Err(e) => {
            state.cloud.busy().remove(&key);
            return Err(e);
        }
    };
    let handle = app.clone();
    let folder = folder.to_owned();
    let task = state.tasks.spawn(
        app,
        "cloudUpload",
        "tasks.titles.cloudUpload",
        Some(name.clone()),
        Some(id.to_owned()),
        move |ctx| async move {
            let state = handle.state::<AppState>();
            let result = upload(&state, &ctx, &inst, &game, &dir, &folder, &name).await;
            state.cloud.busy().remove(&key);
            match result {
                Ok(()) => Ok(None),
                Err(e) => Err(on_error(&state, e).await),
            }
        },
    );
    Ok(Some(task))
}

async fn upload(
    state: &AppState,
    ctx: &launcher_core::TaskCtx,
    inst: &launcher_core::instances::Instance,
    game: &std::path::Path,
    dir: &std::path::Path,
    folder: &str,
    name: &str,
) -> Result<()> {
    ctx.stage("stage.cloudZip", Some(name.to_owned()));
    let changed = worlds::last_change(game, folder).unwrap_or(0);
    let created = launcher_core::util::now_millis();
    let zip = dir.join(format!(".cloud-{created}.zip"));
    let (g, f, z) = (game.to_owned(), folder.to_owned(), zip.clone());
    launcher_core::util::blocking(move || worlds::zip_world(&g, &f, &z)).await?;
    let sent = async {
        ctx.stage("stage.cloudUpload", Some(name.to_owned()));
        let token = token(state).await?;
        let http = state.engine().await.http;
        let drive = Drive {
            http: &http,
            ep: &state.cloud.ep,
            token: &token,
        };
        let parent = aerion_folder(state, &drive).await?;
        let meta = BackupMeta {
            world: folder.to_owned(),
            world_name: name.to_owned(),
            instance_id: inst.id.clone(),
            instance_name: inst.name.clone(),
            game_version: inst.game_version.clone(),
            created_millis: created,
        };
        drive.upload(&parent, &zip, &meta, ctx).await?;
        // Old copies of this world beyond the limit.
        let keep = load(state).await.keep.max(1) as usize;
        if let Ok(all) = drive.list(&parent).await {
            for old in cloud::over_limit(&all, keep)
                .into_iter()
                .filter(|b| b.instance_id == inst.id && b.world == folder)
            {
                let _ = drive.delete(&old.id).await;
            }
        }
        Ok::<_, Error>(())
    }
    .await;
    let _ = tokio::fs::remove_file(&zip).await;
    sent?;
    let key = cloud::world_key(&inst.id, folder);
    change(state, move |c| {
        c.uploaded.insert(key, changed);
    })
    .await?;
    Ok(())
}

/// Every backup on the Drive, newest first.
#[tauri::command]
#[specta::specta]
pub async fn cloud_backups(state: State<'_, AppState>) -> CmdResult<Vec<CloudBackup>> {
    Ok(list_all(&state).await?)
}

/// Bring a backup back into an instance (the world's current state is backed up first).
/// Returns the task id.
#[tauri::command]
#[specta::specta]
pub async fn cloud_restore(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    backup: CloudBackup,
    as_copy: bool,
) -> CmdResult<String> {
    if state.games.is_running(&id) {
        return Err(Error::AlreadyRunning.into());
    }
    worlds::check_folder(&backup.world)?;
    let key = format!("restore:{}", backup.id);
    if !state.cloud.busy().insert(key.clone()) {
        return Err(ErrorInfo::msg("generic", "already restoring".to_owned()));
    }
    let handle = app.clone();
    let instance = id.clone();
    Ok(state.tasks.spawn(
        &app,
        "cloudRestore",
        "tasks.titles.cloudRestore",
        Some(backup.world_name.clone()),
        Some(id),
        move |ctx| async move {
            let state = handle.state::<AppState>();
            let result = restore(&state, &ctx, &instance, &backup, false, as_copy).await;
            state.cloud.busy().remove(&key);
            match result {
                Ok(world) => Ok(Some(world)),
                Err(e) => Err(on_error(&state, e).await),
            }
        },
    ))
}

async fn restore(
    state: &AppState,
    ctx: &launcher_core::TaskCtx,
    id: &str,
    backup: &CloudBackup,
    in_game: bool,
    as_copy: bool,
) -> Result<String> {
    let (dir, game) = (state.instances.dir(id)?, state.instances.game_dir(id)?);
    worlds::check_folder(&backup.world)?;
    // From a running game only a world it doesn't have, or a copy beside one: nothing there can
    // be in use.
    if in_game && !as_copy && game.join("saves").join(&backup.world).exists() {
        return Err(Error::Invalid(format!("world {} exists", backup.world)));
    }
    let millis = backup.created;
    let path = worlds::backup_path(&dir, &backup.world, millis)?;
    if !path.is_file() {
        ctx.stage("stage.cloudDownload", Some(backup.world_name.clone()));
        let token = token(state).await?;
        let http = state.engine().await.http;
        let drive = Drive {
            http: &http,
            ep: &state.cloud.ep,
            token: &token,
        };
        drive
            .download(&backup.id, backup.size_bytes, &path, ctx)
            .await?;
    }
    if !in_game && state.games.is_running(id) {
        return Err(Error::AlreadyRunning);
    }
    ctx.stage("stage.cloudRestore", Some(backup.world_name.clone()));
    let file = path
        .file_name()
        .and_then(|n| n.to_str())
        .unwrap_or_default()
        .to_owned();
    // A world from another instance never replaces one here that only shares its folder name.
    let exists = game.join("saves").join(&backup.world).exists();
    let copy = as_copy || (backup.instance_id != id && exists);
    if !copy {
        return launcher_core::util::blocking(move || worlds::restore(&dir, &game, &file)).await;
    }
    let label = cloud::copy_label(backup.created);
    launcher_core::util::blocking(move || worlds::restore_copy(&dir, &game, &file, &label)).await
}

#[tauri::command]
#[specta::specta]
pub async fn cloud_delete(state: State<'_, AppState>, backup: String) -> CmdResult<()> {
    let done = async {
        let token = token(&state).await?;
        let http = state.engine().await.http;
        Drive {
            http: &http,
            ep: &state.cloud.ep,
            token: &token,
        }
        .delete(&backup)
        .await
    }
    .await;
    match done {
        Ok(()) => Ok(()),
        Err(e) => Err(on_error(&state, e).await.into()),
    }
}

/// After a game closes: send the chosen worlds of that instance that changed since their
/// last upload.
pub async fn after_game(app: &AppHandle, id: &str) {
    let state = app.state::<AppState>();
    if state.cloud.app.is_none() {
        return;
    }
    let c = load(&state).await;
    if !c.connected || c.needs_reconnect || !c.auto_upload {
        return;
    }
    // Worlds made in this game, when every world of the instance goes up.
    sweep(&state, id).await;
    let c = load(&state).await;
    let Ok(game) = state.instances.game_dir(id) else {
        return;
    };
    for folder in c.worlds_of(id) {
        let changed = worlds::last_change(&game, &folder);
        if matches!(
            c.sync_state(id, &folder, changed),
            WorldSync::Synced | WorldSync::Missing
        ) {
            continue;
        }
        if let Err(e) = spawn_upload(app, &state, id, &folder).await {
            tracing::warn!(error = %e, "couldn't start a cloud backup");
        }
    }
}

async fn list_all(state: &AppState) -> Result<Vec<CloudBackup>> {
    let result = async {
        let token = token(state).await?;
        let http = state.engine().await.http;
        let drive = Drive {
            http: &http,
            ep: &state.cloud.ep,
            token: &token,
        };
        let parent = aerion_folder(state, &drive).await?;
        drive.list(&parent).await
    }
    .await;
    match result {
        Ok(l) => Ok(l),
        Err(e) => Err(on_error(state, e).await),
    }
}

/// For the game's world list: the newest backup of each world of each instance.
pub async fn backups_for_game(app: &AppHandle) -> Result<serde_json::Value> {
    let state = app.state::<AppState>();
    let all = list_all(&state).await?;
    let newest: Vec<&CloudBackup> = {
        let mut seen = HashSet::new();
        all.iter()
            .filter(|b| seen.insert((b.instance_id.clone(), b.world.clone())))
            .collect()
    };
    Ok(serde_json::json!({ "backups": newest }))
}

/// The game's cloud page: this instance's worlds on this computer, how many copies of each are
/// on the Drive and their size, and the Drive's space (`space` is null when it couldn't be read;
/// `copies` too, when the list couldn't).
pub async fn overview_for_game(app: &AppHandle, id: &str) -> Result<serde_json::Value> {
    let state = app.state::<AppState>();
    sweep(&state, id).await;
    let c = load(&state).await;
    let game = state.instances.game_dir(id).ok();
    let local = match game {
        Some(g) => launcher_core::util::blocking(move || Ok(worlds::list_worlds(&g)))
            .await
            .unwrap_or_default(),
        None => Vec::new(),
    };
    let local: Vec<serde_json::Value> = local
        .iter()
        .map(|w| {
            serde_json::json!({
                "folder": w.folder,
                "name": w.name,
                "sizeBytes": w.size_bytes,
                "lastPlayed": w.last_played,
            })
        })
        .collect();
    let mut copies = serde_json::Value::Null;
    let mut space = serde_json::Value::Null;
    if c.connected
        && !c.needs_reconnect
        && let Ok(all) = list_all(&state).await
    {
        let aerion: u64 = all.iter().map(|b| b.size_bytes).sum();
        let mut mine = serde_json::Map::new();
        for b in all.iter().filter(|b| b.instance_id == id) {
            let e = mine
                .entry(b.world.clone())
                .or_insert_with(|| serde_json::json!({"count": 0, "bytes": 0u64}));
            e["count"] = (e["count"].as_u64().unwrap_or(0) + 1).into();
            e["bytes"] = (e["bytes"].as_u64().unwrap_or(0) + b.size_bytes).into();
        }
        copies = serde_json::Value::Object(mine);
        let token = token(&state).await;
        let http = state.engine().await.http;
        if let Ok(token) = token
            && let Ok((used, limit)) = (Drive {
                http: &http,
                ep: &state.cloud.ep,
                token: &token,
            })
            .space()
            .await
        {
            space = serde_json::json!({"used": used, "limit": limit, "aerion": aerion});
        }
    }
    Ok(serde_json::json!({
        "email": c.email,
        "keep": c.keep,
        "every": c.every.contains(id),
        "local": local,
        "copies": copies,
        "space": space,
    }))
}

/// For the game: every copy of one of this instance's worlds, newest first.
pub async fn history_for_game(
    app: &AppHandle,
    id: &str,
    folder: &str,
) -> Result<serde_json::Value> {
    let state = app.state::<AppState>();
    let mine: Vec<CloudBackup> = list_all(&state)
        .await?
        .into_iter()
        .filter(|b| b.instance_id == id && b.world == folder)
        .collect();
    Ok(serde_json::json!({ "backups": mine }))
}

/// A world from the Drive into the running game's instance: one it doesn't have yet, or with
/// `as_copy` any copy beside the world as a new one.
pub async fn restore_in_game(
    app: &AppHandle,
    id: &str,
    backup: &str,
    as_copy: bool,
) -> Result<serde_json::Value> {
    let state = app.state::<AppState>();
    let found = list_all(&state)
        .await?
        .into_iter()
        .find(|b| b.id == backup)
        .ok_or_else(|| Error::Invalid("backup not found".into()))?;
    let key = format!("restore:{}", found.id);
    if !state.cloud.busy().insert(key.clone()) {
        return Err(Error::Invalid("already restoring".into()));
    }
    let done = restore(
        &state,
        &launcher_core::TaskCtx::new(),
        id,
        &found,
        true,
        as_copy,
    )
    .await;
    state.cloud.busy().remove(&key);
    let world = done?;
    Ok(serde_json::json!({ "world": world }))
}

/// Wait (up to half an hour) for uploads to finish, e.g. before the launcher closes itself.
pub async fn wait_idle(state: &AppState) {
    let until = Instant::now() + Duration::from_secs(30 * 60);
    while !state.cloud.busy().is_empty() && Instant::now() < until {
        tokio::time::sleep(Duration::from_millis(500)).await;
    }
}
