//! When the launcher shares the game's badge choice and fetches everyone else's
//! ([`launcher_core::aerion_mod::badge_choice`], [`launcher_core::aerion_mod::badges`]): before a
//! launch (the list, in the launch itself), every few minutes while a game with the Aerion mod
//! runs, when it ends, and when the choice changes in the launcher.

use std::time::Duration;

use tauri::{AppHandle, Manager};
use tokio_util::sync::CancellationToken;

use crate::state::AppState;

const EVERY: Duration = Duration::from_secs(3 * 60);

/// Shares this computer's choice, then writes the newest choices of everyone for the mod.
/// `false` when the choice couldn't be sent (the server or Mojang didn't answer). With the
/// Aerion server switch off only the badge list is refreshed and nothing is sent.
pub async fn now(state: &AppState) -> bool {
    let engine = state.engine().await;
    let (on, client_id) = {
        let s = state.settings.read().await;
        (s.aerion_server, s.effective_client_id())
    };
    if !on {
        launcher_core::aerion_mod::badges::refresh(&engine, false).await;
        return false;
    }
    let sent = launcher_core::aerion_mod::badge_choice::share(
        &engine,
        &state.accounts,
        &state.endpoints,
        client_id.as_deref(),
    )
    .await;
    launcher_core::aerion_mod::badges::refresh(&engine, true).await;
    sent
}

/// Runs [`now`] every few minutes until `ended`, and once more after it.
pub fn while_playing(app: AppHandle, ended: CancellationToken) {
    tauri::async_runtime::spawn(async move {
        loop {
            let done = tokio::select! {
                _ = ended.cancelled() => true,
                _ = tokio::time::sleep(EVERY) => false,
            };
            now(&app.state::<AppState>()).await;
            if done {
                break;
            }
        }
    });
}
