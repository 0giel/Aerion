//! Play history for the statistics' badges and charts: each game with its start, length and the
//! servers played on (from the game's "Connecting to …" lines). Kept on this computer only.
//!
//! The first time it is read, earlier games are taken from the instances' old game logs
//! (`logs/YYYY-MM-DD-N.log.gz`), so the badges don't start from nothing.

use std::io::Read;
use std::path::{Path, PathBuf};
use std::sync::LazyLock;

use chrono::{Local, NaiveDate, NaiveTime, TimeZone};
use regex::Regex;
use serde::{Deserialize, Serialize};

use crate::paths::Paths;
use crate::util::fs::{read_json, write_json};

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ServerTime {
    pub host: String,
    pub secs: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct PlayEntry {
    pub instance_id: String,
    /// Unix seconds.
    pub start: i64,
    pub secs: u64,
    /// About how long on each server (until the next server, a single-player world or the end).
    pub servers: Vec<ServerTime>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
struct History {
    /// The old game logs were read once.
    backfilled: bool,
    entries: Vec<PlayEntry>,
}

/// Enough for years of play; the oldest go first.
const KEEP: usize = 20_000;

static CONNECT: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"Connecting to ([^,\s]+), ?\d+").expect("static regex"));
/// The time in a log line's first bracket: `[12:00:00]`, `[19Dec2026 12:00:00.123]`.
static TIME: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^\[[^\]]*?(\d{2}):(\d{2}):(\d{2})").expect("static regex"));

/// What a game log line means for the history.
#[derive(Debug, PartialEq)]
pub enum Mark {
    Server(String),
    /// A single-player world starts: time on a server ends.
    Local,
}

pub fn mark(line: &str) -> Option<Mark> {
    if let Some(c) = CONNECT.captures(line) {
        return Some(Mark::Server(c[1].to_ascii_lowercase()));
    }
    line.contains("Starting integrated minecraft server")
        .then_some(Mark::Local)
}

/// Time on each server from the marks (`at` in seconds, any origin) and the end.
pub fn server_times(marks: &[(i64, Mark)], end: i64) -> Vec<ServerTime> {
    let mut out: Vec<ServerTime> = Vec::new();
    for (i, (at, m)) in marks.iter().enumerate() {
        let Mark::Server(host) = m else { continue };
        let until = marks.get(i + 1).map_or(end, |(t, _)| *t);
        let secs = u64::try_from(until - at).unwrap_or(0);
        match out.iter_mut().find(|s| &s.host == host) {
            Some(s) => s.secs += secs,
            None => out.push(ServerTime {
                host: host.clone(),
                secs,
            }),
        }
    }
    out
}

fn line_secs(line: &str) -> Option<i64> {
    let c = TIME.captures(line)?;
    let n = |i: usize| c[i].parse::<i64>().ok();
    Some(n(1)? * 3600 + n(2)? * 60 + n(3)?)
}

/// A finished game from its log: (seconds after midnight it started, length, servers).
pub fn parse_log(text: &str) -> Option<(i64, u64, Vec<ServerTime>)> {
    let mut first: Option<i64> = None;
    let mut last = 0i64;
    let mut prev = 0i64;
    let mut days = 0i64;
    let mut marks = Vec::new();
    for line in text.lines() {
        let Some(t) = line_secs(line) else { continue };
        if first.is_some() && t + 3600 < prev {
            days += 1; // past midnight
        }
        prev = t;
        let at = t + days * 86_400;
        first.get_or_insert(at);
        last = at;
        if let Some(m) = mark(line) {
            marks.push((at, m));
        }
    }
    let first = first?;
    let secs = u64::try_from(last - first).ok()?;
    (secs >= 60).then(|| (first, secs, server_times(&marks, last)))
}

/// `2026-12-01-3.log.gz` → its day.
fn log_day(name: &str) -> Option<NaiveDate> {
    NaiveDate::parse_from_str(name.get(..10)?, "%Y-%m-%d").ok()
}

fn read_gz(path: &Path) -> Option<String> {
    let file = std::fs::File::open(path).ok()?;
    let mut text = String::new();
    flate2::read::GzDecoder::new(file)
        .take(64 * 1024 * 1024)
        .read_to_string(&mut text)
        .ok()?;
    Some(text)
}

/// Games found in an instance's old logs (the current `latest.log` is left out: its game is
/// either still running or already recorded).
pub fn from_logs(instance_id: &str, game_dir: &Path) -> Vec<PlayEntry> {
    let Ok(rd) = std::fs::read_dir(game_dir.join("logs")) else {
        return Vec::new();
    };
    let mut out = Vec::new();
    for e in rd.flatten() {
        let name = e.file_name().to_string_lossy().into_owned();
        let Some(day) = name.ends_with(".log.gz").then(|| log_day(&name)).flatten() else {
            continue;
        };
        let Some((start, secs, servers)) = read_gz(&e.path()).and_then(|t| parse_log(&t)) else {
            continue;
        };
        let Some(midnight) = day
            .and_time(NaiveTime::MIN)
            .and_local_timezone(Local)
            .earliest()
        else {
            continue;
        };
        out.push(PlayEntry {
            instance_id: instance_id.to_owned(),
            start: midnight.timestamp() + start,
            secs,
            servers,
        });
    }
    out
}

