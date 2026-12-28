//! The one place where the launcher's settings change, whoever asks: the window
//! (`change_settings`), a launch, a new instance, the chat. Each names only what it changes;
//! the file, the network client, the chat and the window follow.

use launcher_core::settings::Settings;
use launcher_core::{Engine, ErrorInfo, Result};
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager};
use tauri_specta::Event;

use crate::commands::CmdResult;
use crate::state::AppState;

/// The settings changed without the window asking: what they are now.
#[derive(Debug, Clone, Serialize, Type, Event)]
pub struct SettingsEvent {
    pub settings: Settings,
}

/// Changes the settings and tells the window.
pub async fn change(app: &AppHandle, edit: impl FnOnce(&mut Settings)) -> CmdResult<Settings> {
    let settings = apply(app, |mut s| {
        edit(&mut s);
        Ok(s)
    })
    .await?;
    let _ = SettingsEvent {
        settings: settings.clone(),
    }
    .emit(app);
    Ok(settings)
}

/// Remembers the instance played (or made) last. Never stops what it is part of.
pub async fn remember_instance(app: &AppHandle, id: &str) {
    if let Err(e) = change(app, |s| s.last_instance = Some(id.to_owned())).await {
        tracing::warn!(error = %e.message, "can't remember the last instance");
    }
}

/// Changes the settings for the window, which gets the new ones as the answer: `edit` turns
/// the current settings into the new ones. Changes wait for each other, so none is lost.
pub async fn apply(
    app: &AppHandle,
    edit: impl FnOnce(Settings) -> Result<Settings>,
) -> CmdResult<Settings> {
    let state = app.state::<AppState>();
    let mut current = state.settings.write().await;
    let next = edit(current.clone())?.tidied();
    check(&next)?;
    if next.proxy != current.proxy || next.download_concurrency != current.download_concurrency {
        *state.engine.write().await = Engine::new(state.paths.clone(), &next)?;
    }
    next.save(&state.paths).await?;
    let previous = std::mem::replace(&mut *current, next.clone());
    drop(current);
    if (previous.aerion_server, previous.chat, previous.chat_hidden)
        != (next.aerion_server, next.chat, next.chat_hidden)
    {
        crate::chat::follow(app).await;
    }
    Ok(next)
}

fn check(settings: &Settings) -> CmdResult<()> {
    settings.validate()?;
    if settings
        .max_memory_mb
        .is_some_and(|m| !(512..=262_144).contains(&m))
    {
        return Err(ErrorInfo::msg(
            "settings.memory",
            "memory must be between 512 MB and 256 GB",
        ));
    }
    Ok(())
}
