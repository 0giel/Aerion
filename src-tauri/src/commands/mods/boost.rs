//! The performance pack: what is in it, what an instance has, installing it.

use std::collections::HashSet;

use launcher_core::mods::boost::{self, BoostItem, BoostResult, Recorded};
use launcher_core::mods::model::*;
use launcher_core::mods::resolve::InstallPlan;
use tauri::{AppHandle, Manager, State};

use crate::commands::CmdResult;
use crate::state::AppState;

use super::*;

/// The names of the performance pack's mods, for the switch in "New instance".
#[tauri::command]
#[specta::specta]
pub fn boost_pack() -> Vec<String> {
    boost::PACK.iter().map(|m| m.title.to_owned()).collect()
}

/// The performance pack against an instance: each mod and whether it is already there; `None`
/// when the pack isn't offered for the instance's loader.
#[tauri::command]
#[specta::specta]
pub async fn boost_status(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<Option<Vec<BoostItem>>> {
    let inst = state.instances.get(&instance_id).await?;
    if !boost::supports(inst.loader) {
        return Ok(None);
    }
    let mods = state.instances.game_dir_of(&inst)?.join("mods");
    let recorded = recorded_modrinth_projects(&state, &instance_id).await?;
    Ok(Some(
        launcher_core::util::blocking(move || Ok(boost::status(&mods, &recorded))).await?,
    ))
}

/// The Modrinth projects the launcher itself installed into the instance (see [`Recorded`]).
async fn recorded_modrinth_projects(
    state: &AppState,
    instance_id: &str,
) -> launcher_core::Result<Recorded> {
    Ok(state
        .instances
        .content(instance_id)?
        .entries()
        .await
        .into_iter()
        .filter(|e| e.provider == Some(Provider::Modrinth))
        .filter_map(|e| Some((e.project_id?, e.enabled && !e.pinned)))
        .collect())
}

/// What to download for one mod of the pack, with the mod it runs on when that needs an update.
async fn plan_item(
    state: &AppState,
    instance_id: &str,
    item: &BoostItem,
    planned: &HashSet<(Provider, String)>,
) -> launcher_core::Result<InstallPlan> {
    let mut out = InstallPlan::default();
    for id in item.renew.iter().chain([&item.project_id]) {
        let plan = make_plan(
            state,
            instance_id,
            Provider::Modrinth,
            id,
            None,
            ContentKind::Mod,
            planned,
        )
        .await?;
        out.install.extend(plan.install);
    }
    Ok(out)
}

/// Install the missing mods of the performance pack (with what they require) as one task. A mod
/// without a release for this version is skipped, not an error; the task's result lists what was
/// added, what was already there and what isn't available.
#[tauri::command]
#[specta::specta]
pub async fn install_boost_pack(
    app: AppHandle,
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<String> {
    let inst = state.instances.get(&instance_id).await?;
    if !boost::supports(inst.loader) {
        return Err(
            launcher_core::Error::Invalid("pack not offered for this loader".into()).into(),
        );
    }
    let app2 = app.clone();
    let iid = instance_id.clone();
    Ok(state.tasks.spawn(
        &app,
        "boost",
        "task.boost",
        Some(inst.name.clone()),
        Some(instance_id),
        move |ctx| async move {
            let state = app2.state::<AppState>();
            ctx.stage("stage.resolve", None);
            let mods = state.instances.game_dir_of(&inst)?.join("mods");
            let recorded = recorded_modrinth_projects(&state, &iid).await?;
            let items =
                launcher_core::util::blocking(move || Ok(boost::status(&mods, &recorded))).await?;
            let mut result = BoostResult::default();
            let mut all = InstallPlan::default();
            let mut planned: HashSet<(Provider, String)> = HashSet::new();
            for item in items {
                if item.present {
                    result.present.push(item.title);
                    continue;
                }
                match plan_item(&state, &iid, &item, &planned).await {
                    Ok(plan) if !plan.install.is_empty() => {
                        for f in plan.install {
                            if planned.insert((Provider::Modrinth, f.project_id.clone())) {
                                all.install.push(f);
                            }
                        }
                        result.added.push(item.title);
                    }
                    Ok(_) => result.present.push(item.title),
                    Err(e) => {
                        tracing::info!(mod = %item.title, error = %e, "pack mod not available");
                        result.unavailable.push(item.title);
                    }
                }
            }
            if !all.install.is_empty() {
                all.provider = Some(Provider::Modrinth);
                let content = state.instances.content(&iid)?;
                let engine = state.engine().await;
                content
                    .install(&engine.downloader, &all, ContentKind::Mod, &ctx)
                    .await?;
            }
            Ok(serde_json::to_string(&result).ok())
        },
    ))
}
