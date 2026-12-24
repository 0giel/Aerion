//! The badge shown next to the player's name, for the Accounts page: which badges the accounts
//! here have, the choice (the same one as in the game) and "delete my data" on the Aerion server.

use launcher_core::accounts::AccountKind;
use launcher_core::aerion_mod::{badge_choice, badges, hud};
use serde::Serialize;
use specta::Type;
use tauri::State;

use super::CmdResult;
use crate::state::AppState;

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct AccountBadges {
    pub account_id: String,
    pub username: String,
    /// Badge ids as in the list, first = the default one.
    pub badges: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct MyBadges {
    /// `auto` (the list's first), `none` (hidden) or a badge id.
    pub pick: String,
    /// Microsoft accounts on this computer that have a badge; empty = nothing to show.
    pub accounts: Vec<AccountBadges>,
}

#[tauri::command]
#[specta::specta]
pub async fn my_badges(state: State<'_, AppState>) -> CmdResult<MyBadges> {
    let engine = state.engine().await;
    let owners = badges::owners(&engine).await.unwrap_or_default();
    let accounts = state
        .accounts
        .state()
        .await
        .accounts
        .into_iter()
        .filter(|a| a.kind == AccountKind::Microsoft)
        .filter_map(|a| {
            let owned = owners.get(&a.id)?.clone();
            Some(AccountBadges {
                account_id: a.id,
                username: a.username,
                badges: owned,
            })
        })
        .collect();
    let cfg = hud::load(&state.paths).await;
    let pick = cfg
        .features
        .badges
        .options
        .get("mine")
        .cloned()
        .unwrap_or_else(|| "auto".into());
    Ok(MyBadges { pick, accounts })
}

/// Saves the choice where the game keeps it and shares it. `false`: saved here, but the server
/// didn't take it yet (tried again while playing).
#[tauri::command]
#[specta::specta]
pub async fn set_my_badge(state: State<'_, AppState>, pick: String) -> CmdResult<bool> {
    let ok = pick == "auto"
        || pick == badges::HIDDEN
        || ((1..=24).contains(&pick.len()) && pick.chars().all(|c| c.is_ascii_alphanumeric()));
    if !ok {
        return Err(launcher_core::Error::Invalid(format!("badge {pick}")).into());
    }
    let mut cfg = hud::load(&state.paths).await;
    cfg.features.badges.options.insert("mine".into(), pick);
    hud::save(&state.paths, &cfg).await?;
    Ok(crate::badge_sync::now(&state).await)
}

/// Removes everything the Aerion server keeps about this account.
#[tauri::command]
#[specta::specta]
pub async fn delete_my_server_data(
    state: State<'_, AppState>,
    account_id: String,
) -> CmdResult<()> {
    let engine = state.engine().await;
    let client_id = state.settings.read().await.effective_client_id();
    badge_choice::delete_my_data(
        &engine,
        &state.accounts,
        &state.endpoints,
        client_id.as_deref(),
        &account_id,
    )
    .await?;
    Ok(())
}
