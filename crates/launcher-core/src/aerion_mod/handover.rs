//! Replacing a running game by one with other mods without closing it first. Minecraft loads mods
//! only while it starts, so the game leaves its world and waits in a menu, a second one starts
//! with the new mods and goes into that world, and only then the first closes. If the second one
//! fails, the first is still there and can say why.
//!
//! The waiting game reads `<status>.handover`, which the launcher rewrites about once a second:
//! a file that stops changing means the launcher is gone.

use std::path::PathBuf;

use serde::Serialize;

use super::{sibling, status_file};
use crate::error::Result;
use crate::paths::Paths;

#[derive(Debug, Clone, Serialize)]
#[serde(
    tag = "state",
    rename_all = "camelCase",
    rename_all_fields = "camelCase"
)]
pub enum Progress {
    Loading {
        /// Changes every time, so the file does too.
        time: i64,
    },
    /// The new game is there: the old one can close.
    Ready,
    /// The new game didn't start; the old one stays.
    Failed {
        /// The mod that most likely stopped it.
        name: Option<String>,
        /// The player closed it or took the start back; nothing went wrong.
        closed: bool,
    },
}

fn file(paths: &Paths, instance_id: &str) -> PathBuf {
    sibling(&status_file(paths, instance_id), "handover")
}

pub fn tell(paths: &Paths, instance_id: &str, progress: &Progress) -> Result<()> {
    let bytes = serde_json::to_vec(progress).map_err(|e| crate::Error::parse("handover", e))?;
    crate::util::fs::atomic_write_sync(&file(paths, instance_id), &bytes)
}

/// Before the second game starts: nothing left of an earlier one, and no report of the game that
/// waits now (it has stopped writing), so the next report is the new game's.
pub fn begin(paths: &Paths, instance_id: &str) -> Result<()> {
    let _ = std::fs::remove_file(status_file(paths, instance_id));
    tell(
        paths,
        instance_id,
        &Progress::Loading {
            time: crate::util::now_millis(),
        },
    )
}

/// Whether a second game fits beside the running one. On Windows a running game holds its log,
/// its mods and Fabric's cache open, which a second one in the same folder would trip over.
pub fn possible(max_memory_mb: u32) -> bool {
    !cfg!(windows) && fits(crate::util::sys::available_memory_mb(), max_memory_mb)
}

/// The heap and what Java and the graphics driver take beside it.
fn fits(available_mb: u64, max_memory_mb: u32) -> bool {
    available_mb >= u64::from(max_memory_mb) + 1024
}

/// Give the game a window of this size, in place of the size it would have had.
pub fn set_window(args: &mut Vec<String>, width: u32, height: u32) {
    if !(320..=16_384).contains(&width) || !(240..=16_384).contains(&height) {
        return;
    }
    for (name, value) in [("--width", width), ("--height", height)] {
        let value = value.to_string();
        match args.iter().position(|a| a == name) {
            Some(i) if i + 1 < args.len() => args[i + 1] = value,
            _ => args.extend([name.to_owned(), value]),
        }
    }
}

/// The variable that tells the new game to keep its window hidden until the player is in the
/// world, and where to show it then.
pub const TAKEOVER: &str = "AERION_TAKEOVER";

/// The value for [`TAKEOVER`]: `x,y,maximized`, or `any` where the old window's place is unknown.
pub fn takeover(place: Option<&str>) -> String {
    let ok = place.filter(|p| {
        let parts: Vec<_> = p.split(',').collect();
        parts.len() == 3 && parts.iter().all(|n| n.parse::<i32>().is_ok())
    });
    ok.unwrap_or("any").to_owned()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn needs_room_for_a_second_game() {
        assert!(fits(5120, 4096));
        assert!(!fits(5119, 4096));
        assert!(!fits(0, 1024));
    }

    #[test]
    fn window_size_is_replaced_or_added() {
        let of = |a: &[&str]| a.iter().map(|s| (*s).to_owned()).collect::<Vec<_>>();
        let mut args = of(&["Main", "--width", "854", "--height", "480", "--x"]);
        set_window(&mut args, 1600, 900);
        assert_eq!(
            args,
            of(&["Main", "--width", "1600", "--height", "900", "--x"])
        );
        let mut args = of(&["Main"]);
        set_window(&mut args, 1600, 900);
        assert_eq!(args, of(&["Main", "--width", "1600", "--height", "900"]));
        let before = args.clone();
        set_window(&mut args, 0, 0);
        assert_eq!(args, before);
    }

    #[test]
    fn only_a_real_place_is_passed_on() {
        assert_eq!(takeover(Some("-5,40,0")), "-5,40,0");
        assert_eq!(takeover(Some("1,2")), "any");
        assert_eq!(takeover(Some("a,b,c")), "any");
        assert_eq!(takeover(None), "any");
    }

    #[test]
    fn the_waiting_game_is_told() {
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::at(tmp.path().to_path_buf(), false);
        std::fs::create_dir_all(status_file(&paths, "a").parent().unwrap()).unwrap();
        std::fs::write(status_file(&paths, "a"), "{}").unwrap();
        begin(&paths, "a").unwrap();
        assert!(!status_file(&paths, "a").exists());
        let read = || std::fs::read_to_string(file(&paths, "a")).unwrap();
        assert!(read().starts_with(r#"{"state":"loading","time":"#));
        let failed = Progress::Failed {
            name: Some("Sodium".into()),
            closed: false,
        };
        tell(&paths, "a", &failed).unwrap();
        assert_eq!(
            read(),
            r#"{"state":"failed","name":"Sodium","closed":false}"#
        );
        tell(&paths, "a", &Progress::Ready).unwrap();
        assert_eq!(read(), r#"{"state":"ready"}"#);
    }
}
