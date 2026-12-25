//! Badges next to players' names in the game (bug hunters, testers…). Who has which is
//! `data/badges.json` in the Aerion repository, edited by hand (`scripts/badge.sh`); which of
//! their badges a player shows (or that they hide it) comes from the Aerion server
//! ([`crate::aerion_server::badge_choices`], shared by [`super::badge_choice`]). The launcher
//! fetches both before a launch and every few minutes while a game runs (the list cached for five
//! minutes; the last copies are used offline) and writes the players the mod should mark to
//! `<root>/aerion-mod/badges.json` and `badges-all.json`, the shown badge first.

use std::collections::BTreeMap;
use std::path::PathBuf;
use std::time::Duration;

use serde::Deserialize;

use crate::engine::Engine;
use crate::net::cache::MINUTE;
use crate::paths::Paths;

const URL: &str = "https://raw.githubusercontent.com/0giel/Aerion/main/data/badges.json";
/// A launch never waits longer than this for the list.
const WAIT: Duration = Duration::from_secs(3);
const MAX_PLAYERS: usize = 10_000;

#[derive(Deserialize)]
struct List {
    players: Vec<Player>,
}

/// A player's badges: `badge` for one, `badges` for several (the first is the one others see).
#[derive(Deserialize)]
struct Player {
    uuid: String,
    #[serde(default)]
    badge: Option<String>,
    #[serde(default)]
    badges: Vec<String>,
}

pub fn file(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("badges.json")
}

/// Every badge of every player, for mods that let a player pick which of their own to show.
/// `file` keeps only the first badge as a plain string, which older mods read.
pub fn file_all(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("badges-all.json")
}

const MAX_BADGES: usize = 8;
/// First in a player's `badges-all.json` entry when they hide their badge. Mods that don't know
/// it skip it as an unknown badge (and show the next, as before).
pub const HIDDEN: &str = "none";

/// The last badge choices from the server, used when it doesn't answer.
fn choices_file(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("badge-choices.json")
}

/// Who owns which badges, from the list (cached; `None` when it can't be had).
pub async fn owners(engine: &Engine) -> Option<BTreeMap<String, Vec<String>>> {
    let fetched = tokio::time::timeout(WAIT, engine.cache.get(URL, 5 * MINUTE)).await;
    let Ok(Ok(bytes)) = fetched else { return None };
    parse(&bytes)
}

/// Puts each player's chosen badge first, or [`HIDDEN`] in front when they hide it. A choice of a
/// badge the list doesn't give them is ignored: the server can't hand out badges.
fn apply_choices(map: &mut BTreeMap<String, Vec<String>>, choices: &BTreeMap<String, String>) {
    for (uuid, choice) in choices {
        let Some(badges) = map.get_mut(uuid) else {
            continue;
        };
        if choice == HIDDEN {
            badges.insert(0, HIDDEN.to_owned());
        } else if let Some(i) = badges.iter().position(|b| b == choice) {
            let b = badges.remove(i);
            badges.insert(0, b);
        }
    }
}

/// Badges per player (UUID without dashes, lower case). Entries with a malformed UUID are
/// skipped, as are malformed badge ids; the mod ignores badge ids it doesn't know.
fn parse(bytes: &[u8]) -> Option<BTreeMap<String, Vec<String>>> {
    let list: List = serde_json::from_slice(bytes).ok()?;
    let map = list
        .players
        .into_iter()
        .filter_map(|p| {
            let uuid = uuid::Uuid::parse_str(p.uuid.trim())
                .ok()?
                .simple()
                .to_string();
            let mut badges: Vec<String> = Vec::new();
            for b in p.badge.into_iter().chain(p.badges) {
                let ok =
                    (1..=24).contains(&b.len()) && b.chars().all(|c| c.is_ascii_alphanumeric());
                if ok && !badges.contains(&b) && badges.len() < MAX_BADGES {
                    badges.push(b);
                }
            }
            (!badges.is_empty()).then_some((uuid, badges))
        })
        .take(MAX_PLAYERS)
        .collect();
    Some(map)
}

