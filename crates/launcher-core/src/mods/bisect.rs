//! Finding the mod that breaks the game ("bisect"): half of the suspects are switched off, the
//! player plays and says whether the problem is still there, and the suspects halve each round
//! until one mod (or a group that can't be split) is left.
//!
//! A mod is never left on without what it needs: switching a library off switches off the mods
//! that require it too (otherwise the game wouldn't start and the answer would mislead).
//! The state lives in the instance folder (`bisect.json`) so it survives restarts of the launcher;
//! finishing or stopping turns every mod back on as it was.

use std::collections::HashSet;
use std::path::Path;

use serde::{Deserialize, Serialize};

use super::content::ContentManager;
use super::meta;
use super::model::ContentKind;
use crate::error::Result;
use crate::util::fs::{read_json, write_json};
use crate::util::now_secs;

/// A mod as the search sees it: its file, the ids it gives and the ids it needs.
#[derive(Debug, Clone)]
pub struct Node {
    pub file: String,
    pub name: String,
    pub ids: Vec<String>,
    pub needs: Vec<String>,
}

/// The mods switched off when `half` is: `half` plus every mod left without something it needs.
pub fn switched_off(half: &[String], nodes: &[Node]) -> HashSet<String> {
    let mut off: HashSet<String> = half.iter().cloned().collect();
    loop {
        let have: HashSet<&str> = nodes
            .iter()
            .filter(|n| !off.contains(&n.file))
            .flat_map(|n| n.ids.iter().map(String::as_str))
            .collect();
        let lost: Vec<String> = nodes
            .iter()
            .filter(|n| !off.contains(&n.file))
            .filter(|n| {
                n.needs.iter().any(|d| {
                    !have.contains(d.as_str())
                        && !meta::provided_by_loader(d)
                        // Needed by nothing on: an id no mod in the instance ever gave (the game,
                        // Java, a mod the player never had) isn't the search's doing.
                        && nodes.iter().any(|m| m.ids.contains(d))
                })
            })
            .map(|n| n.file.clone())
            .collect();
        if lost.is_empty() {
            return off;
        }
        off.extend(lost);
    }
}

