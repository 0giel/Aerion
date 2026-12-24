//! Running game processes: log buffering/batching, crash analysis, play time.

use std::collections::{HashMap, VecDeque};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant, SystemTime};

use launcher_core::aerion_mod::handover::{self, Progress};

use launcher_core::game::crash::{CrashInfo, analyze};
use launcher_core::game::launch::run;
use launcher_core::game::logs::{LogLevel, LogLine};
use launcher_core::instances::launch::LaunchPlan;
use launcher_core::settings::AfterLaunch;
use serde::Serialize;
use specta::Type;
use tauri::{AppHandle, Manager};
use tauri_specta::Event;
use tokio_util::sync::CancellationToken;

use crate::state::AppState;

const MAX_LINES: usize = 20_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub enum GameState {
    Running,
    Exited,
}

#[derive(Debug, Clone, Serialize, Type, Event)]
#[serde(rename_all = "camelCase")]
pub struct GameStateEvent {
    pub instance_id: String,
    pub state: GameState,
    pub exit_code: Option<i32>,
    pub crash: Option<CrashInfo>,
    pub play_secs: f64,
}

#[derive(Debug, Clone, Serialize, Type, Event)]
#[serde(rename_all = "camelCase")]
pub struct GameLogEvent {
    pub instance_id: String,
    pub lines: Vec<LogLine>,
}

#[derive(Debug, Clone, Serialize, Type)]
#[serde(rename_all = "camelCase")]
pub struct RunningGame {
    pub instance_id: String,
    pub name: String,
    pub started_at: f64,
    pub java: String,
    pub command: String,
}

struct Session {
    /// Tells two games of one instance apart while one replaces the other.
    serial: u64,
    info: RunningGame,
    /// Process id once started, and the memory it may use (for the performance page).
    pid: Option<u32>,
    max_memory_mb: u32,
    stop: CancellationToken,
    logs: VecDeque<LogLine>,
    /// The game's folder and the mods it started with, to tell when they were changed since.
    game_dir: std::path::PathBuf,
    mods: Vec<String>,
    /// Cancelled when this game has ended.
    ended: CancellationToken,
    /// Cancelled when its requests about mods are no longer answered.
    serving: CancellationToken,
    share_back: bool,
    /// Servers joined and single-player worlds started (unix seconds), for the play history.
    marks: Vec<(i64, launcher_core::history::Mark)>,
    /// The game this one replaces (see `aerion_mod::handover`): it waits in a menu until this
    /// one is ready, and takes its place back if this one ends before that.
    older: Option<Box<Session>>,
    ready: bool,
}

impl Session {
    fn push_log(&mut self, line: LogLine) {
        if self.logs.len() >= MAX_LINES {
            self.logs.pop_front();
        }
        self.logs.push_back(line);
    }
}

/// What the end of a game means for its instance.
enum Ended {
    /// Nothing of the instance runs any more.
    Last(Box<Session>),
    /// Another game of the instance has taken its place.
    Replaced,
    /// It was to replace a game that still runs: that one is back, this one is here.
    Failed(Box<Session>),
}

/// What [`GameRegistry::step`] did for a game that replaces another.
enum Step {
    Waiting,
    /// The old game was told to close; its stop switch, should it not.
    Ready(CancellationToken),
    /// Over: one of the two has ended.
    Over,
}

/// The mod jars a game loads (switched-off ones end in `.disabled`), sorted.
fn mod_jars(game_dir: &std::path::Path) -> Vec<String> {
    let mut out: Vec<String> = std::fs::read_dir(game_dir.join("mods"))
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| e.file_name().into_string().ok())
        .filter(|n| n.to_ascii_lowercase().ends_with(".jar"))
        .collect();
    out.sort();
    out
}

#[derive(Clone, Default)]
pub struct GameRegistry {
    inner: Arc<Mutex<HashMap<String, Session>>>,
    /// Logs of the last finished run per instance, so the console survives the exit.
    last: Arc<Mutex<HashMap<String, VecDeque<LogLine>>>>,
    serials: Arc<AtomicU64>,
}

