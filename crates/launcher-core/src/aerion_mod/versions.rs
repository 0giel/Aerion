//! Which game versions the Aerion mod runs on, and which jar each of them loads.

use super::update;
use crate::paths::Paths;

/// The bundled jars, each with the game versions it was tested on (newest first). A small game
/// update usually takes the jar of the version before: play it, then add it here. The jar's own
/// range (`minecraft_range` in its `gradle.properties`) has to allow it too.
const BUILDS: &[(&str, &[&str])] = &[
    ("26.4", &["26.4.1", "26.4"]),
    ("26.3", &["26.3"]),
    ("1.21.11", &["1.21.11"]),
];

/// The game versions the bundled jars are built for and named after, one jar each.
pub fn builds() -> impl Iterator<Item = &'static str> {
    BUILDS.iter().map(|(build, _)| *build)
}

/// The jar that runs on `game_version`, by the version it was built for.
pub(super) fn build_for(game_version: &str) -> Option<&'static str> {
    BUILDS
        .iter()
        .find(|(_, games)| games.contains(&game_version))
        .map(|(build, _)| *build)
}

/// Every game version the mod runs on: with the bundled jars and with any a downloaded update
/// adds.
pub fn game_versions(paths: &Paths) -> Vec<String> {
    let mut out: Vec<String> = BUILDS
        .iter()
        .flat_map(|(_, games)| games.iter().map(|v| (*v).to_owned()))
        .collect();
    for v in update::installed(paths)
        .map(|s| s.game_versions)
        .unwrap_or_default()
    {
        if !out.contains(&v) {
            out.push(v);
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn small_game_updates_load_the_jar_they_were_tested_with() {
        assert_eq!(build_for("26.4"), Some("26.4"));
        assert_eq!(build_for("26.4.1"), Some("26.4"));
        assert_eq!(build_for("1.21.11"), Some("1.21.11"));
        // Not tested, so not offered, even when the jar's own range would take it.
        assert_eq!(build_for("26.4.2"), None);
        assert_eq!(build_for("1.21.1"), None);
    }

    #[test]
    fn every_jar_runs_on_the_version_it_is_built_for() {
        for build in builds() {
            assert_eq!(build_for(build), Some(build));
        }
    }
}