/// The mods to switch off this round, or `None` when the suspects can't be split any more.
/// Mods taking few others down with them go first, up to half of the suspects.
pub fn next_round(suspects: &[String], nodes: &[Node]) -> Option<HashSet<String>> {
    if suspects.len() < 2 {
        return None;
    }
    let set: HashSet<&String> = suspects.iter().collect();
    let hit = |off: &HashSet<String>| off.iter().filter(|f| set.contains(f)).count();
    let mut order: Vec<(usize, &String)> = suspects
        .iter()
        .map(|s| (hit(&switched_off(std::slice::from_ref(s), nodes)), s))
        .collect();
    order.sort();
    let goal = suspects.len() / 2;
    let mut half: Vec<String> = Vec::new();
    let mut best: Option<HashSet<String>> = None;
    for (_, s) in order {
        half.push(s.clone());
        let off = switched_off(&half, nodes);
        let n = hit(&off);
        if n > goal && best.is_some() {
            half.pop();
            continue;
        }
        if n >= suspects.len() {
            half.pop();
            continue;
        }
        best = Some(off);
        if n == goal {
            break;
        }
    }
    best
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BisectState {
    /// The mods that were on when the search started (all turned back on at the end).
    pub start_on: Vec<String>,
    /// Mods that may still be the cause.
    pub suspects: Vec<String>,
    /// Switched off for the round being played.
    pub off: Vec<String>,
    pub round: u32,
    pub started: i64,
    /// Set when the search is over: the mods found (one, a group, or none: not a mod).
    pub found: Option<Vec<String>>,
    /// The problem went away in some round, so what is left surely holds the cause.
    #[serde(default)]
    pub fixed_once: bool,
    /// The round being played only checks the mods found (all answers so far said "still
    /// broken", which a problem that isn't a mod's would say too).
    #[serde(default)]
    pub verify: bool,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BisectMod {
    pub file: String,
    pub name: String,
}

/// What the page shows.
#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BisectView {
    pub round: u32,
    /// Rounds still to play, about.
    pub rounds_left: u32,
    pub suspects: Vec<BisectMod>,
    pub off: Vec<BisectMod>,
    pub found: Option<Vec<BisectMod>>,
    /// This round checks the mods found.
    pub verify: bool,
    /// Mods that go off with the ones found (they need them).
    pub with: Vec<BisectMod>,
}

/// The Aerion mod as a suspect: the launcher adds it at start (not a file in `mods/`), so a
/// round "without" it just starts the game without it.
pub const AERION: &str = "@aerion";

/// Whether the round being played leaves the Aerion mod out (read when the game starts).
pub fn skips_aerion(instance_dir: &Path) -> bool {
    std::fs::read(instance_dir.join("bisect.json"))
        .ok()
        .and_then(|b| serde_json::from_slice::<BisectState>(&b).ok())
        .is_some_and(|s| s.off.iter().any(|f| f == AERION))
}

fn nodes(mods_dir: &Path, files: &[String]) -> Vec<Node> {
    files
        .iter()
        .filter_map(|f| {
            if f == AERION {
                return Some(Node {
                    file: f.clone(),
                    name: "Aerion".into(),
                    ids: vec!["aerion".into()],
                    needs: Vec::new(),
                });
            }
            let on = mods_dir.join(f);
            let path = if on.is_file() {
                on
            } else {
                mods_dir.join(format!("{f}.disabled"))
            };
            let m = meta::read(&path)?;
            Some(Node {
                file: f.clone(),
                name: m.display_name(),
                ids: m.ids.iter().chain(&m.nested_ids).cloned().collect(),
                needs: m.depends.iter().map(|d| d.id.clone()).collect(),
            })
        })
        .collect()
}

fn rounds_for(n: usize) -> u32 {
    if n < 2 {
        0
    } else {
        usize::BITS - (n - 1).leading_zeros()
    }
}

impl ContentManager {
    fn bisect_path(&self) -> std::path::PathBuf {
        self.pending_path().with_file_name("bisect.json")
    }

    pub async fn bisect_state(&self) -> Option<BisectState> {
        read_json(self.bisect_path()).await.ok().flatten()
    }

    /// The search as the page shows it, names read from the mods.
    pub async fn bisect_view(&self) -> Option<BisectView> {
        let s = self.bisect_state().await?;
        let dir = self.folder(ContentKind::Mod);
        let all = nodes(&dir, &s.start_on);
        let named = |files: &[String]| -> Vec<BisectMod> {
            files
                .iter()
                .map(|f| BisectMod {
                    file: f.clone(),
                    name: all
                        .iter()
                        .find(|n| &n.file == f)
                        .map_or_else(|| f.clone(), |n| n.name.clone()),
                })
                .collect()
        };
        Some(BisectView {
            round: s.round,
            rounds_left: rounds_for(s.suspects.len()),
            suspects: named(&s.suspects),
            off: named(&s.off),
            found: s.found.as_deref().map(named),
            with: {
                let found = s.found.clone().unwrap_or_default();
                let mut with: Vec<String> = switched_off(&found, &all)
                    .into_iter()
                    .filter(|f| !found.contains(f))
                    .collect();
                with.sort();
                named(&with)
            },
            verify: s.verify,
        })
    }

    /// Start a search over the mods that are on now and switch off the first half.
    /// `with_aerion`: the instance loads the Aerion mod, which is a suspect too.
    pub async fn bisect_start(&self, with_aerion: bool) -> Result<()> {
        let mut on: Vec<String> = self
            .scan()
            .await?
            .into_iter()
            .filter(|e| e.kind == ContentKind::Mod && e.enabled)
            .map(|e| e.file_name)
            .collect();
        if with_aerion {
            on.push(AERION.into());
        }
        let state = BisectState {
            suspects: on.clone(),
            start_on: on,
            started: now_secs(),
            ..Default::default()
        };
        self.bisect_round(state).await
    }

    /// The player's answer for the round just played.
    pub async fn bisect_answer(&self, still_broken: bool) -> Result<()> {
        let Some(mut s) = self.bisect_state().await else {
            return Ok(());
        };
        if s.found.is_some() {
            return Ok(());
        }
        if s.verify {
            s.found = Some(if still_broken {
                Vec::new()
            } else {
                s.suspects.clone()
            });
            s.verify = false;
            s.off.clear();
            return self.bisect_apply(&s).await;
        }
        s.fixed_once |= !still_broken;
        let off: HashSet<&String> = s.off.iter().collect();
        s.suspects.retain(|f| off.contains(f) != still_broken);
        self.bisect_round(s).await
    }

    /// Plan and apply the next round, or record the end.
    async fn bisect_round(&self, mut s: BisectState) -> Result<()> {
        let dir = self.folder(ContentKind::Mod);
        let all = nodes(&dir, &s.start_on);
        let next = next_round(&s.suspects, &all).or_else(|| {
            // Nothing left to split: check the mods found once, unless a round proved them.
            (!s.fixed_once && !s.suspects.is_empty()).then(|| {
                s.verify = true;
                switched_off(&s.suspects, &all)
            })
        });
        match next {
            Some(off) => {
                s.round += 1;
                let mut off: Vec<String> = off.into_iter().collect();
                off.sort();
                s.off = off;
            }
            None => {
                s.off.clear();
                s.found = Some(s.suspects.clone());
            }
        }
        self.bisect_apply(&s).await
    }

    /// Records the round, then switches the mods. In that order: cut off in between, the search
    /// is still there to put every mod back.
    async fn bisect_apply(&self, s: &BisectState) -> Result<()> {
        write_json(self.bisect_path(), s).await?;
        self.bisect_switch(&s.start_on, &s.off).await
    }

    /// Every mod from the start on, except `off`.
    async fn bisect_switch(&self, start_on: &[String], off: &[String]) -> Result<()> {
        for f in start_on.iter().filter(|f| *f != AERION) {
            let want = !off.contains(f);
            let dir = self.folder(ContentKind::Mod);
            let is_on = dir.join(f).is_file();
            let is_off = dir.join(format!("{f}.disabled")).is_file();
            if (want && is_off) || (!want && is_on) {
                self.set_enabled(ContentKind::Mod, f, want).await?;
            }
        }
        Ok(())
    }

    /// End the search: every mod back on as it was, except `keep_off` (the one found, if the
    /// player chose to switch it off).
    /// Returns what stays off: `keep_off` and the mods that need them (so the game still starts).
    pub async fn bisect_finish(&self, keep_off: &[String]) -> Result<Vec<String>> {
        let Some(s) = self.bisect_state().await else {
            return Ok(Vec::new());
        };
        let all = nodes(&self.folder(ContentKind::Mod), &s.start_on);
        let mut off: Vec<String> = switched_off(keep_off, &all).into_iter().collect();
        off.sort();
        self.bisect_switch(&s.start_on, &off).await?;
        let path = self.bisect_path();
        tokio::fs::remove_file(&path).await.ok();
        Ok(off)
    }

    /// Updates and undoing them rename files the search keeps track of: not while it runs.
    pub(super) fn bisect_guard(&self) -> Result<()> {
        if self.bisect_path().is_file() {
            return Err(crate::Error::BisectRunning);
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn node(file: &str, needs: &[&str]) -> Node {
        Node {
            file: file.into(),
            name: file.into(),
            ids: vec![file.into()],
            needs: needs.iter().map(|s| (*s).into()).collect(),
        }
    }

    fn names(v: &[&str]) -> Vec<String> {
        v.iter().map(|s| (*s).into()).collect()
    }

    #[test]
    fn a_library_takes_its_users_down() {
        let nodes = vec![
            node("lib", &[]),
            node("a", &["lib"]),
            node("b", &["a"]),
            node("c", &[]),
        ];
        let off = switched_off(&names(&["lib"]), &nodes);
        assert_eq!(off.len(), 3);
        assert!(!off.contains("c"));
        // Needs the loader or something never installed: not the search's doing.
        let nodes = vec![
            node("a", &["fabricloader", "minecraft", "notthere"]),
            node("b", &[]),
        ];
        assert_eq!(switched_off(&names(&["b"]), &nodes).len(), 1);
    }

    #[test]
    fn rounds_halve_down_to_one() {
        let files: Vec<String> = (0..10).map(|i| format!("m{i}")).collect();
        let nodes: Vec<Node> = files.iter().map(|f| node(f, &[])).collect();
        let culprit = "m7";
        let mut suspects = files.clone();
        let mut rounds = 0;
        while let Some(off) = next_round(&suspects, &nodes) {
            rounds += 1;
            assert!(off.len() <= suspects.len() / 2 && !off.is_empty());
            let broken = !off.contains(culprit);
            suspects.retain(|f| off.contains(f) != broken);
        }
        assert_eq!(suspects, vec![culprit.to_string()]);
        assert!(rounds <= rounds_for(10));
    }

    #[test]
    fn a_library_used_by_all_ends_as_a_group() {
        let nodes = vec![node("lib", &[]), node("a", &["lib"])];
        // Switching off "a" alone is possible; "lib" would take everything down.
        let off = next_round(&names(&["lib", "a"]), &nodes).unwrap();
        assert_eq!(off, HashSet::from(["a".to_string()]));
        let nodes = vec![node("x", &["y"]), node("y", &["x"])];
        assert!(next_round(&names(&["x", "y"]), &nodes).is_none());
    }

    #[tokio::test]
    async fn finds_the_mod_and_puts_everything_back() {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("minecraft/mods");
        std::fs::create_dir_all(&mods).unwrap();
        for i in 0..6 {
            std::fs::write(mods.join(format!("m{i}.jar")), b"x").unwrap();
        }
        std::fs::write(mods.join("old.jar.disabled"), b"x").unwrap();
        let c = ContentManager::new(dir.path().into(), dir.path().join("minecraft"));
        c.bisect_start(false).await.unwrap();
        loop {
            let s = c.bisect_state().await.unwrap();
            if s.found.is_some() {
                assert_eq!(s.found.unwrap(), vec!["m4.jar".to_string()]);
                break;
            }
            for f in &s.off {
                assert!(mods.join(format!("{f}.disabled")).is_file());
            }
            let broken = mods.join("m4.jar").is_file();
            c.bisect_answer(broken).await.unwrap();
        }
        c.bisect_finish(&names(&["m4.jar"])).await.unwrap();
        assert!(c.bisect_state().await.is_none());
        assert!(mods.join("m4.jar.disabled").is_file());
        for i in [0, 1, 2, 3, 5] {
            assert!(mods.join(format!("m{i}.jar")).is_file());
        }
        assert!(mods.join("old.jar.disabled").is_file());
        assert!(c.bisect_state().await.is_none());
    }

    #[tokio::test]
    async fn a_problem_without_mods_blames_none() {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("minecraft/mods");
        std::fs::create_dir_all(&mods).unwrap();
        for i in 0..5 {
            std::fs::write(mods.join(format!("m{i}.jar")), b"x").unwrap();
        }
        let c = ContentManager::new(dir.path().into(), dir.path().join("minecraft"));
        c.bisect_start(false).await.unwrap();
        for _ in 0..10 {
            if c.bisect_state().await.unwrap().found.is_some() {
                break;
            }
            c.bisect_answer(true).await.unwrap();
        }
        let s = c.bisect_state().await.unwrap();
        assert_eq!(s.found, Some(Vec::new()));
        // Every mod back on while the result is shown.
        assert!((0..5).all(|i| mods.join(format!("m{i}.jar")).is_file()));
    }

    #[tokio::test]
    async fn aerion_is_a_suspect_and_a_library_takes_its_users_off_at_the_end() {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("minecraft/mods");
        std::fs::create_dir_all(&mods).unwrap();
        std::fs::write(mods.join("a.jar"), b"x").unwrap();
        let c = ContentManager::new(dir.path().into(), dir.path().join("minecraft"));
        c.bisect_start(true).await.unwrap();
        let s = c.bisect_state().await.unwrap();
        assert!(s.start_on.contains(&AERION.to_string()));
        assert_eq!(
            skips_aerion(dir.path()),
            s.off.contains(&AERION.to_string())
        );
        // Aerion found: nothing in mods/ changes for it, and nothing goes off with it.
        assert!(!mods.join("@aerion").exists() && !mods.join("@aerion.disabled").exists());
        assert_eq!(
            c.bisect_finish(&names(&[AERION])).await.unwrap(),
            names(&[AERION])
        );
        assert!(mods.join("a.jar").is_file());
        assert!(!skips_aerion(dir.path()));
        assert!(c.bisect_guard().is_ok());

        // switched_off keeps users of a library off with it (what bisect_finish applies).
        let nodes = vec![node("lib", &[]), node("a", &["lib"])];
        assert_eq!(switched_off(&names(&["lib"]), &nodes).len(), 2);
    }

    #[test]
    fn round_counts() {
        assert_eq!(rounds_for(1), 0);
        assert_eq!(rounds_for(2), 1);
        assert_eq!(rounds_for(8), 3);
        assert_eq!(rounds_for(9), 4);
    }
}