/// The session with this serial number, be it the instance's current one or the one it replaces.
fn find<'a>(
    map: &'a mut HashMap<String, Session>,
    id: &str,
    serial: u64,
) -> Option<&'a mut Session> {
    let s = map.get_mut(id)?;
    if s.serial == serial {
        return Some(s);
    }
    s.older.as_deref_mut().filter(|o| o.serial == serial)
}

impl GameRegistry {
    fn lock(&self) -> std::sync::MutexGuard<'_, HashMap<String, Session>> {
        self.inner.lock().unwrap_or_else(|e| e.into_inner())
    }

    pub fn is_running(&self, id: &str) -> bool {
        self.lock().contains_key(id)
    }

    /// Whether a running game's mods were added, removed or switched since it started.
    pub fn mods_changed(&self, id: &str) -> bool {
        let Some((dir, mods)) = self
            .lock()
            .get(id)
            .map(|s| (s.game_dir.clone(), s.mods.clone()))
        else {
            return false;
        };
        mod_jars(&dir) != mods
    }

    /// The mod jars a running game started with: it keeps them open.
    pub fn loaded_mods(&self, id: &str) -> std::collections::HashSet<String> {
        self.lock()
            .get(id)
            .map(|s| s.mods.iter().cloned().collect())
            .unwrap_or_default()
    }

    pub fn running(&self) -> Vec<RunningGame> {
        self.lock().values().map(|s| s.info.clone()).collect()
    }

    /// Running games with a known process: `(instance id, pid, max memory MB)`.
    pub fn processes(&self) -> Vec<(String, u32, u32)> {
        self.lock()
            .iter()
            .filter_map(|(id, s)| s.pid.map(|p| (id.clone(), p, s.max_memory_mb)))
            .collect()
    }

    pub fn stop(&self, id: &str) -> bool {
        self.lock()
            .get(id)
            .map(|s| {
                s.stop.cancel();
                if let Some(o) = &s.older {
                    o.stop.cancel();
                }
            })
            .is_some()
    }

    /// The running game's serial number, its memory limit and whether it gives its settings
    /// back to the shared ones. `None` also while it is still replacing another one.
    pub fn replaceable(&self, id: &str) -> Option<(u64, u32, bool)> {
        self.lock()
            .get(id)
            .filter(|s| s.older.is_none())
            .map(|s| (s.serial, s.max_memory_mb, s.share_back))
    }

    /// Until when the running game's requests are to be answered.
    fn serving(&self, id: &str) -> Option<CancellationToken> {
        self.lock().get(id).map(|s| s.serving.clone())
    }

    pub fn is_current(&self, id: &str, serial: u64) -> bool {
        self.lock().get(id).is_some_and(|s| s.serial == serial)
    }

    /// Put a new game in the instance's place; one that still runs waits behind it.
    fn begin(&self, id: &str, mut session: Session) {
        let mut map = self.lock();
        if let Some(old) = map.remove(id) {
            old.serving.cancel();
            session.older = Some(Box::new(old));
        }
        map.insert(id.to_owned(), session);
    }

    fn end(&self, id: &str, serial: u64) -> Ended {
        let mut map = self.lock();
        let Some(mut gone) = map.remove(id) else {
            // The one that took its place has ended already.
            return Ended::Replaced;
        };
        if gone.serial != serial {
            if gone.older.as_ref().is_some_and(|o| o.serial == serial) {
                gone.older = None;
            }
            map.insert(id.to_owned(), gone);
            return Ended::Replaced;
        }
        let back = gone.older.take().filter(|_| !gone.ready);
        match back {
            Some(mut old) => {
                // The console goes on with one log that says what went wrong.
                for l in &gone.logs {
                    old.push_log(l.clone());
                }
                old.serving = old.ended.child_token();
                map.insert(id.to_owned(), *old);
                Ended::Failed(Box::new(gone))
            }
            None => Ended::Last(Box::new(gone)),
        }
    }

    /// Tell the waiting game how the one that replaces it is doing. Written under the lock, so
    /// nothing is said after that one has ended.
    fn step(&self, id: &str, serial: u64, ready: bool, tell: impl FnOnce(&Progress)) -> Step {
        let mut map = self.lock();
        let Some(s) = map.get_mut(id).filter(|s| s.serial == serial && !s.ready) else {
            return Step::Over;
        };
        let Some(old) = &s.older else {
            return Step::Over;
        };
        if !ready {
            tell(&Progress::Loading {
                time: launcher_core::util::now_millis(),
            });
            return Step::Waiting;
        }
        let stop = old.stop.clone();
        s.ready = true;
        tell(&Progress::Ready);
        Step::Ready(stop)
    }

    /// Whether Fabric gave up on the mods: it then shows a window of its own and the game
    /// doesn't end until the player closes it.
    fn refused_mods(&self, id: &str, serial: u64) -> bool {
        find(&mut self.lock(), id, serial).is_some_and(|s| {
            s.logs.iter().rev().take(400).any(|l| {
                l.text.contains("Incompatible mods found")
                    || l.text
                        .contains("net.fabricmc.loader.impl.FormattedException")
            })
        })
    }

    pub fn logs(&self, id: &str) -> Vec<LogLine> {
        if let Some(s) = self.lock().get(id) {
            return s.logs.iter().cloned().collect();
        }
        self.last
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .get(id)
            .map(|l| l.iter().cloned().collect())
            .unwrap_or_default()
    }

    pub fn clear_logs(&self, id: &str) {
        if let Some(s) = self.lock().get_mut(id) {
            s.logs.clear();
        }
        self.last
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .remove(id);
    }
}

