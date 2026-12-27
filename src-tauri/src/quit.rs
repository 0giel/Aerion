//! Closing the launcher: from its window, from the tray, or after a game ("Close the launcher").
//! Every way puts a downloaded update in place, and none cuts off work in progress (a world on
//! its way to Google Drive, a mod being installed) without asking.

use std::sync::Mutex;
use std::time::{Duration, Instant};

use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager};
use tauri_specta::Event;

use crate::state::AppState;

/// Closing was asked for while tasks run: the window asks the player and answers with
/// [`answer_quit`].
#[derive(Debug, Clone, Serialize, Type, Event)]
#[serde(rename_all = "camelCase")]
pub struct QuitAskedEvent {
    pub tasks: u32,
}

/// When the player was asked, while they haven't answered.
static ASKED: Mutex<Option<Instant>> = Mutex::new(None);

fn asked() -> std::sync::MutexGuard<'static, Option<Instant>> {
    ASKED.lock().unwrap_or_else(|e| e.into_inner())
}

/// How long cancelled tasks get to clean up after themselves.
const CLEAN_UP: Duration = Duration::from_secs(3);

/// Whether the launcher may close now. With tasks running the player is asked first, and
/// `false` comes back; closing again without answering means yes (the window may be stuck).
pub fn may_close(app: &AppHandle) -> bool {
    let tasks = app.state::<AppState>().tasks.running();
    if tasks == 0 {
        return true;
    }
    let mut asked = asked();
    match *asked {
        // A double click isn't an answer.
        Some(at) if at.elapsed() > Duration::from_secs(1) => return true,
        Some(_) => return false,
        None => *asked = Some(Instant::now()),
    }
    drop(asked);
    crate::show_main(app);
    let _ = QuitAskedEvent { tasks }.emit(app);
    tauri::async_runtime::spawn(close_when_done(app.clone()));
    false
}

/// While the question is open: once the tasks are through, nothing stands in the way of closing.
async fn close_when_done(app: AppHandle) {
    while asked().is_some() {
        if app.state::<AppState>().tasks.running() == 0 {
            return now(&app);
        }
        tokio::time::sleep(Duration::from_millis(300)).await;
    }
}

/// "Quit" in the tray menu.
pub fn from_tray(app: &AppHandle) {
    if may_close(app) {
        now(app);
    }
}

/// Closes the launcher by itself after a game: once nothing runs any more (half an hour at
/// most), and not when the player started another game meanwhile.
pub async fn when_idle(app: &AppHandle) {
    let state = app.state::<AppState>();
    let until = Instant::now() + Duration::from_secs(30 * 60);
    while (state.tasks.running() > 0 || !state.cloud.busy().is_empty()) && Instant::now() < until {
        tokio::time::sleep(Duration::from_millis(500)).await;
    }
    if state.games.running().is_empty() {
        now(app);
    }
}

/// Closes the launcher at once.
pub fn now(app: &AppHandle) {
    crate::commands::updates::install_on_exit(app);
    app.exit(0);
}

/// The player's answer to [`QuitAskedEvent`]: close (what runs is cancelled) or stay.
#[tauri::command]
#[specta::specta]
pub async fn answer_quit(app: AppHandle, close: bool) {
    *asked() = None;
    if !close {
        return;
    }
    let state = app.state::<AppState>();
    state.tasks.cancel_all();
    let until = Instant::now() + CLEAN_UP;
    while state.tasks.running() > 0 && Instant::now() < until {
        tokio::time::sleep(Duration::from_millis(100)).await;
    }
    now(&app);
}
