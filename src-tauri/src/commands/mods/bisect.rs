//! Finding the broken mod by switching halves off.

use launcher_core::mods::bisect::BisectView;
use tauri::State;

use crate::commands::CmdResult;
use crate::state::AppState;

/// The search for the mod that breaks the game, if one is going on in this instance.
#[tauri::command]
#[specta::specta]
pub async fn bisect_status(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<Option<BisectView>> {
    Ok(state.instances.content(&instance_id)?.bisect_view().await)
}

/// Mods are switched on and off between rounds: never while the game runs.
pub(super) fn not_running(state: &AppState, instance_id: &str) -> CmdResult<()> {
    if state.games.is_running(instance_id) {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub async fn bisect_start(
    state: State<'_, AppState>,
    instance_id: String,
) -> CmdResult<Option<BisectView>> {
    not_running(&state, &instance_id)?;
    let inst = state.instances.get(&instance_id).await?;
    let content = state.instances.content(&instance_id)?;
    content.bisect_start(inst.aerion_mod).await?;
    Ok(content.bisect_view().await)
}

/// `still_broken`: the problem was there in the round just played.
#[tauri::command]
#[specta::specta]
pub async fn bisect_answer(
    state: State<'_, AppState>,
    instance_id: String,
    still_broken: bool,
) -> CmdResult<Option<BisectView>> {
    not_running(&state, &instance_id)?;
    let content = state.instances.content(&instance_id)?;
    content.bisect_answer(still_broken).await?;
    Ok(content.bisect_view().await)
}

/// End the search: every mod back as it was, except `keep_off`.
#[tauri::command]
#[specta::specta]
pub async fn bisect_finish(
    state: State<'_, AppState>,
    instance_id: String,
    keep_off: Vec<String>,
) -> CmdResult<()> {
    not_running(&state, &instance_id)?;
    let off = state
        .instances
        .content(&instance_id)?
        .bisect_finish(&keep_off)
        .await?;
    // The Aerion mod isn't a file: switching it off is the instance's setting.
    if off.iter().any(|f| f == launcher_core::mods::bisect::AERION) {
        state
            .instances
            .modify(&instance_id, |i| i.aerion_mod = false)
            .await?;
    }
    Ok(())
}
