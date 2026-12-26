//! The performance pack: a few well-known client-side optimisation mods that make the game run
//! faster without changing how it plays, installed together from Modrinth. Aerion's own list;
//! each mod is resolved for the instance's game version and loader when it is installed, so the
//! list never has to follow anyone's release schedule.

use std::collections::{HashMap, HashSet};
use std::path::Path;

use serde::Serialize;

use crate::loaders::LoaderKind;
use crate::mods::meta;

/// One mod of the pack.
#[derive(Debug, Clone, Copy)]
pub struct BoostMod {
    /// Modrinth project id (stable; the slug can change).
    pub project_id: &'static str,
    pub title: &'static str,
    /// Mod ids that count as "already there": the mod itself and its known forks.
    pub mod_ids: &'static [&'static str],
    /// Another mod of the pack (project id) this one runs on, in a recent version.
    pub needs: Option<&'static str>,
    /// Mod ids it can't run beside, or that already do its work: with one of them it stays out.
    pub conflicts: &'static [&'static str],
}

const SODIUM: &str = "AANobbMI";

/// The pack, most important first. Only mods that keep vanilla gameplay, have stable releases
/// and were checked in game together with the Aerion mod (its themed menus and inventories) on
/// 26.3 and 1.21.11. Left out: ModernFix (`nmDcB62a`), which has no Fabric build for these
/// versions. Measured on 26.4 (2026-12-26, four heavy scenes, repeated runs): Better Block Entities
/// about doubled the FPS in a hall of chests; Particle Core gave about a quarter more in smoke and
/// particles; Cull Fewer Leaves some 10 % among trees, keeping their look. No gain beyond the
/// spread between runs, so left out: Cull Leaves (also changes how trees look), BadOptimizations,
/// More Culling, Krypton, ScalableLux, Gnetum, Ixeris, ModernFix (mVUS), Slipstream.
pub const PACK: [BoostMod; 8] = [
    BoostMod {
        project_id: SODIUM,
        title: "Sodium",
        mod_ids: &["sodium", "embeddium", "rubidium"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "gvQqBUqZ",
        title: "Lithium",
        mod_ids: &["lithium", "canary", "radium"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "uXXizFIs",
        title: "FerriteCore",
        mod_ids: &["ferritecore"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "5ZwdcRci",
        title: "ImmediatelyFast",
        mod_ids: &["immediatelyfast"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "NNAgCjsB",
        title: "EntityCulling",
        mod_ids: &["entityculling"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "ONZm0H7Y",
        title: "Better Block Entities",
        mod_ids: &["betterblockentities"],
        needs: Some(SODIUM),
        conflicts: &[],
    },
    BoostMod {
        project_id: "RSeLon5O",
        title: "Particle Core",
        mod_ids: &["particle_core"],
        needs: None,
        conflicts: &[],
    },
    BoostMod {
        project_id: "alhWWxax",
        title: "Cull Fewer Leaves",
        mod_ids: &["cull-fewer-leaves"],
        needs: Some(SODIUM),
        // The game doesn't start with More Culling beside it.
        conflicts: &["moreculling", "cullleaves", "cull-less-leaves"],
    },
];

/// The pack is offered for these loaders (the ones every mod of the pack is built for).
pub fn supports(loader: LoaderKind) -> bool {
    matches!(loader, LoaderKind::Fabric | LoaderKind::Quilt)
}

/// One mod of the pack and whether the instance already has it.
#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BoostItem {
    pub project_id: String,
    pub title: String,
    pub present: bool,
    /// Already there, but to be brought up to date when this mod is added (project id).
    #[serde(skip)]
    pub renew: Option<String>,
}

/// The projects the launcher itself installed, and whether it may replace each with a newer
/// version (not one the player switched off or pinned).
pub type Recorded = HashMap<String, bool>;

/// What the install did, for the message shown afterwards.
#[derive(Debug, Clone, Default, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct BoostResult {
    /// Pack mods installed now (titles).
    pub added: Vec<String>,
    /// Pack mods that were already in the instance.
    pub present: Vec<String>,
    /// Pack mods with no release for this game version and loader yet.
    pub unavailable: Vec<String>,
}

/// Mod ids found in the jars of `mods_dir`, switched off ones included: a mod the player turned
/// off is their choice, not something to install again. Bundled (nested) ids count too.
pub fn present_ids(mods_dir: &Path) -> HashSet<String> {
    let Ok(dir) = std::fs::read_dir(mods_dir) else {
        return HashSet::new();
    };
    dir.flatten()
        .filter(|e| {
            let name = e.file_name().to_string_lossy().to_ascii_lowercase();
            name.ends_with(".jar") || name.ends_with(".jar.disabled")
        })
        .filter_map(|e| meta::read(&e.path()))
        .flat_map(|m| m.ids.into_iter().chain(m.nested_ids))
        .collect()
}

/// The pack against the instance: which mods are there (by jar contents or by the launcher's
/// own record of installed projects). A mod that runs on another one is left out when that one is
/// there but not the launcher's to update (switched off, pinned, put in by hand): with a version
/// too old for it the game wouldn't start.
pub fn status(mods_dir: &Path, recorded: &Recorded) -> Vec<BoostItem> {
    let ids = present_ids(mods_dir);
    let present = |m: &BoostMod| {
        recorded.contains_key(m.project_id) || m.mod_ids.iter().any(|id| ids.contains(*id))
    };
    PACK.iter()
        .filter_map(|m| {
            let here = present(m);
            if !here && m.conflicts.iter().any(|id| ids.contains(*id)) {
                return None;
            }
            let base = m
                .needs
                .filter(|_| !here)
                .and_then(|n| PACK.iter().find(|b| b.project_id == n))
                .filter(|b| present(b));
            if base.is_some_and(|b| recorded.get(b.project_id) != Some(&true)) {
                return None;
            }
            Some(BoostItem {
                project_id: m.project_id.into(),
                title: m.title.into(),
                present: here,
                renew: base.map(|b| b.project_id.into()),
            })
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    fn jar(dir: &Path, file: &str, fabric_json: &str) {
        let f = std::fs::File::create(dir.join(file)).unwrap();
        let mut zip = zip::ZipWriter::new(f);
        zip.start_file("fabric.mod.json", zip::write::SimpleFileOptions::default())
            .unwrap();
        zip.write_all(fabric_json.as_bytes()).unwrap();
        zip.finish().unwrap();
    }

    #[test]
    fn finds_pack_mods_by_jar_contents_forks_and_records() {
        let d = tempfile::tempdir().unwrap();
        // Installed by hand under an odd file name: still recognised by its mod id.
        jar(
            d.path(),
            "renderer.jar",
            r#"{"id":"sodium","version":"0.6"}"#,
        );
        // Switched off by the player: left alone.
        jar(
            d.path(),
            "lith.jar.disabled",
            r#"{"id":"lithium","version":"1"}"#,
        );
        // A fork counts as the mod.
        jar(d.path(), "x.jar", r#"{"id":"embeddium","version":"1"}"#);
        let recorded: Recorded = [("5ZwdcRci".to_string(), true)].into();
        let s = status(d.path(), &recorded);
        let present: Vec<&str> = s
            .iter()
            .filter(|i| i.present)
            .map(|i| i.title.as_str())
            .collect();
        assert_eq!(present, ["Sodium", "Lithium", "ImmediatelyFast"]);
        // Those that need a recent Sodium stay out: this one was put in by hand.
        let on_sodium = PACK.iter().filter(|m| m.needs.is_some()).count();
        assert_eq!(s.len(), PACK.len() - on_sodium);
    }

    #[test]
    fn a_mod_that_runs_on_sodium_brings_it_up_to_date_or_stays_out() {
        let d = tempfile::tempdir().unwrap();
        let bbe = |recorded: &Recorded| {
            status(d.path(), recorded)
                .into_iter()
                .find(|i| i.title == "Better Block Entities")
        };
        // No Sodium yet: the pack brings the newest one anyway.
        assert_eq!(bbe(&Recorded::new()).unwrap().renew, None);
        // The launcher's own: updated together.
        let own = Recorded::from([(SODIUM.to_string(), true)]);
        assert_eq!(bbe(&own).unwrap().renew.as_deref(), Some(SODIUM));
        // Pinned or switched off by the player: neither touched nor offered.
        assert!(bbe(&Recorded::from([(SODIUM.to_string(), false)])).is_none());
    }

    #[test]
    fn a_mod_is_not_offered_beside_one_it_breaks_with() {
        let d = tempfile::tempdir().unwrap();
        let leaves = || {
            status(d.path(), &Recorded::new())
                .iter()
                .any(|i| i.title == "Cull Fewer Leaves")
        };
        assert!(leaves());
        jar(d.path(), "mc.jar", r#"{"id":"moreculling","version":"1"}"#);
        assert!(!leaves());
    }

    #[test]
    fn nothing_found_in_a_missing_folder() {
        let s = status(Path::new("/nonexistent/mods"), &Recorded::new());
        assert!(s.iter().all(|i| !i.present));
    }

    #[test]
    fn offered_for_fabric_and_quilt_only() {
        assert!(supports(LoaderKind::Fabric));
        assert!(supports(LoaderKind::Quilt));
        assert!(!supports(LoaderKind::Forge));
        assert!(!supports(LoaderKind::Vanilla));
        assert!(!supports(LoaderKind::Horizon));
    }
}