fn launcher_line(text: String) -> LogLine {
    LogLine {
        time: crate::tasks::now_ms(),
        level: LogLevel::Raw,
        thread: Some("Aerion".into()),
        logger: None,
        text,
    }
}

async fn keep_summary(
    state: &AppState,
    finished: launcher_core::sessions::Finished,
    samples: &[launcher_core::sessions::Sample],
) {
    if let Err(e) = launcher_core::sessions::keep_summary(&state.paths, finished, samples).await {
        tracing::warn!(error = %e, "couldn't keep the game's performance summary");
    }
}

/// How long a game may take to load before the one it replaces gives up on it.
const LOAD_LIMIT: Duration = Duration::from_secs(15 * 60);
/// How long a loaded game may stay out of the world it was to enter (a question on the way
/// there) before the old one closes anyway.
const ENTER_LIMIT: Duration = Duration::from_secs(30);

/// Watch a game that replaces another: tell the old one when to close, and stop the new one
/// when it can't start.
async fn watch_replacement(
    app: AppHandle,
    id: String,
    serial: u64,
    enters: bool,
    stop: CancellationToken,
) {
    let state = app.state::<AppState>();
    let (games, paths) = (state.games.clone(), state.paths.clone());
    let begun = Instant::now();
    let mut started: Option<Instant> = None;
    loop {
        tokio::time::sleep(Duration::from_millis(500)).await;
        let status = launcher_core::aerion_mod::read_status(&paths, &id);
        if status.as_ref().is_some_and(|s| s.started) {
            started.get_or_insert_with(Instant::now);
        }
        let inside = status.is_some_and(|s| s.in_world == Some(true));
        let ready = started.is_some_and(|t| !enters || inside || t.elapsed() > ENTER_LIMIT);
        let step = games.step(&id, serial, ready, |p| {
            if let Err(e) = handover::tell(&paths, &id, p) {
                tracing::warn!(error = %e, "couldn't tell the waiting game");
            }
        });
        match step {
            Step::Over => return,
            Step::Waiting => {}
            Step::Ready(old) => {
                tracing::info!(secs = begun.elapsed().as_secs(), "the new game is ready");
                // Closing takes a second or two; one that hangs must not stay for good.
                tokio::time::sleep(Duration::from_secs(30)).await;
                old.cancel();
                return;
            }
        }
        if started.is_none() && (games.refused_mods(&id, serial) || begun.elapsed() > LOAD_LIMIT) {
            // The rest of the log first: it names the mod. Not longer, or Fabric's own window shows.
            tokio::time::sleep(Duration::from_millis(250)).await;
            stop.cancel();
            return;
        }
    }
}

