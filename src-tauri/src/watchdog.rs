//! Brings the window back when its page stops answering. The page says "alive" every 2 s
//! (`ui_heartbeat`, with where it is and its last few steps); when a shown page stays silent for
//! 12 s, its web process is ended and the page loaded again, and the log says what came before.
//! A hidden or minimised page is never judged: browsers slow its timers on purpose.

use std::sync::Mutex;
use std::time::{Duration, Instant};

use tauri::{AppHandle, Manager};

use crate::commands::CmdResult;

const SILENCE: Duration = Duration::from_secs(12);
/// More reloads than this within the window are logged as an error (the page keeps hanging).
const RETRY_WINDOW: Duration = Duration::from_secs(600);
const REPEATED: usize = 2;

#[derive(Default)]
struct Beat {
    /// The last word from a shown page; `None` until it speaks (loading, hidden, just reloaded).
    last: Option<Instant>,
    page: String,
    trail: Vec<String>,
    /// What to tell the page after a reload, taken once by `ui_recovered`.
    recovered: Option<String>,
    reloads: Vec<Instant>,
}

static BEAT: Mutex<Option<Beat>> = Mutex::new(None);

fn with<T>(f: impl FnOnce(&mut Beat) -> T) -> T {
    let mut guard = BEAT.lock().unwrap_or_else(|e| e.into_inner());
    f(guard.get_or_insert_with(Beat::default))
}

/// The page is alive. `visible` false (minimised, another workspace…) stops the judging until it
/// is shown again.
#[tauri::command]
#[specta::specta]
pub fn ui_heartbeat(page: String, visible: bool, trail: Vec<String>) -> CmdResult<()> {
    with(|b| {
        b.last = visible.then(Instant::now);
        b.page = page;
        b.trail = trail;
    });
    Ok(())
}

/// After a reload: what the page was doing when it stopped answering (once).
#[tauri::command]
#[specta::specta]
pub fn ui_recovered() -> CmdResult<Option<String>> {
    Ok(with(|b| b.recovered.take()))
}

pub fn start(app: AppHandle) {
    tauri::async_runtime::spawn(async move {
        let mut was_shown = false;
        loop {
            tokio::time::sleep(Duration::from_secs(2)).await;
            let Some(w) = app.get_webview_window("main") else {
                continue;
            };
            let shown = w.is_visible().unwrap_or(false) && !w.is_minimized().unwrap_or(false);
            if !shown || !was_shown {
                // Hidden, or just shown again: the page gets a fresh start to speak.
                was_shown = shown;
                with(|b| b.last = None);
                continue;
            }
            let Some(silent) = with(|b| b.last.map(|t| t.elapsed())) else {
                continue;
            };
            if silent < SILENCE {
                continue;
            }
            let (page, trail, again) = with(|b| {
                b.last = None;
                b.reloads.retain(|t| t.elapsed() < RETRY_WINDOW);
                b.reloads.push(Instant::now());
                b.recovered = Some(b.page.clone());
                (
                    b.page.clone(),
                    b.trail.join(" | "),
                    b.reloads.len() > REPEATED,
                )
            });
            let secs = silent.as_secs();
            if again {
                // A stuck window is no use either way: reload, but say loudly that it keeps hanging.
                tracing::error!(secs, %page, %trail, "the window stopped answering again; reloading it");
            } else {
                tracing::warn!(secs, %page, %trail, "the window stopped answering; reloading it");
            }
            reload(&w);
        }
    });
}

/// End the stuck web process and load the page again (a plain reload would wait on the very
/// process that is stuck).
fn reload(w: &tauri::WebviewWindow) {
    #[cfg(target_os = "linux")]
    let _ = w.with_webview(|wv| {
        use webkit2gtk::WebViewExt;
        let view = wv.inner();
        view.terminate_web_process();
        view.reload();
    });
    #[cfg(not(target_os = "linux"))]
    let _ = w.reload();
}
