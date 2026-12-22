//! An instance's content: plan and install (also several instances at once), list, switch on/off, remove, identify, add files.

use std::collections::HashSet;
use std::path::PathBuf;

use launcher_core::mods::boost::BoostResult;
use launcher_core::mods::content::ContentEntry;
use launcher_core::mods::model::*;
use launcher_core::mods::resolve::{InstallPlan, Target, plan};
use launcher_core::mods::select::loaders_for;
use launcher_core::util::fs::safe_file_name;
use specta::Type;
use tauri::{AppHandle, Manager, State};

use crate::commands::CmdResult;
use crate::state::AppState;

pub(crate) async fn make_plan(
    state: &AppState,
    instance_id: &str,
    provider: Provider,
    project_id: &str,
    version_id: Option<&str>,
    kind: ContentKind,
    already: &HashSet<(Provider, String)>,
) -> launcher_core::Result<InstallPlan> {
    let inst = state.instances.get(instance_id).await?;
    let loaders = loaders_for(kind, inst.loader, &inst.game_version);
    let target = Target {
        game_version: &inst.game_version,
        loaders: &loaders,
    };
    let content = state.instances.content(instance_id)?;
    let mut installed = content.installed_projects().await;
    installed.extend(already.iter().cloned());
    match provider {
        Provider::Modrinth => {
            plan(
                &state.modrinth().await,
                project_id,
                version_id,
                &target,
                &installed,
            )
            .await
        }
        Provider::Curseforge => {
            plan(
                &state.curseforge().await,
                project_id,
                version_id,
                &target,
                &installed,
            )
            .await
        }
    }
}

/// One piece of content from an instance code: the exact version to install.
#[derive(Debug, Clone, serde::Deserialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct SharedContent {
    pub provider: Provider,
    pub project_id: String,
    pub version_id: String,
    pub kind: ContentKind,
    pub title: String,
}

/// Install the content an instance code lists (a friend's mods, resource packs and shaders at
/// their versions, with what they require) as one task. A piece that can't be found or doesn't
/// fit is skipped, not an error; the result lists what was added and what wasn't.
#[tauri::command]
#[specta::specta]
pub async fn install_shared_content(
    app: AppHandle,
    state: State<'_, AppState>,
    instance_id: String,
    items: Vec<SharedContent>,
) -> CmdResult<String> {
    if items.len() > 500 {
        return Err(launcher_core::Error::Invalid("too many items in the code".into()).into());
    }
    let inst = state.instances.get(&instance_id).await?;
    let app2 = app.clone();
    let iid = instance_id.clone();
    Ok(state.tasks.spawn(
        &app,
        "shared",
        "task.shared",
        Some(inst.name.clone()),
        Some(instance_id),
        move |ctx| async move {
            let state = app2.state::<AppState>();
            ctx.stage("stage.resolve", None);
            let mut result = BoostResult::default();
            let mut planned: HashSet<(Provider, String)> = HashSet::new();
            // One install per provider and kind (a plan holds one of each).
            let mut groups: Vec<((Provider, ContentKind), InstallPlan)> = Vec::new();
            // What the code lists is installed at its own version, never as someone's dependency
            // at another one: while planning one item, the others count as already there.
            let listed: HashSet<(Provider, String)> = items
                .iter()
                .map(|i| (i.provider, i.project_id.clone()))
                .collect();
            for item in items {
                let me = (item.provider, item.project_id.clone());
                if planned.contains(&me) {
                    continue;
                }
                let mut already: HashSet<(Provider, String)> = listed.union(&planned).cloned().collect();
                already.remove(&me);
                match make_plan(&state, &iid, item.provider, &item.project_id, Some(&item.version_id), item.kind, &already).await {
                    Ok(plan) => {
                        let at = match groups.iter().position(|(k, _)| *k == (item.provider, item.kind)) {
                            Some(i) => i,
                            None => {
                                groups.push(((item.provider, item.kind), InstallPlan::default()));
                                groups.len() - 1
                            }
                        };
                        for f in plan.install {
                            if planned.insert((item.provider, f.project_id.clone())) {
                                groups[at].1.install.push(f);
                            }
                        }
                        result.added.push(item.title);
                    }
                    Err(e) => {
                        tracing::info!(item = %item.title, error = %e, "shared content not available");
                        result.unavailable.push(item.title);
                    }
                }
            }
            let content = state.instances.content(&iid)?;
            let engine = state.engine().await;
            for ((provider, kind), mut plan) in groups {
                if plan.install.is_empty() {
                    continue;
                }
                plan.provider = Some(provider);
                content.install(&engine.downloader, &plan, kind, &ctx).await?;
            }
            Ok(serde_json::to_string(&result).ok())
        },
    ))
}

/// What will be installed: the best compatible file plus required dependencies; optional
/// dependencies, conflicts and files needing a manual download are listed separately.
#[tauri::command]
#[specta::specta]
pub async fn plan_content_install(
    state: State<'_, AppState>,
    instance_id: String,
    provider: Provider,
    project_id: String,
    version_id: Option<String>,
    kind: ContentKind,
) -> CmdResult<InstallPlan> {
    Ok(make_plan(
        &state,
        &instance_id,
        provider,
        &project_id,
        version_id.as_deref(),
        kind,
        &HashSet::new(),
    )
    .await?)
}

