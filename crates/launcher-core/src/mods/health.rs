//! Checks a mods folder before launch, from each jar's own metadata: mods for another loader,
//! the same mod twice, missing or too old dependencies, declared conflicts and mods made for
//! another game version. Only certain problems are reported (see [`super::ranges`]).

use std::collections::{HashMap, HashSet};
use std::path::Path;

use serde::Serialize;

use super::meta::{self, Family, ModMeta, Requirement};
use super::ranges;
use crate::loaders::LoaderKind;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum IssueKind {
    /// Made for another loader (e.g. a Forge mod in a Fabric instance).
    WrongLoader,
    /// Another enabled jar provides the same mod.
    Duplicate,
    /// A required mod is not installed.
    MissingDependency,
    /// A required mod is installed in a version the mod doesn't accept.
    DependencyVersion,
    /// The mod declares it doesn't work with another installed mod.
    Conflict,
    /// Made for other Minecraft versions.
    WrongGameVersion,
}

#[derive(Debug, Clone, PartialEq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ModIssue {
    pub kind: IssueKind,
    /// The jar with the problem (in `mods/`).
    pub file: String,
    pub name: String,
    /// The other mod involved: the missing dependency's id, the conflicting or duplicate mod.
    pub other: Option<String>,
    /// The other mod's jar, when it is installed.
    pub other_file: Option<String>,
    /// What the mod asks for (a version range), as written by its author.
    pub required: Option<String>,
}

fn loads(loader: LoaderKind, family: Family) -> bool {
    match loader {
        LoaderKind::Fabric => family == Family::Fabric,
        LoaderKind::Quilt => matches!(family, Family::Fabric | Family::Quilt),
        LoaderKind::Forge => family == Family::Forge,
        // NeoForge still reads `mods.toml` on its first versions.
        LoaderKind::Neoforge => matches!(family, Family::NeoForge | Family::Forge),
        // No Java at all: neither Java mods nor a mod loader.
        LoaderKind::Vanilla | LoaderKind::Horizon => false,
    }
}

/// The readable mod jars of a folder by file name (without `.disabled`), sorted: the switched-on
/// ones, or the switched-off ones.
fn read_jars(mods_dir: &Path, enabled: bool) -> Vec<(String, ModMeta)> {
    let Ok(dir) = std::fs::read_dir(mods_dir) else {
        return Vec::new();
    };
    let mut jars: Vec<(String, ModMeta)> = dir
        .flatten()
        .filter_map(|e| {
            let name = e.file_name().to_string_lossy().into_owned();
            let file = match name.strip_suffix(".disabled") {
                Some(base) if !enabled => base.to_owned(),
                None if enabled => name,
                _ => return None,
            };
            file.to_ascii_lowercase()
                .ends_with(".jar")
                .then(|| meta::read(&e.path()).map(|m| (file, m)))
                .flatten()
        })
        .collect();
    jars.sort_by(|a, b| a.0.cmp(&b.0));
    jars
}

/// Every id a jar answers to: its own and those of the jars bundled in it.
fn ids(m: &ModMeta) -> impl Iterator<Item = &String> {
    m.ids.iter().chain(&m.nested_ids)
}

/// A jar and the name players know its mod by.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Related {
    pub file: String,
    pub name: String,
}

/// The enabled mods that stop working (the game refuses to start) once `file` is gone, with
/// those that need them in turn. `gone` are jars already on their way out.
pub fn dependents(
    mods_dir: &Path,
    loader: LoaderKind,
    file: &str,
    gone: &HashSet<String>,
) -> Vec<Related> {
    let mut left: Vec<(String, ModMeta)> = read_jars(mods_dir, true)
        .into_iter()
        .filter(|(f, m)| !gone.contains(f) && loads(loader, m.family))
        .collect();
    let Some(at) = left.iter().position(|(f, _)| f == file) else {
        return Vec::new();
    };
    let mut lost: HashSet<String> = ids(&left.remove(at).1).cloned().collect();
    let mut out = Vec::new();
    loop {
        // An id another jar still provides isn't lost.
        for (_, m) in &left {
            for id in ids(m) {
                lost.remove(id);
            }
        }
        let Some(at) = left
            .iter()
            .position(|(_, m)| m.depends.iter().any(|d| lost.contains(&d.id)))
        else {
            return out;
        };
        let (file, m) = left.remove(at);
        lost.extend(ids(&m).cloned());
        out.push(Related {
            file,
            name: m.display_name(),
        });
    }
}