/// The running game's menu asks about its mods in this folder.
fn answer_requests(app: &AppHandle, id: &str, until: CancellationToken) {
    let talk = launcher_core::aerion_mod::game_mods::dir(&app.state::<AppState>().paths, id);
    match launcher_core::aerion_mod::game_mods::reset(&talk) {
        Ok(()) => {
            // The emptied folder gets the chat's state at once (the menu shows Friends from it).
            crate::game_chat::signal(app);
            tauri::async_runtime::spawn(crate::game_mods::serve(app.clone(), id.to_owned(), until));
        }
        Err(e) => tracing::warn!(error = %e, "the game's menu can't manage mods"),
    }
}

/// Start the game described by `plan` and supervise it until it exits. One of the same instance
/// that still runs is replaced: it closes once this one is ready (and, when this one `enters` a
/// world or a server, in there).
pub fn start(app: AppHandle, plan: LaunchPlan, after_launch: AfterLaunch, enters: bool) {
    let state = app.state::<AppState>();
    let id = plan.instance.id.clone();
    let stop = CancellationToken::new();
    let serial = state.games.serials.fetch_add(1, Ordering::Relaxed);
    let replaces = state.games.is_running(&id);
    let ended = CancellationToken::new();
    let serving = ended.child_token();
    launcher_core::aerion_mod::take_relaunch(&state.paths, &id);
    let header = vec![
        launcher_line(format!(
            "Aerion {} — {} ({})",
            env!("CARGO_PKG_VERSION"),
            plan.instance.name,
            plan.prepared.version.id
        )),
        launcher_line(format!(
            "Java {} ({}) — {}",
            plan.java.version,
            plan.java.arch,
            plan.java.path.display()
        )),
        launcher_line(format!("Memory: {} MB", plan.max_memory_mb)),
    ];
    let info = RunningGame {
        instance_id: id.clone(),
        name: plan.instance.name.clone(),
        started_at: crate::tasks::now_ms(),
        java: plan.java.path.display().to_string(),
        command: plan.spec.redacted(),
    };
    state.games.begin(
        &id,
        Session {
            serial,
            info,
            pid: None,
            max_memory_mb: plan.max_memory_mb,
            stop: stop.clone(),
            logs: header.clone().into(),
            mods: mod_jars(&plan.game_dir),
            game_dir: plan.game_dir.clone(),
            ended: ended.clone(),
            serving: serving.clone(),
            share_back: plan.share_back,
            marks: Vec::new(),
            older: None,
            ready: false,
        },
    );
    if replaces {
        tauri::async_runtime::spawn(watch_replacement(
            app.clone(),
            id.clone(),
            serial,
            enters,
            stop.clone(),
        ));
    }
    let _ = GameLogEvent {
        instance_id: id.clone(),
        lines: header,
    }
    .emit(&app);
    let _ = GameStateEvent {
        instance_id: id.clone(),
        state: GameState::Running,
        exit_code: None,
        crash: None,
        play_secs: 0.0,
    }
    .emit(&app);
    crate::tray::refresh(&app);

    // A game that replaces another leaves the launcher's window as the player has it.
    if let Some(w) = app.get_webview_window("main").filter(|_| !replaces) {
        match after_launch {
            AfterLaunch::Minimize => {
                let _ = w.minimize();
            }
            // "Close" hides now and quits when the game exits cleanly, so play time and
            // crash analysis still work.
            AfterLaunch::Hide | AfterLaunch::Close => {
                let _ = w.hide();
            }
            AfterLaunch::Keep => {}
        }
    }

    let (tx, mut rx) = tokio::sync::mpsc::unbounded_channel::<LogLine>();
    let registry = state.games.clone();
    let app_logs = app.clone();
    let log_id = id.clone();
    // Batch log lines (~16 events/s at most) and keep a ring buffer for the console.
    let pump = tauri::async_runtime::spawn(async move {
        let mut batch: Vec<LogLine> = Vec::new();
        let mut tick = tokio::time::interval(Duration::from_millis(60));
        loop {
            tokio::select! {
                line = rx.recv() => match line {
                    Some(l) => {
                        // What a replaced game still says stays out of the new one's console.
                        let current = {
                            let mut map = registry.lock();
                            if let Some(s) = find(&mut map, &log_id, serial) {
                                if let Some(m) = launcher_core::history::mark(&l.text) {
                                    s.marks.push((launcher_core::util::now_secs(), m));
                                }
                                s.push_log(l.clone());
                            }
                            map.get(&log_id).is_some_and(|s| s.serial == serial)
                        };
                        if current {
                            batch.push(l);
                        }
                    }
                    None => break,
                },
                _ = tick.tick() => {
                    if !batch.is_empty() {
                        let _ = GameLogEvent { instance_id: log_id.clone(), lines: std::mem::take(&mut batch) }.emit(&app_logs);
                    }
                }
            }
        }
        if !batch.is_empty() {
            let _ = GameLogEvent {
                instance_id: log_id.clone(),
                lines: batch,
            }
            .emit(&app_logs);
        }
    });

    let quit_after = after_launch == AfterLaunch::Close;
    let pid_registry = state.games.clone();
    let shares_options = plan.share_back;
    tauri::async_runtime::spawn(async move {
        let started = SystemTime::now();
        let game_dir = plan.game_dir.clone();
        let max_mb = plan.max_memory_mb;
        let pid_id = id.clone();
        // FPS and memory while it runs, for the summary on the performance page.
        let (pid_tx, pid_rx) = tokio::sync::watch::channel(None);
        let recorder = tauri::async_runtime::spawn(launcher_core::sessions::record(
            app.state::<AppState>().paths.clone(),
            id.clone(),
            pid_rx,
            ended.clone(),
        ));
        answer_requests(&app, &id, serving);
        if plan.instance.aerion_mod {
            crate::badge_sync::while_playing(app.clone(), ended.clone());
        }
        let (name, loader) = (plan.instance.name.clone(), plan.instance.loader);
        let result = run(plan.spec, tx, stop, move |pid| {
            let _ = pid_tx.send(pid);
            if let Some(s) = find(&mut pid_registry.lock(), &pid_id, serial) {
                s.pid = pid;
            }
        })
        .await;
        ended.cancel();
        let samples = recorder.await.unwrap_or_default();
        let _ = pump.await;
        let state = app.state::<AppState>();
        let tail_of = |s: &Session| -> Vec<String> {
            let skip = s.logs.len().saturating_sub(400);
            s.logs.iter().skip(skip).map(|l| l.text.clone()).collect()
        };
        let (code, killed, secs) = match &result {
            Ok(exit) => (exit.code, exit.killed, exit.duration_secs),
            Err(e) => {
                tracing::error!(error = %e, "game failed to start");
                (None, false, 0)
            }
        };
        let finished = launcher_core::sessions::Finished {
            instance_id: id.clone(),
            instance_name: name,
            game_dir: game_dir.clone(),
            loader,
            play_secs: secs,
            max_memory_mb: max_mb,
        };
        let started_secs = launcher_core::util::unix_secs(started);
        let session = match state.games.end(&id, serial) {
            Ended::Last(s) => s,
            Ended::Replaced => {
                // The instance goes on in the game that took its place: only what was played.
                let _ = state.instances.record_play(&id, started_secs, secs).await;
                record_history(&state, &id, started_secs, secs, Vec::new()).await;
                keep_summary(&state, finished, &samples).await;
                return;
            }
            Ended::Failed(s) => {
                let crash = analyze(code, &tail_of(&s), &game_dir, started, max_mb);
                tracing::warn!(?code, crash = ?crash.as_ref().map(|c| &c.kind), "the new game didn't start, the old one stays");
                // The old game asks about its mods again before it hears the news.
                if let Some(until) = state.games.serving(&id) {
                    answer_requests(&app, &id, until);
                }
                let news = Progress::Failed {
                    closed: crash.is_none(),
                    name: crash.and_then(|c| c.mod_name.or_else(|| c.params.get("mod").cloned())),
                };
                if let Err(e) = handover::tell(&state.paths, &id, &news) {
                    tracing::warn!(error = %e, "couldn't tell the waiting game");
                }
                return;
            }
        };
        let tail = tail_of(&session);
        if shares_options {
            // Whatever the player changed in this game becomes the shared settings.
            let (dir, shared) = (game_dir.clone(), state.paths.shared_options_dir());
            let pushed = tokio::task::spawn_blocking(move || {
                launcher_core::instances::options::push_shared(&dir, &shared)
            })
            .await;
            if !matches!(pushed, Ok(Ok(_))) {
                tracing::warn!("couldn't keep this game's settings as the shared ones");
            }
        }
        let crash = if killed {
            None
        } else {
            analyze(code, &tail, &game_dir, started, max_mb)
        };
        let crash = match (&result, crash) {
            (Err(e), None) => {
                let mut params = std::collections::BTreeMap::new();
                params.insert("error".into(), e.to_string());
                Some(CrashInfo {
                    kind: "startFailed".into(),
                    params,
                    description: None,
                    report_path: None,
                    excerpt: e.to_string(),
                    exit_code: None,
                    mod_file: None,
                    mod_name: None,
                })
            }
            (_, c) => c,
        };
        state
            .games
            .last
            .lock()
            .unwrap_or_else(|e| e.into_inner())
            .insert(id.clone(), session.logs);
        let _ = state.instances.record_play(&id, started_secs, secs).await;
        let servers = launcher_core::history::server_times(
            &session.marks,
            started_secs + i64::try_from(secs).unwrap_or(0),
        );
        record_history(&state, &id, started_secs, secs, servers).await;
        if crash.is_none() {
            keep_summary(&state, finished, &samples).await;
        }
        // The player asked from the game to restart it and come back (a feature needs it).
        let relaunch =
            crash.is_none() && launcher_core::aerion_mod::take_relaunch(&state.paths, &id);
        let _ = GameStateEvent {
            instance_id: id.clone(),
            state: GameState::Exited,
            exit_code: code,
            crash: crash.clone(),
            play_secs: secs as f64,
        }
        .emit(&app);
        crate::tray::refresh(&app);
        if relaunch {
            let join = launcher_core::aerion_mod::take_rejoin(&state.paths, &id);
            match crate::commands::launch::start_launch(&app, &state, id.clone(), None, join).await
            {
                Ok(_) => return,
                Err(e) => {
                    tracing::warn!(error = ?e, "couldn't start the game again after a restart asked in the game")
                }
            }
        }
        // Chosen worlds that changed go to Google Drive (in the background). Not on a restart
        // asked from the game (it returned above): that game is already writing the world.
        crate::commands::cloud::after_game(&app, &id).await;
        // Mods switched off, removed or updated from the game's menu, now that nothing holds them.
        crate::game_mods::apply_waiting(&app, &id, &launcher_core::TaskCtx::new()).await;
        if quit_after && crash.is_none() && state.games.running().is_empty() {
            // Closing now would cut a world's upload short.
            crate::commands::cloud::wait_idle(&state).await;
            app.exit(0);
            return;
        }
        if crash.is_some() || after_launch != AfterLaunch::Keep {
            crate::show_main(&app);
        }
    });
}