#[tauri::command]
#[specta::specta]
#[allow(clippy::too_many_arguments)]
pub async fn install_content(
    app: AppHandle,
    state: State<'_, AppState>,
    instance_id: String,
    provider: Provider,
    project_id: String,
    version_id: Option<String>,
    kind: ContentKind,
    optional: Vec<String>,
    title: Option<String>,
) -> CmdResult<String> {
    let app2 = app.clone();
    let iid = instance_id.clone();
    Ok(state.tasks.spawn(
        &app,
        "install",
        "task.install",
        title,
        Some(instance_id),
        move |ctx| async move {
            let state = app2.state::<AppState>();
            ctx.stage("stage.resolve", None);
            let mut main = make_plan(
                &state,
                &iid,
                provider,
                &project_id,
                version_id.as_deref(),
                kind,
                &HashSet::new(),
            )
            .await?;
            let mut planned: HashSet<(Provider, String)> = main
                .install
                .iter()
                .map(|f| (provider, f.project_id.clone()))
                .collect();
            for opt in optional {
                if let Ok(extra) = make_plan(
                    &state,
                    &iid,
                    provider,
                    &opt,
                    None,
                    ContentKind::Mod,
                    &planned,
                )
                .await
                {
                    for f in extra.install {
                        if planned.insert((provider, f.project_id.clone())) {
                            main.install.push(f);
                        }
                    }
                }
            }
            let content = state.instances.content(&iid)?;
            let engine = state.engine().await;
            let installed = content
                .install(&engine.downloader, &main, kind, &ctx)
                .await?;
            Ok(serde_json::to_string(&installed.len()).ok())
        },
    ))
}

#[tauri::command]
#[specta::specta]
pub async fn list_content(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<Vec<ContentEntry>> {
    Ok(state.instances.content(&instance_id)?.scan().await?)
}

#[tauri::command]
#[specta::specta]
pub async fn set_content_enabled(
    state: State<'_, AppState>,
    instance_id: String,
    kind: ContentKind,
    file_name: String,
    enabled: bool,
) -> CmdResult<()> {
    Ok(state
        .instances
        .content(&instance_id)?
        .set_enabled(kind, &file_name, enabled)
        .await?)
}

#[tauri::command]
#[specta::specta]
pub async fn remove_content(
    state: State<'_, AppState>,
    instance_id: String,
    kind: ContentKind,
    file_name: String,
) -> CmdResult<()> {
    Ok(state
        .instances
        .content(&instance_id)?
        .remove(kind, &file_name)
        .await?)
}

/// Recognise manually added files by hash (Modrinth) or fingerprint (CurseForge).
#[tauri::command]
#[specta::specta]
pub async fn identify_content(state: State<'_, AppState>, instance_id: String) -> CmdResult<u32> {
    let content = state.instances.content(&instance_id)?;
    let cf = state.curseforge().await;
    let n = content.identify(&state.modrinth().await, Some(&cf)).await?;
    Ok(n as u32)
}

/// Problems in the instance's mods folder (wrong loader, duplicates, missing dependencies,
/// conflicts, other game versions), read from the jars themselves.
#[tauri::command]
#[specta::specta]
pub async fn check_mod_health(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<Vec<launcher_core::mods::health::ModIssue>> {
    let inst = state.instances.get(&instance_id).await?;
    let mods = state.instances.game_dir(&instance_id)?.join("mods");
    Ok(launcher_core::util::blocking(move || {
        Ok(launcher_core::mods::health::check(
            &mods,
            &inst.game_version,
            inst.loader,
        ))
    })
    .await?)
}

/// Copy local files (drag & drop) into the instance.
#[tauri::command]
#[specta::specta]
pub async fn add_content_files(
    state: State<'_, AppState>,
    instance_id: String,
    kind: ContentKind,
    paths: Vec<String>,
) -> CmdResult<u32> {
    let content = state.instances.content(&instance_id)?;
    let dir = content.folder(kind);
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| launcher_core::Error::io(&dir, e))?;
    let mut n = 0;
    for p in paths {
        let src = PathBuf::from(&p);
        let Some(name) = src.file_name().map(|n| n.to_string_lossy().into_owned()) else {
            continue;
        };
        safe_file_name(&name)?;
        // `Mod.JAR` from Windows is a jar too.
        let lower = name.to_ascii_lowercase();
        let ext_ok = match kind {
            ContentKind::Mod => lower.ends_with(".jar"),
            _ => lower.ends_with(".zip"),
        };
        if !ext_ok || !src.is_file() {
            continue;
        }
        tokio::fs::copy(&src, dir.join(&name))
            .await
            .map_err(|e| launcher_core::Error::io(&src, e))?;
        n += 1;
    }
    let cf = state.curseforge().await;
    content.identify(&state.modrinth().await, Some(&cf)).await?;
    Ok(n)
}
