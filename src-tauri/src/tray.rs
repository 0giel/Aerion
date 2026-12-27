//! The tray icon and its menu: show the window, play the last instance, stop a running game,
//! show its logs, quit. The menu is rebuilt when a game starts or stops and when the UI sends
//! its texts (the UI knows the language; Rust doesn't).

use std::sync::Mutex;

use serde::{Deserialize, Serialize};
use specta::Type;
use tauri::menu::{Menu, MenuItem, PredefinedMenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Manager};
use tauri_specta::Event;

use crate::commands::CmdResult;
use crate::state::AppState;

const ID: &str = "main";

/// Menu texts from the UI. `{name}` is replaced by the instance's name.
#[derive(Debug, Clone, Deserialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct TrayLabels {
    pub play: String,
    pub stop: String,
    pub logs: String,
    pub quit: String,
}

impl Default for TrayLabels {
    fn default() -> Self {
        Self {
            play: "Play: {name}".into(),
            stop: "Stop: {name}".into(),
            logs: "Show logs".into(),
            quit: "Zakończ / Quit".into(),
        }
    }
}

static LABELS: Mutex<Option<TrayLabels>> = Mutex::new(None);

/// The tray asks the UI to open a page (the logs of a game).
#[derive(Debug, Clone, Serialize, Type, Event)]
#[serde(rename_all = "camelCase")]
pub struct TrayOpenEvent {
    pub page: String,
    pub instance_id: String,
}

#[tauri::command]
#[specta::specta]
pub async fn set_tray_labels(app: AppHandle, labels: TrayLabels) -> CmdResult<()> {
    *LABELS.lock().unwrap_or_else(|e| e.into_inner()) = Some(labels);
    refresh(&app);
    Ok(())
}

pub fn setup(app: &tauri::App) -> tauri::Result<()> {
    let quit = MenuItem::with_id(app, "quit", TrayLabels::default().quit, true, None::<&str>)?;
    let show = MenuItem::with_id(app, "show", "Aerion", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&show, &quit])?;
    let mut tray = TrayIconBuilder::with_id(ID)
        .tooltip("Aerion")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| on_menu(app, event.id().as_ref()))
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                crate::show_main(tray.app_handle());
            }
        });
    if let Some(icon) = app.default_window_icon() {
        tray = tray.icon(icon.clone());
    }
    tray.build(app)?;
    refresh(app.handle());
    Ok(())
}

fn on_menu(app: &AppHandle, id: &str) {
    match id.split_once(':') {
        Some(("play", inst)) => {
            let (app, inst) = (app.clone(), inst.to_owned());
            tauri::async_runtime::spawn(async move {
                let state = app.state::<AppState>();
                if let Err(e) =
                    crate::commands::launch::start_launch(&app, &state, inst, None, None).await
                {
                    tracing::warn!(error = %e.message, "launch from the tray failed");
                    crate::show_main(&app);
                }
            });
        }
        Some(("stop", inst)) => {
            app.state::<AppState>().games.stop(inst);
        }
        Some(("logs", inst)) => {
            crate::show_main(app);
            let _ = TrayOpenEvent {
                page: "console".into(),
                instance_id: inst.to_owned(),
            }
            .emit(app);
        }
        _ if id == "show" => crate::show_main(app),
        _ if id == "quit" => crate::quit::from_tray(app),
        _ => {}
    }
}

/// Long instance names would make a very wide menu.
fn short(name: &str) -> String {
    const MAX: usize = 32;
    if name.chars().count() <= MAX {
        name.to_owned()
    } else {
        format!("{}…", name.chars().take(MAX - 1).collect::<String>())
    }
}

/// Rebuild the menu for the games running now and the last played instance.
pub fn refresh(app: &AppHandle) {
    let app = app.clone();
    tauri::async_runtime::spawn(async move {
        if app.tray_by_id(ID).is_none() {
            return;
        }
        let state = app.state::<AppState>();
        let running = state.games.running();
        // Sorted by last played, newest first.
        let last = state
            .instances
            .list()
            .await
            .into_iter()
            .find(|i| i.last_played.is_some());
        let labels = LABELS
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .clone()
            .unwrap_or_default();
        if let Err(e) = rebuild(&app, &labels, &running, last.as_ref()) {
            tracing::debug!(error = %e, "tray menu");
        }
    });
}

fn rebuild(
    app: &AppHandle,
    labels: &TrayLabels,
    running: &[crate::games::RunningGame],
    last: Option<&launcher_core::instances::Instance>,
) -> tauri::Result<()> {
    let named = |template: &str, name: &str| template.replace("{name}", &short(name));
    let mut items: Vec<Box<dyn tauri::menu::IsMenuItem<tauri::Wry>>> = Vec::new();
    items.push(Box::new(MenuItem::with_id(
        app,
        "show",
        "Aerion",
        true,
        None::<&str>,
    )?));
    items.push(Box::new(PredefinedMenuItem::separator(app)?));
    if let Some(i) = last.filter(|i| !running.iter().any(|g| g.instance_id == i.id)) {
        let id = format!("play:{}", i.id);
        items.push(Box::new(MenuItem::with_id(
            app,
            id,
            named(&labels.play, &i.name),
            true,
            None::<&str>,
        )?));
    }
    for g in running {
        let id = format!("stop:{}", g.instance_id);
        items.push(Box::new(MenuItem::with_id(
            app,
            id,
            named(&labels.stop, &g.name),
            true,
            None::<&str>,
        )?));
    }
    // Logs of the running game, else of the last one played.
    if let Some(id) = running
        .last()
        .map(|g| &g.instance_id)
        .or(last.map(|i| &i.id))
    {
        let id = format!("logs:{id}");
        items.push(Box::new(MenuItem::with_id(
            app,
            id,
            &labels.logs,
            true,
            None::<&str>,
        )?));
    }
    items.push(Box::new(PredefinedMenuItem::separator(app)?));
    items.push(Box::new(MenuItem::with_id(
        app,
        "quit",
        &labels.quit,
        true,
        None::<&str>,
    )?));
    let refs: Vec<&dyn tauri::menu::IsMenuItem<tauri::Wry>> =
        items.iter().map(|b| b.as_ref()).collect();
    let menu = Menu::with_items(app, &refs)?;
    if let Some(tray) = app.tray_by_id(ID) {
        tray.set_menu(Some(menu))?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::short;

    #[test]
    fn long_names_are_shortened() {
        assert_eq!(short("Aerion 26.4"), "Aerion 26.4");
        let s = short(&"ą".repeat(50));
        assert_eq!(s.chars().count(), 32);
        assert!(s.ends_with('…'));
    }
}