fn file(paths: &Paths) -> PathBuf {
    paths.sessions_file().with_file_name("play-history.json")
}

async fn load_raw(paths: &Paths) -> History {
    read_json(file(paths))
        .await
        .ok()
        .flatten()
        .unwrap_or_default()
}

/// Read old logs once (before anything is added, so no game is counted twice).
async fn ensure_backfilled(paths: &Paths, h: &mut History, instances: &[(String, PathBuf)]) {
    if h.backfilled {
        return;
    }
    let list = instances.to_vec();
    let found = tokio::task::spawn_blocking(move || {
        list.iter()
            .flat_map(|(id, dir)| from_logs(id, dir))
            .collect::<Vec<_>>()
    })
    .await
    .unwrap_or_default();
    h.entries.extend(found);
    h.entries.sort_by_key(|e| e.start);
    h.backfilled = true;
    let _ = write_json(file(paths), &*h).await;
}

/// `instances`: (id, game folder), for reading old logs the first time.
pub async fn load(paths: &Paths, instances: &[(String, PathBuf)]) -> Vec<PlayEntry> {
    let mut h = load_raw(paths).await;
    ensure_backfilled(paths, &mut h, instances).await;
    h.entries
}

/// Add a finished game.
pub async fn record(
    paths: &Paths,
    instances: &[(String, PathBuf)],
    entry: PlayEntry,
) -> crate::Result<()> {
    let mut h = load_raw(paths).await;
    ensure_backfilled(paths, &mut h, instances).await;
    h.entries.push(entry);
    if h.entries.len() > KEEP {
        let extra = h.entries.len() - KEEP;
        h.entries.drain(..extra);
    }
    write_json(file(paths), &h).await
}

/// Unix seconds of a local day's midnight plus `secs` (for tests and callers that build times).
pub fn local(day: NaiveDate, secs: i64) -> i64 {
    Local
        .from_local_datetime(&day.and_time(NaiveTime::MIN))
        .earliest()
        .map_or(0, |d| d.timestamp())
        + secs
}

#[cfg(test)]
mod tests {
    use super::*;

    const LOG: &str = "[23:50:00] [main/INFO]: Loading Minecraft 26.4 with Fabric Loader 0.20.1\n\
        [23:55:00] [Render thread/INFO]: Connecting to Play.Example.org, 25565\n\
        [00:10:00] [Server thread/INFO]: Starting integrated minecraft server version 26.4\n\
        [00:20:00] [Render thread/INFO]: Connecting to mc.other.net, 25565\n\
        [00:30:00] [Render thread/INFO]: Stopping!\n";

    #[test]
    fn reads_a_log_past_midnight() {
        let (start, secs, servers) = parse_log(LOG).unwrap();
        assert_eq!(start, 23 * 3600 + 50 * 60);
        assert_eq!(secs, 40 * 60);
        assert_eq!(
            servers,
            vec![
                ServerTime {
                    host: "play.example.org".into(),
                    secs: 15 * 60
                },
                ServerTime {
                    host: "mc.other.net".into(),
                    secs: 10 * 60
                },
            ]
        );
        // Forge's dated stamps too; a game under a minute is no game.
        assert_eq!(
            line_secs("[19Dec2026 12:01:02.345] [main/INFO] [x]: y"),
            Some(12 * 3600 + 62)
        );
        assert!(parse_log("[10:00:00] a\n[10:00:30] b\n").is_none());
    }

    #[tokio::test]
    async fn backfills_once_then_adds() {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path().join("inst");
        std::fs::create_dir_all(game.join("logs")).unwrap();
        let gz = std::fs::File::create(game.join("logs/2026-12-01-1.log.gz")).unwrap();
        let mut enc = flate2::write::GzEncoder::new(gz, flate2::Compression::fast());
        std::io::Write::write_all(&mut enc, LOG.as_bytes()).unwrap();
        enc.finish().unwrap();
        std::fs::write(game.join("logs/latest.log"), LOG).unwrap();
        let paths = Paths::at(dir.path().join("root"), true);
        let inst = vec![("a".to_string(), game.clone())];
        let day = NaiveDate::from_ymd_opt(2026, 12, 1).unwrap();
        let got = load(&paths, &inst).await;
        assert_eq!(got.len(), 1, "latest.log is left out");
        assert_eq!(got[0].start, local(day, 23 * 3600 + 50 * 60));
        let entry = PlayEntry {
            instance_id: "a".into(),
            start: 5,
            secs: 100,
            servers: vec![],
        };
        record(&paths, &inst, entry).await.unwrap();
        assert_eq!(
            load(&paths, &inst).await.len(),
            2,
            "logs are read only once"
        );
    }
}