/// Add a finished game to the play history (statistics' badges and charts).
async fn record_history(
    state: &AppState,
    id: &str,
    start: i64,
    secs: u64,
    servers: Vec<launcher_core::history::ServerTime>,
) {
    if secs < 60 {
        return;
    }
    let mut dirs = Vec::new();
    for i in state.instances.list().await {
        if let Ok(g) = state.instances.game_dir_of(&i) {
            dirs.push((i.id.clone(), g));
        }
    }
    let entry = launcher_core::history::PlayEntry {
        instance_id: id.to_owned(),
        start,
        secs,
        servers,
    };
    if let Err(e) = launcher_core::history::record(&state.paths, &dirs, entry).await {
        tracing::warn!(error = %e, "couldn't keep the game in the play history");
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn session(serial: u64, log: &str) -> Session {
        let ended = CancellationToken::new();
        Session {
            serial,
            info: RunningGame {
                instance_id: "i".into(),
                name: "I".into(),
                started_at: 0.0,
                java: String::new(),
                command: String::new(),
            },
            pid: None,
            max_memory_mb: 2048,
            stop: CancellationToken::new(),
            logs: VecDeque::from([launcher_line(log.into())]),
            game_dir: std::path::PathBuf::new(),
            mods: vec![format!("{serial}.jar")],
            serving: ended.child_token(),
            ended,
            share_back: false,
            marks: Vec::new(),
            older: None,
            ready: false,
        }
    }

    #[test]
    fn the_old_game_comes_back_when_the_new_one_fails() {
        let g = GameRegistry::default();
        g.begin("i", session(1, "old"));
        let served = g.serving("i").unwrap();
        g.begin("i", session(2, "new"));
        assert!(served.is_cancelled());
        assert!(g.replaceable("i").is_none());
        assert!(matches!(g.step("i", 2, false, |_| {}), Step::Waiting));
        assert!(matches!(g.end("i", 2), Ended::Failed(s) if s.serial == 2));
        assert!(g.is_current("i", 1) && g.loaded_mods("i").contains("1.jar"));
        assert!(!g.serving("i").unwrap().is_cancelled());
        assert_eq!(g.logs("i").len(), 2);
        // Nothing more is said about a game that has ended.
        let said = std::cell::Cell::new(false);
        assert!(matches!(
            g.step("i", 2, true, |_| said.set(true)),
            Step::Over
        ));
        assert!(!said.get());
        assert!(matches!(g.end("i", 1), Ended::Last(_)));
        assert!(!g.is_running("i"));
    }

    #[test]
    fn the_old_game_leaves_quietly_when_the_new_one_is_ready() {
        let g = GameRegistry::default();
        g.begin("i", session(1, "old"));
        g.begin("i", session(2, "new"));
        assert!(matches!(g.step("i", 2, true, |_| {}), Step::Ready(_)));
        assert!(matches!(g.end("i", 1), Ended::Replaced));
        assert!(g.is_current("i", 2) && g.replaceable("i").is_some());
        assert!(matches!(g.end("i", 2), Ended::Last(_)));

        // The new one ends while the old one is still closing: that isn't a failed start.
        g.begin("i", session(3, "old"));
        g.begin("i", session(4, "new"));
        g.step("i", 4, true, |_| {});
        assert!(matches!(g.end("i", 4), Ended::Last(_)));
        assert!(!g.is_running("i"));
        assert!(matches!(g.end("i", 3), Ended::Replaced));
    }

    #[test]
    fn stopping_stops_both() {
        let g = GameRegistry::default();
        let (old, new) = (session(1, ""), session(2, ""));
        let stops = [old.stop.clone(), new.stop.clone()];
        g.begin("i", old);
        g.begin("i", new);
        assert!(g.stop("i"));
        assert!(stops.iter().all(CancellationToken::is_cancelled));
    }
}
