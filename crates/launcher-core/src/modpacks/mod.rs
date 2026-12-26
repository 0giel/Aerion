//! Modpacks: Modrinth `.mrpack`, CurseForge zip (`manifest.json`) and Aerion's own instance archive.

pub mod curseforge;
pub mod mrpack;
pub mod native;

use std::path::Path;

use serde::{Deserialize, Serialize};

use crate::error::{Error, Result};
use std::path::PathBuf;

use crate::Engine;
use crate::instances::launch::ensure_version;
use crate::instances::{Instance, InstanceManager, ModpackInfo, NewInstance};
use crate::loaders::LoaderKind;
use crate::mods::curseforge::CurseForge;
use crate::mods::model::ContentKind;
use crate::mods::modrinth::Modrinth;
use crate::progress::TaskCtx;
use crate::util::archive::{ZipBuilder, read_zip_entry};
use crate::util::fs::safe_join;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum PackFormat {
    Mrpack,
    Curseforge,
    Aerion,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ManualDownload {
    pub name: String,
    pub file_name: String,
    pub url: String,
    pub folder: String,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ImportResult {
    pub instance: Instance,
    /// Files whose authors disabled automatic downloads (CurseForge); the user must fetch them.
    pub manual_downloads: Vec<ManualDownload>,
}

#[derive(Debug, Clone, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ExportOptions {
    pub format: PackFormat,
    pub name: String,
    pub version: String,
    pub summary: Option<String>,
    /// Paths relative to the game directory to ship as overrides (`config`, `options.txt`, …).
    pub include: Vec<String>,
}

/// The new instance a pack is imported into; nothing about it comes from this computer.
fn pack_instance(
    name: String,
    game_version: String,
    loader: LoaderKind,
    loader_version: Option<String>,
) -> NewInstance {
    NewInstance {
        name,
        game_version,
        loader,
        loader_version,
        icon: None,
        group: None,
        game_dir: None,
        link_existing: false,
        aerion_mod: false,
        shared_options: false,
    }
}

/// The last steps of a platform pack: recognise its files (for updates), record where it came
/// from and install the mod loader.
async fn finish_platform_pack(
    engine: &Engine,
    instances: &InstanceManager,
    id: &str,
    info: ModpackInfo,
    modrinth: &Modrinth,
    curseforge: Option<&CurseForge>,
    ctx: &TaskCtx,
) -> Result<Instance> {
    let content = instances.content(id)?;
    content.identify(modrinth, curseforge).await?;
    let inst = instances.modify(id, |i| i.modpack = Some(info)).await?;
    ensure_version(engine, instances, &inst, ctx).await?;
    instances.get(id).await
}

/// The loader version a platform pack names: `None` for vanilla. Horizon has no place in these
/// formats, and the version is only known once the loader was installed.
fn exported_loader_version(inst: &Instance) -> Result<Option<String>> {
    match inst.loader {
        LoaderKind::Vanilla => Ok(None),
        LoaderKind::Horizon => Err(Error::Invalid(
            "Horizon instances can't be shared as this pack format (it has no Horizon)".into(),
        )),
        _ => inst.loader_version.clone().map(Some).ok_or_else(|| {
            Error::Invalid("start the instance once so the loader version is known".into())
        }),
    }
}

/// Write a platform pack: its index, the content files it can't link to, and the folders the
/// player chose to include, all under `overrides/`.
async fn write_pack(
    dest: &Path,
    index: (&'static str, Vec<u8>),
    files: Vec<(String, PathBuf)>,
    game_dir: PathBuf,
    include: Vec<String>,
) -> Result<()> {
    let dest = dest.to_path_buf();
    crate::util::blocking(move || -> Result<()> {
        let mut zip = ZipBuilder::create(&dest)?;
        zip.add_bytes(index.0, &index.1)?;
        for (name, path) in files {
            zip.add_file(&name, &path)?;
        }
        for rel in include {
            let content_folder = ContentKind::INSTALLABLE.iter().any(|k| k.folder() == rel);
            if excluded_from_export(&rel) || content_folder {
                continue;
            }
            let p = safe_join(&game_dir, &rel)?;
            if p.is_dir() {
                zip.add_dir(&format!("overrides/{rel}"), &p, &|x| {
                    x.file_name()
                        .is_some_and(|n| n.to_string_lossy().ends_with(".log"))
                })?;
            } else if p.is_file() {
                zip.add_file(&format!("overrides/{rel}"), &p)?;
            }
        }
        zip.finish()
    })
    .await
}

pub fn detect_format(path: &Path) -> Result<PackFormat> {
    if read_zip_entry(path, "modrinth.index.json")?.is_some() {
        return Ok(PackFormat::Mrpack);
    }
    if native::read_marker(path)?.is_some() {
        return Ok(PackFormat::Aerion);
    }
    if let Some(bytes) = read_zip_entry(path, "manifest.json")?
        && serde_json::from_slice::<serde_json::Value>(&bytes)
            .ok()
            .and_then(|v| {
                v.get("manifestType")
                    .and_then(|t| t.as_str())
                    .map(|t| t == "minecraftModpack")
            })
            .unwrap_or(false)
    {
        return Ok(PackFormat::Curseforge);
    }
    Err(Error::Invalid(
        "not a supported modpack (.mrpack, CurseForge zip or Aerion archive)".into(),
    ))
}

/// Program files in a pack that skip the checked downloads: a `.mrpack` lists its mods with
/// hashes from Modrinth or CurseForge, but files placed in its `overrides/` (a CurseForge pack
/// names that folder itself; in an Aerion archive it is `minecraft/`) are copied as they are. Shown to the player before importing,
/// so a pack from a stranger can't slip in a program unseen. Names relative to the game folder.
pub fn unverified_files(path: &Path) -> Result<Vec<String>> {
    const RISKY: [&str; 15] = [
        ".jar", ".exe", ".dll", ".so", ".dylib", ".jnilib", ".sh", ".bat", ".cmd", ".ps1", ".vbs",
        ".msi", ".command", ".py", ".js",
    ];
    let file = std::fs::File::open(path)
        .map_err(|e| Error::Invalid(format!("{}: {e}", path.display())))?;
    let mut zip = zip::ZipArchive::new(file).map_err(|e| Error::Invalid(e.to_string()))?;
    let mut prefixes = vec![
        "overrides/".to_owned(),
        "client-overrides/".to_owned(),
        "minecraft/".to_owned(),
    ];
    prefixes.extend(
        curseforge::read_manifest(path)
            .ok()
            .map(|m| m.overrides_prefix()),
    );
    let mut out = Vec::new();
    for i in 0..zip.len() {
        let Ok(f) = zip.by_index_raw(i) else { continue };
        // Names as unpacking sees them (`util/archive.rs`), so nothing gets past in between.
        let Ok(name) = f.name().map(|n| n.replace('\\', "/")) else {
            continue;
        };
        let Some(rel) = prefixes.iter().find_map(|p| name.strip_prefix(p.as_str())) else {
            continue;
        };
        let lower = rel.to_ascii_lowercase();
        if RISKY.iter().any(|ext| lower.ends_with(ext)) {
            out.push(rel.to_owned());
            if out.len() >= 200 {
                break;
            }
        }
    }
    Ok(out)
}

/// Entries in the game directory that are never exported.
pub fn excluded_from_export(rel: &str) -> bool {
    let first = rel.split('/').next().unwrap_or(rel);
    crate::instances::regenerated_by_game(first)
        || matches!(first, "screenshots" | "debug" | "quickPlay")
        || rel.ends_with(".log")
        || private_to_the_player(first)
}

/// What the Aerion mod keeps about the player in the game folder: where their bases are
/// (waypoints), the terrain they explored, their computer's window titles (and the desktop's
/// screen-share choices), pictures of their world. A shared instance never carries them.
fn private_to_the_player(first: &str) -> bool {
    matches!(
        first,
        "aerion-waypoints.json"
            | "aerion-map"
            | "aerion-mirrors.json"
            | "aerion-menu-world.png"
            | "aerion-backgrounds"
    )
}

#[cfg(test)]
mod export_tests {
    use super::*;

    #[test]
    fn lists_program_files_that_skip_the_checks() {
        use std::io::Write;
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("p.mrpack");
        let mut zip = zip::ZipWriter::new(std::fs::File::create(&path).unwrap());
        let o = zip::write::SimpleFileOptions::default();
        for name in [
            "modrinth.index.json",
            "overrides/config/a.json",
            "overrides/mods/evil.jar",
            "client-overrides/run.SH",
            "readme.txt",
        ] {
            zip.start_file(name, o).unwrap();
            zip.write_all(b"x").unwrap();
        }
        zip.finish().unwrap();
        assert_eq!(
            unverified_files(&path).unwrap(),
            vec!["mods/evil.jar".to_string(), "run.SH".to_string()]
        );
    }

    #[test]
    fn a_curseforge_pack_cant_hide_programs_in_a_folder_of_its_own() {
        use std::io::Write;
        let dir = tempfile::tempdir().unwrap();
        for folder in ["overrides", "stuff", "stuff/", "a/b"] {
            let path = dir.path().join("p.zip");
            let mut zip = zip::ZipWriter::new(std::fs::File::create(&path).unwrap());
            let o = zip::write::SimpleFileOptions::default();
            zip.start_file("manifest.json", o).unwrap();
            let manifest = serde_json::json!({
                "minecraft": { "version": "1.21.1", "modLoaders": [] },
                "manifestType": "minecraftModpack", "manifestVersion": 1,
                "name": "x", "files": [], "overrides": folder,
            });
            zip.write_all(manifest.to_string().as_bytes()).unwrap();
            let at = folder.trim_end_matches('/');
            zip.start_file(format!("{at}/mods/unknown.jar"), o).unwrap();
            zip.write_all(b"x").unwrap();
            zip.finish().unwrap();
            assert_eq!(
                unverified_files(&path).unwrap(),
                ["mods/unknown.jar"],
                "{folder}"
            );
        }
    }

    #[test]
    fn exports_leave_the_players_private_files_out() {
        for private in [
            "aerion-waypoints.json",
            "aerion-map/abc/minecraft_overworld/0.0.png",
            "aerion-mirrors.json",
            "aerion-menu-world.png",
            "aerion-backgrounds/panoramas/2026-12-15_23.25.06/screenshots/panorama_0.png",
        ] {
            assert!(excluded_from_export(private), "{private}");
        }
        for kept in [
            "config/sodium.json",
            "options.txt",
            "mods/a.jar",
            "servers.dat",
        ] {
            assert!(!excluded_from_export(kept), "{kept}");
        }
    }
}