/// The switched-off mods that `file` (itself switched off) needs to work, with what they need in
/// turn. `gone` are enabled jars on their way out, which satisfy nothing.
pub fn needs_enabled(
    mods_dir: &Path,
    loader: LoaderKind,
    file: &str,
    gone: &HashSet<String>,
) -> Vec<Related> {
    let on = read_jars(mods_dir, true);
    let off = read_jars(mods_dir, false);
    let (leaving, on): (Vec<_>, Vec<_>) = on.into_iter().partition(|(f, _)| gone.contains(f));
    let mut have: HashSet<String> = on
        .iter()
        .filter(|(_, m)| loads(loader, m.family))
        .flat_map(|(_, m)| ids(m).cloned())
        .collect();
    // Jars on their way out can be kept as well as switched-off ones turned on.
    let mut spare: Vec<(String, ModMeta)> = leaving
        .into_iter()
        .chain(off)
        .filter(|(_, m)| loads(loader, m.family))
        .collect();
    let mut out = Vec::new();
    let mut todo = match spare.iter().position(|(f, _)| f == file) {
        Some(at) => vec![spare.remove(at).1],
        None => on
            .into_iter()
            .filter(|(f, _)| f == file)
            .map(|(_, m)| m)
            .collect(),
    };
    while let Some(m) = todo.pop() {
        have.extend(ids(&m).cloned());
        for d in &m.depends {
            if have.contains(&d.id) || meta::provided_by_loader(&d.id) {
                continue;
            }
            if let Some(at) = spare.iter().position(|(_, s)| ids(s).any(|id| *id == d.id)) {
                let (file, s) = spare.remove(at);
                have.extend(ids(&s).cloned());
                out.push(Related {
                    file,
                    name: s.display_name(),
                });
                todo.push(s);
            }
        }
    }
    out
}

/// Check the enabled jars of `mods_dir` for an instance of `game_version` with `loader`.
pub fn check(mods_dir: &Path, game_version: &str, loader: LoaderKind) -> Vec<ModIssue> {
    check_without(mods_dir, game_version, loader, &HashSet::new())
}

