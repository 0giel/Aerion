//! Modpacks, the CurseForge key, and moving an instance to a newer game version.

use launcher_core::ErrorInfo;
use launcher_core::accounts::SecretStore;
use launcher_core::instances::ModpackInfo;
use launcher_core::loaders::LoaderKind;
use launcher_core::modpacks::{self, ImportResult};
use launcher_core::mods::content::{ContentRef, UpdateInfo, UpgradePlan};
use launcher_core::mods::curseforge::CurseForge;
use launcher_core::mods::model::*;
use launcher_core::mods::modrinth::Modrinth;
use launcher_core::mods::select::best_version;
use launcher_core::net::download::{DownloadItem, VerifyMode};
use launcher_core::util::fs::safe_file_name;
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager, State};

use crate::commands::CmdResult;
use crate::state::{AppState, CF_KEY_ENTRY};

/// Install a modpack from Modrinth or CurseForge as a new instance.
#[tauri::command]
#[specta::specta]
pub async fn install_modpack(
    app: AppHandle,
    state: State<'_, AppState>,
    provider: Provider,
    project_id: String,
    version_id: Option<String>,
    title: Option<String>,
) -> CmdResult<String> {
    let app2 = app.clone();
    Ok(state.tasks.spawn(
        &app,
        "modpack",
        "task.modpack",
        title.clone(),
        None,
        move |ctx| async move {
            let state = app2.state::<AppState>();
            let engine = state.engine().await;
            let modrinth: Modrinth = state.modrinth().await;
            let cf: CurseForge = state.curseforge().await;
            ctx.stage("stage.resolve", None);
            let versions = match (&version_id, provider) {
                (Some(v), Provider::Modrinth) => {
                    modrinth.versions_by_id(std::slice::from_ref(v)).await?
                }
                (Some(v), Provider::Curseforge) => {
                    cf.versions_by_id(std::slice::from_ref(v)).await?
                }
                (None, Provider::Modrinth) => modrinth.versions(&project_id, None, &[]).await?,
                (None, Provider::Curseforge) => cf.versions(&project_id, None, &[]).await?,
            };
            let version = match &version_id {
                Some(_) => versions.first(),
                None => best_version(&versions, "", &[]),
            }
            .cloned()
            .ok_or_else(|| launcher_core::Error::NoCompatibleFile {
                project: project_id.clone(),
                game_version: "-".into(),
                loader: "-".into(),
            })?;
            let file = version
                .primary_file()
                .cloned()
                .ok_or_else(|| launcher_core::Error::Invalid("pack has no file".into()))?;
            let Some(url) = file.url.clone() else {
                return Err(launcher_core::Error::DistributionDisabled {
                    project: title.clone().unwrap_or_default(),
                    file_name: file.filename.clone(),
                    url: version.page_url.clone().unwrap_or_default(),
                });
            };
            safe_file_name(&file.filename)?;
            let dest = engine.paths.temp_dir().join(&file.filename);
            let hash = file.hash();
            ctx.stage("stage.download", Some(file.filename.clone()));
            engine
                .downloader
                .run(
                    vec![
                        DownloadItem::new(url, &dest)
                            .hash(hash)
                            .size(Some(file.size)),
                    ],
                    VerifyMode::Full,
                    &ctx,
                )
                .await?;
            let origin = ModpackInfo {
                provider: match provider {
                    Provider::Modrinth => "modrinth".into(),
                    Provider::Curseforge => "curseforge".into(),
                },
                project_id: Some(project_id.clone()),
                version_id: Some(version.id.clone()),
                name: title.clone().unwrap_or_else(|| version.name.clone()),
                version_name: Some(version.version_number.clone()),
            };
            let result = match provider {
                Provider::Modrinth => ImportResult {
                    instance: modpacks::mrpack::import(
                        &engine,
                        &state.instances,
                        &modrinth,
                        &dest,
                        Some(origin),
                        &ctx,
                    )
                    .await?,
                    manual_downloads: vec![],
                },
                Provider::Curseforge => {
                    modpacks::curseforge::import(
                        &engine,
                        &state.instances,
                        &cf,
                        &modrinth,
                        &dest,
                        Some(origin),
                        &ctx,
                    )
                    .await?
                }
            };
            let _ = tokio::fs::remove_file(&dest).await;
            Ok(serde_json::to_string(&result).ok())
        },
    ))
}

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct CurseForgeStatus {
    pub configured: bool,
    /// The key comes from `CURSEFORGE_API_KEY` and cannot be changed in the UI.
    pub from_env: bool,
}

#[tauri::command]
#[specta::specta]
pub async fn curseforge_status(state: State<'_, AppState>) -> CmdResult<CurseForgeStatus> {
    Ok(CurseForgeStatus {
        configured: state.cf_key.read().await.is_some(),
        from_env: state.cf_key_from_env,
    })
}