/// Bring the mod's copy up to date; on any failure the previous copy stays. Waits at most
/// [`WAIT`] for the list and the choices together. Without `use_server` (the Aerion server
/// switch is off) nobody's choice is applied: everyone shows their first badge.
pub async fn refresh(engine: &Engine, use_server: bool) {
    let server = crate::aerion_server::Server::current();
    let choices_now = async {
        if use_server {
            crate::aerion_server::badge_choices(&engine.http, &server, WAIT).await
        } else {
            Ok(BTreeMap::new())
        }
    };
    let (map, fresh) = tokio::join!(owners(engine), choices_now);
    let Some(mut map) = map else {
        tracing::debug!("badges: list not available, keeping the last copy");
        return;
    };
    let choices: BTreeMap<String, String> = match fresh {
        Ok(c) => {
            let _ = crate::util::fs::write_json(choices_file(&engine.paths), &c).await;
            c
        }
        Err(e) => {
            tracing::debug!(error = %e, "badges: no choices from the server, using the last ones");
            crate::util::fs::read_json(choices_file(&engine.paths))
                .await
                .ok()
                .flatten()
                .unwrap_or_default()
        }
    };
    apply_choices(&mut map, &choices);
    // Older mods read only the first badge here: a hidden badge is simply left out.
    let first: BTreeMap<&String, &String> = map
        .iter()
        .filter(|(_, v)| v[0] != HIDDEN)
        .map(|(k, v)| (k, &v[0]))
        .collect();
    if let Err(e) = crate::util::fs::write_json(file(&engine.paths), &first).await {
        tracing::warn!(error = %e, "badges: can't save the list");
    }
    if let Err(e) = crate::util::fs::write_json(file_all(&engine.paths), &map).await {
        tracing::warn!(error = %e, "badges: can't save the full list");
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn keeps_valid_entries_only() {
        let map = parse(
            br#"{"players":[
                {"name":"0giel","uuid":"B2813A7B-BBA3-4B00-AE62-4A6BDAD17A91","badge":"creator"},
                {"uuid":"not-a-uuid","badge":"tester"},
                {"uuid":"069a79f444e94726a5befca90e38aaf5","badge":"../evil"}
            ]}"#,
        )
        .unwrap();
        assert_eq!(map.len(), 1);
        assert_eq!(map["b2813a7bbba34b00ae624a6bdad17a91"], ["creator"]);
        assert!(parse(b"<html>").is_none());
    }

    #[test]
    fn choices_reorder_or_hide_but_never_grant() {
        let mut map = BTreeMap::from([
            (
                "a".to_owned(),
                vec!["creator".to_owned(), "tester".to_owned()],
            ),
            ("b".to_owned(), vec!["tester".to_owned()]),
            ("c".to_owned(), vec!["bugHunter".to_owned()]),
        ]);
        let choices = BTreeMap::from([
            ("a".to_owned(), "tester".to_owned()),
            ("b".to_owned(), HIDDEN.to_owned()),
            ("c".to_owned(), "creator".to_owned()),
            ("stranger".to_owned(), "creator".to_owned()),
        ]);
        apply_choices(&mut map, &choices);
        assert_eq!(map["a"], ["tester", "creator"]);
        assert_eq!(map["b"], [HIDDEN, "tester"]);
        assert_eq!(map["c"], ["bugHunter"]);
        assert!(!map.contains_key("stranger"));
    }

    #[test]
    fn several_badges_keep_their_order() {
        let map = parse(
            br#"{"players":[
                {"uuid":"b2813a7b-bba3-4b00-ae62-4a6bdad17a91","badge":"creator","badges":["tester","creator","bad id"]}
            ]}"#,
        )
        .unwrap();
        assert_eq!(
            map["b2813a7bbba34b00ae624a6bdad17a91"],
            ["creator", "tester"]
        );
    }
}
