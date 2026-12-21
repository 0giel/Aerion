//! Brings the window back when its page stops answering. The page says "alive" every 2 s
//! (`ui_heartbeat`, with where it is and its last few steps); when a shown page stays silent for
//! 12 s, its web process is ended and the page loaded again, and the log says what came before.
//! A hidden or minimised page is never judged: browsers slow its timers on purpose.
//!
//! On Linux it also keeps the web process from running out of open files (see [`files`]): when it
//! holds many, it is restarted quietly while the window isn't in use, or loudly just before the
//! limit, which would freeze the window.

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
            #[cfg(target_os = "linux")]
            if files::check(&w) {
                with(|b| b.last = None);
                was_shown = false;
                reload(&w);
                continue;
            }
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

/// The web process's open files. WebKitGTK 2.52 drawing on the GPU with NVIDIA's driver leaks a
/// sync file per frame it draws (about 100 a second while pages change, none while nothing
/// moves); at the process's limit the window stops drawing. Counted every 2 s; ending the web
/// process frees them all.
#[cfg(target_os = "linux")]
mod files {
    use std::fs;
    use std::sync::Mutex;
    use std::time::{Duration, Instant};

    /// Above this many, the page is restarted at the next moment the window isn't in use.
    const QUIET_AT: usize = 4096;
    /// The quiet restart waits this long after the last one (the page is still loading).
    const SETTLE: Duration = Duration::from_secs(30);

    struct Seen {
        pid: Option<u32>,
        since: Option<Instant>,
    }
    static SEEN: Mutex<Seen> = Mutex::new(Seen {
        pid: None,
        since: None,
    });

    fn quiet_at() -> usize {
        #[cfg(debug_assertions)]
        if let Some(n) = std::env::var("AERION_DEV_WEB_FILES")
            .ok()
            .and_then(|v| v.parse().ok())
        {
            return n;
        }
        QUIET_AT
    }

    /// The soft limit the web process inherited from the launcher.
    fn limit() -> usize {
        let mut lim = libc::rlimit {
            rlim_cur: 0,
            rlim_max: 0,
        };
        // SAFETY: plain libc call on a local struct.
        if unsafe { libc::getrlimit(libc::RLIMIT_NOFILE, &mut lim) } != 0 {
            return 1024;
        }
        usize::try_from(lim.rlim_cur).unwrap_or(usize::MAX)
    }

    /// The launcher's own WebKit web process (a child named so in its command line).
    fn web_process() -> Option<u32> {
        let me = std::process::id();
        for e in fs::read_dir("/proc").ok()?.flatten() {
            let Some(pid) = e.file_name().to_str().and_then(|n| n.parse::<u32>().ok()) else {
                continue;
            };
            let Ok(stat) = fs::read_to_string(format!("/proc/{pid}/stat")) else {
                continue;
            };
            // "pid (name) state ppid …"; the name may hold spaces or brackets.
            let ppid = stat
                .rsplit_once(')')
                .and_then(|(_, rest)| rest.split_whitespace().nth(1))
                .and_then(|p| p.parse::<u32>().ok());
            if ppid != Some(me) {
                continue;
            }
            let cmd = fs::read(format!("/proc/{pid}/cmdline")).unwrap_or_default();
            if cmd
                .split(|b| *b == 0)
                .next()
                .is_some_and(|a| a.ends_with(b"WebKitWebProcess"))
            {
                return Some(pid);
            }
        }
        None
    }

    fn count(pid: u32) -> Option<usize> {
        Some(fs::read_dir(format!("/proc/{pid}/fd")).ok()?.count())
    }

    /// Whether to restart the page now: many files and the window not in use, or close to the limit.
    pub fn check(w: &tauri::WebviewWindow) -> bool {
        let mut seen = SEEN.lock().unwrap_or_else(|e| e.into_inner());
        let pid = match seen
            .pid
            .filter(|p| fs::metadata(format!("/proc/{p}")).is_ok())
        {
            Some(p) => p,
            None => match web_process() {
                Some(p) => {
                    seen.pid = Some(p);
                    seen.since = Some(Instant::now());
                    p
                }
                None => return false,
            },
        };
        let Some(open) = count(pid) else {
            seen.pid = None;
            return false;
        };
        let limit = limit();
        let age = seen.since.map_or(Duration::MAX, |t| t.elapsed());
        // Near the limit it can't wait for a quiet moment, but a page that fills it while loading
        // is not restarted over and over (the silence check still catches a stuck one).
        let near = open >= limit / 4 * 3 && age >= Duration::from_secs(10);
        let settled = age >= SETTLE;
        let idle = !w.is_focused().unwrap_or(false)
            || !w.is_visible().unwrap_or(true)
            || w.is_minimized().unwrap_or(false);
        if !(near || (settled && open >= quiet_at() && idle)) {
            return false;
        }
        if near {
            tracing::warn!(
                open,
                limit,
                "the window's web process is close to its open files limit; restarting it"
            );
        } else {
            tracing::info!(
                open,
                "the window's web process holds many open files; restarting it while the window is idle"
            );
        }
        seen.pid = None;
        true
    }
}