/// Validate and store (or remove) the user's CurseForge API key in the OS keyring.
#[tauri::command]
#[specta::specta]
pub async fn set_curseforge_key(
    state: State<'_, AppState>,
    key: Option<String>,
) -> CmdResult<CurseForgeStatus> {
    if state.cf_key_from_env {
        return Err(ErrorInfo::msg(
            "curseforge.fromEnv",
            "the key is set by CURSEFORGE_API_KEY",
        ));
    }
    let key = key.map(|k| k.trim().to_owned()).filter(|k| !k.is_empty());
    let store = state.keyring.clone();
    match &key {
        Some(k) => {
            let engine = state.engine().await;
            CurseForge::new(engine.http.clone(), Some(k.clone()))
                .test_key()
                .await
                .map_err(|e| {
                    let mut info = e.info();
                    if matches!(
                        e,
                        launcher_core::Error::Http {
                            status: 401 | 403,
                            ..
                        }
                    ) {
                        info.code = "curseforge.invalidKey".into();
                    }
                    info
                })?;
            let k = k.clone();
            tokio::task::spawn_blocking(move || store.set(CF_KEY_ENTRY, &k))
                .await
                .map_err(|e| ErrorInfo::msg("generic", e.to_string()))??;
        }
        None => {
            tokio::task::spawn_blocking(move || store.delete(CF_KEY_ENTRY))
                .await
                .map_err(|e| ErrorInfo::msg("generic", e.to_string()))??;
        }
    }
    *state.cf_key.write().await = key.clone();
    Ok(CurseForgeStatus {
        configured: key.is_some(),
        from_env: false,
    })
}

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct UpgradeCheck {
    pub plan: UpgradePlan,
    /// The instance's mod loader exists for the target version (always true for vanilla).
    pub loader_available: bool,
}

/// What moving an instance to `target` would do to its mods.
#[tauri::command]
#[specta::specta]
pub async fn instance_upgrade_plan(
    state: State<'_, AppState>,
    instance_id: String,
    target: String,
) -> CmdResult<UpgradeCheck> {
    let inst = state.instances.get(&instance_id).await?;
    let content = state.instances.content(&instance_id)?;
    let cf = state.curseforge().await;
    let plan = content
        .upgrade_plan(&state.modrinth().await, Some(&cf), &target, inst.loader)
        .await?;
    let loader_available = inst.loader == LoaderKind::Vanilla
        || !launcher_core::loaders::versions(&state.engine().await, inst.loader, &target)
            .await
            .unwrap_or_default()
            .is_empty();
    Ok(UpgradeCheck {
        plan,
        loader_available,
    })
}

/// Move an instance (or a copy named `copy_name`) to another Minecraft version: back up worlds,
/// update mods, disable the chosen unavailable ones, switch version (latest loader for it).
/// The task result is the upgraded instance's id.
#[tauri::command]
#[specta::specta]
pub async fn upgrade_instance(
    app: AppHandle,
    state: State<'_, AppState>,
    instance_id: String,
    target: String,
    updates: Vec<UpdateInfo>,
    disable: Vec<ContentRef>,
    copy_name: Option<String>,
) -> CmdResult<String> {
    if state.games.is_running(&instance_id) {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    let inst = state.instances.get(&instance_id).await?;
    let app2 = app.clone();
    Ok(state.tasks.spawn(
        &app,
        "upgrade",
        "task.upgrade",
        Some(format!("{} → {target}", inst.name)),
        Some(instance_id.clone()),
        move |ctx| async move {
            let state = app2.state::<AppState>();
            let id = match copy_name {
                Some(name) => {
                    ctx.stage("stage.copyInstance", None);
                    state
                        .instances
                        .clone_instance(&instance_id, &name)
                        .await?
                        .id
                }
                None => instance_id,
            };
            ctx.stage("stage.worldBackup", None);
            state.instances.backup_worlds(&id).await?;
            let content = state.instances.content(&id)?;
            // The last moment to cancel: new mods with the old game version wouldn't start.
            ctx.check()?;
            if !updates.is_empty() {
                let engine = state.engine().await;
                content
                    .apply_updates(&engine.downloader, &updates, &ctx)
                    .await?;
            }
            for c in &disable {
                content.set_enabled(c.kind, &c.file_name, false).await?;
            }
            let t = target.clone();
            state
                .instances
                .modify(&id, move |i| {
                    i.game_version = t;
                    i.loader_version = None;
                    i.version_id = None;
                })
                .await?;
            Ok(serde_json::to_string(&id).ok())
        },
    ))
}
