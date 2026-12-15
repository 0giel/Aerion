use launcher_core::error::AuthError;
use launcher_core::game::logs::LogLine;
use launcher_core::instances::launch::{Join, plan};
use launcher_core::net::download::VerifyMode;
use tauri::{AppHandle, Manager, State};

use super::CmdResult;
use crate::games::{self, RunningGame};
use crate::state::AppState;

/// Launch an instance with the given (or selected) account. Returns the preparation task id;
/// the game itself is reported through `GameStateEvent` / `GameLogEvent`.
#[tauri::command]
#[specta::specta]
pub async fn launch_instance(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    account_id: Option<String>,
) -> CmdResult<String> {
    start_launch(&app, &state, id, account_id, None).await
}

/// Whether a running instance's mods were changed since it started (they need a restart).
#[tauri::command]
#[specta::specta]
pub async fn mods_changed_while_running(state: State<'_, AppState>, id: String) -> CmdResult<bool> {
    // Changes made in the game's own menu wait for it to close.
    Ok(state.games.mods_changed(&id)
        || (state.games.is_running(&id)
            && !state.instances.content(&id)?.pending().await.is_empty()))
}

/// Restart a running instance and come back where the player was (the world or the server):
/// the Aerion mod notes the place and closes the game the normal way, saving the world, then
/// the game starts again straight into it (Quick Play). A game that doesn't answer (no Aerion
/// mod, a frozen game) is left as it is.
#[tauri::command]
#[specta::specta]
pub async fn restart_instance(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
) -> CmdResult<String> {
    if state.games.is_running(&id) {
        launcher_core::aerion_mod::request_restart(&state.paths, &id)?;
        // The mod looks once a second; saving a big world can take a while.
        let mut waited = 0;
        while state.games.is_running(&id) && waited < 600 {
            tokio::time::sleep(std::time::Duration::from_millis(100)).await;
            waited += 1;
        }
        if state.games.is_running(&id) {
            launcher_core::aerion_mod::cancel_restart(&state.paths, &id);
            return Err(launcher_core::Error::RestartUnanswered.into());
        }
    }
    let join = launcher_core::aerion_mod::take_rejoin(&state.paths, &id);
    start_launch(&app, &state, id, None, join).await
}

/// Launch an instance straight into a multiplayer server (Quick Play).
#[tauri::command]
#[specta::specta]
pub async fn join_server(
    app: AppHandle,
    state: State<'_, AppState>,
    id: String,
    address: String,
) -> CmdResult<String> {
    launcher_core::net::mcping::parse_address(&address)?;
    start_launch(&app, &state, id, None, Some(Join::Server(address))).await
}

pub async fn start_launch(
    app: &AppHandle,
    state: &AppState,
    id: String,
    account_id: Option<String>,
    join: Option<Join>,
) -> CmdResult<String> {
    if state.games.is_running(&id) || state.tasks.running_for(&id, "launch") {
        return Err(launcher_core::Error::AlreadyRunning.into());
    }
    let inst = state.instances.get(&id).await?;
    let paths = state.paths.clone();
    let _ = tokio::task::spawn_blocking(move || crate::state::install_bundled_mod(&paths)).await;
    {
        let mut s = state.settings.write().await;
        s.last_instance = Some(id.clone());
        s.save(&state.paths).await?;
    }
    let app2 = app.clone();
    Ok(state.tasks.spawn(
        app,
        "launch",
        "task.launch",
        Some(inst.name.clone()),
        Some(id.clone()),
        move |ctx| async move {
            let state = app2.state::<AppState>();
            let settings = state.settings.read().await.clone();
            let engine = state.engine().await;
            let account = match account_id {
                Some(a) => a,
                None => state
                    .accounts
                    .state()
                    .await
                    .selected
                    .ok_or(AuthError::NoAccount)?,
            };
            crate::game_mods::apply_waiting(&app2, &id, &ctx).await;
            ctx.stage("stage.account", None);
            let (_, auth) = state
                .accounts
                .launch_auth(
                    &account,
                    &engine.http,
                    &state.endpoints,
                    settings.effective_client_id().as_deref(),
                )
                .await?;
            let plan = plan(
                &engine,
                &settings,
                &state.instances,
                &id,
                auth,
                VerifyMode::Fast,
                join,
                &ctx,
            )
            .await?;
            ctx.check()?;
            let after = plan.instance.after_launch.unwrap_or(settings.after_launch);
            games::start(app2.clone(), plan, after);
            Ok(None)
        },
    ))
}

#[tauri::command]
#[specta::specta]
pub async fn stop_instance(state: State<'_, AppState>, id: String) -> CmdResult<bool> {
    Ok(state.games.stop(&id))
}

#[tauri::command]
#[specta::specta]
pub async fn running_games(state: State<'_, AppState>) -> CmdResult<Vec<RunningGame>> {
    Ok(state.games.running())
}

#[tauri::command]
#[specta::specta]
pub async fn game_logs(state: State<'_, AppState>, id: String) -> CmdResult<Vec<LogLine>> {
    Ok(state.games.logs(&id))
}

#[tauri::command]
#[specta::specta]
pub async fn clear_game_logs(state: State<'_, AppState>, id: String) -> CmdResult<()> {
    state.games.clear_logs(&id);
    Ok(())
}