/// [`check`], as if the jars in `gone` were already away.
pub fn check_without(
    mods_dir: &Path,
    game_version: &str,
    loader: LoaderKind,
    gone: &HashSet<String>,
) -> Vec<ModIssue> {
    let mut jars = read_jars(mods_dir, true);
    jars.retain(|(f, _)| !gone.contains(f));

    let mut issues = Vec::new();
    let issue = |kind, file: &str, m: &ModMeta| ModIssue {
        kind,
        file: file.to_owned(),
        name: m.display_name(),
        other: None,
        other_file: None,
        required: None,
    };

    // Wrong loader first: such jars are skipped by the game, so they satisfy nothing.
    let (usable, foreign): (Vec<_>, Vec<_>) = jars
        .into_iter()
        .partition(|(_, m)| loader == LoaderKind::Vanilla || loads(loader, m.family));
    for (file, m) in &foreign {
        issues.push(issue(IssueKind::WrongLoader, file, m));
    }

    // Who provides which id: the jars' own ids first (duplicates), bundled ones only satisfy.
    let mut own: HashMap<String, Vec<usize>> = HashMap::new();
    let mut provided: HashMap<String, usize> = HashMap::new();
    for (i, (_, m)) in usable.iter().enumerate() {
        for id in &m.ids {
            own.entry(id.clone()).or_default().push(i);
            provided.entry(id.clone()).or_insert(i);
        }
        for id in &m.nested_ids {
            provided.entry(id.clone()).or_insert(i);
        }
    }
    let mut dup_reported = HashSet::new();
    for owners in own.values() {
        if owners.len() < 2 || !dup_reported.insert(owners[0]) {
            continue;
        }
        let (first, fm) = &usable[owners[0]];
        for &o in &owners[1..] {
            let (file, m) = &usable[o];
            issues.push(ModIssue {
                other: Some(fm.display_name()),
                other_file: Some(first.clone()),
                ..issue(IssueKind::Duplicate, file, m)
            });
        }
    }

    let game = ranges::release(game_version);
    let req_text = |r: &Requirement| (!r.versions.is_empty()).then(|| r.versions.join(" || "));
    for (file, m) in &usable {
        for dep in &m.depends {
            if dep.id == "minecraft" {
                if let Some(g) = &game
                    && ranges::satisfies(g, &dep.versions) == Some(false)
                {
                    issues.push(ModIssue {
                        required: req_text(dep),
                        ..issue(IssueKind::WrongGameVersion, file, m)
                    });
                }
                continue;
            }
            if meta::provided_by_loader(&dep.id) {
                continue;
            }
            match provided.get(&dep.id) {
                None => issues.push(ModIssue {
                    other: Some(dep.id.clone()),
                    required: req_text(dep),
                    ..issue(IssueKind::MissingDependency, file, m)
                }),
                Some(&i) => {
                    let (other_file, other) = &usable[i];
                    // Versions are only compared for a jar's own ids (bundled ones vary).
                    let have = other
                        .ids
                        .contains(&dep.id)
                        .then(|| other.version.as_deref().and_then(ranges::numeric))
                        .flatten();
                    if let Some(v) = have
                        && ranges::satisfies(&v, &dep.versions) == Some(false)
                    {
                        issues.push(ModIssue {
                            other: Some(other.display_name()),
                            other_file: Some(other_file.clone()),
                            required: req_text(dep),
                            ..issue(IssueKind::DependencyVersion, file, m)
                        });
                    }
                }
            }
        }
        for br in &m.breaks {
            let Some(&i) = own.get(&br.id).and_then(|o| o.first()) else {
                continue;
            };
            let (other_file, other) = &usable[i];
            if other_file == file {
                continue;
            }
            let matches = if br.versions.is_empty() {
                Some(true)
            } else {
                other
                    .version
                    .as_deref()
                    .and_then(ranges::numeric)
                    .and_then(|v| ranges::satisfies(&v, &br.versions))
            };
            if matches == Some(true) {
                issues.push(ModIssue {
                    other: Some(other.display_name()),
                    other_file: Some(other_file.clone()),
                    required: req_text(br),
                    ..issue(IssueKind::Conflict, file, m)
                });
            }
        }
    }
    issues.sort_by(|a, b| {
        a.file
            .cmp(&b.file)
            .then((a.kind as u8).cmp(&(b.kind as u8)))
    });
    issues
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::mods::meta::tests::jar;

    #[test]
    fn finds_the_usual_problems() {
        let dir = tempfile::tempdir().unwrap();
        let d = dir.path();
        jar(
            d,
            "fabric-api.jar",
            &[(
                "fabric.mod.json",
                r#"{"id":"fabric-api","version":"0.165.0+26.3","depends":{"minecraft":"~26.3"}}"#,
            )],
        );
        jar(
            d,
            "sodium-0.6.jar",
            &[(
                "fabric.mod.json",
                r#"{"id":"sodium","name":"Sodium","version":"0.6.1+mc26.3","depends":{"minecraft":"26.3","fabric-api":"*"}}"#,
            )],
        );
        jar(
            d,
            "sodium-old.jar",
            &[(
                "fabric.mod.json",
                r#"{"id":"sodium","name":"Sodium","version":"0.5.0","depends":{"minecraft":"1.21.1"}}"#,
            )],
        );
        jar(
            d,
            "iris.jar",
            &[(
                "fabric.mod.json",
                r#"{"id":"iris","name":"Iris","version":"1.8","depends":{"sodium":">=0.7","cloth-config":"*"},"breaks":{"optifabric":"*"}}"#,
            )],
        );
        jar(
            d,
            "optifabric.jar",
            &[("fabric.mod.json", r#"{"id":"optifabric","version":"1.0"}"#)],
        );
        jar(
            d,
            "create.jar",
            &[(
                "META-INF/neoforge.mods.toml",
                "[[mods]]\nmodId=\"create\"\ndisplayName=\"Create\"\n",
            )],
        );
        jar(d, "library.jar", &[("readme.txt", "not a mod")]);
        std::fs::write(d.join("disabled.jar.disabled"), b"x").unwrap();

        let issues = check(d, "26.3", LoaderKind::Fabric);
        let has = |kind, file: &str| issues.iter().any(|i| i.kind == kind && i.file == file);
        assert!(has(IssueKind::WrongLoader, "create.jar"));
        assert!(has(IssueKind::Duplicate, "sodium-old.jar"));
        assert!(has(IssueKind::WrongGameVersion, "sodium-old.jar"));
        assert!(has(IssueKind::MissingDependency, "iris.jar"));
        assert!(has(IssueKind::DependencyVersion, "iris.jar"));
        assert!(has(IssueKind::Conflict, "iris.jar"));
        assert!(!has(IssueKind::WrongGameVersion, "sodium-0.6.jar"));
        let missing = issues
            .iter()
            .find(|i| i.kind == IssueKind::MissingDependency)
            .unwrap();
        assert_eq!(missing.other.as_deref(), Some("cloth-config"));
        // Nothing else: builtins and bundled ids are satisfied, unknown jars ignored.
        assert_eq!(issues.len(), 6, "{issues:#?}");
    }

    #[test]
    fn snapshots_are_not_judged() {
        let dir = tempfile::tempdir().unwrap();
        jar(
            dir.path(),
            "a.jar",
            &[(
                "fabric.mod.json",
                r#"{"id":"a","depends":{"minecraft":"~26.3"}}"#,
            )],
        );
        assert!(check(dir.path(), "26.4-snapshot-6", LoaderKind::Fabric).is_empty());
    }

    #[test]
    fn finds_what_falls_with_a_mod_and_what_it_needs() {
        let dir = tempfile::tempdir().unwrap();
        let d = dir.path();
        let add = |file: &str, json: &str| jar(d, file, &[("fabric.mod.json", json)]);
        add("api.jar", r#"{"id":"fabric-api","provides":["fabric"]}"#);
        add(
            "sodium.jar",
            r#"{"id":"sodium","name":"Sodium","depends":{"fabric":"*"}}"#,
        );
        add(
            "iris.jar",
            r#"{"id":"iris","name":"Iris","depends":{"sodium":"*","minecraft":"*"}}"#,
        );
        add("zoom.jar", r#"{"id":"zoom","name":"Zoom"}"#);
        let names = |v: Vec<Related>| v.into_iter().map(|r| r.name).collect::<Vec<_>>();
        let none = HashSet::new();
        let fabric = LoaderKind::Fabric;
        assert_eq!(names(dependents(d, fabric, "sodium.jar", &none)), ["Iris"]);
        assert_eq!(
            names(dependents(d, fabric, "api.jar", &none)),
            ["Sodium", "Iris"]
        );
        assert!(dependents(d, fabric, "zoom.jar", &none).is_empty());
        let gone: HashSet<String> = ["iris.jar".to_owned()].into();
        assert!(dependents(d, fabric, "sodium.jar", &gone).is_empty());

        // Switched off: Iris pulls Sodium back with it, whether off on disk or only on its way.
        std::fs::rename(d.join("iris.jar"), d.join("iris.jar.disabled")).unwrap();
        let leaving: HashSet<String> = ["sodium.jar".to_owned()].into();
        assert_eq!(
            names(needs_enabled(d, fabric, "iris.jar", &leaving)),
            ["Sodium"]
        );
        std::fs::rename(d.join("sodium.jar"), d.join("sodium.jar.disabled")).unwrap();
        assert_eq!(
            names(needs_enabled(d, fabric, "iris.jar", &none)),
            ["Sodium"]
        );

        // A jar on its way out counts as away.
        std::fs::rename(d.join("sodium.jar.disabled"), d.join("sodium.jar")).unwrap();
        let api: HashSet<String> = ["api.jar".to_owned()].into();
        assert!(check(d, "26.3", fabric).is_empty());
        let left = check_without(d, "26.3", fabric, &api);
        assert_eq!(left.len(), 1);
        assert_eq!(left[0].kind, IssueKind::MissingDependency);
    }
}
