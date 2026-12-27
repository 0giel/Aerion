//! Worlds of an instance (`<game>/saves/<folder>`) and their zip backups
//! (`instances/<id>/.backups/worlds/<folder>__<millis>[_auto].zip`).

use std::path::{Path, PathBuf};

use serde::Serialize;

use crate::error::{Error, IoContext, Result};
use crate::util::archive::{ZipBuilder, extract_zip_prefix};
use crate::util::nbt;

/// Automatic backups kept per world (manual ones are never pruned).
const KEEP_AUTO: usize = 3;

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct WorldInfo {
    /// Folder name inside `saves/` (the identity).
    pub folder: String,
    /// `LevelName` from `level.dat`, or the folder name.
    pub name: String,
    /// Unix seconds.
    pub last_played: i64,
    pub size_bytes: u64,
    pub has_icon: bool,
}

#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct WorldBackup {
    pub file: String,
    pub world: String,
    /// Unix seconds.
    pub created: i64,
    pub size_bytes: u64,
    /// Made before mod updates or a version change.
    pub auto: bool,
}

/// A world folder name from the UI: one plain path segment.
pub fn check_folder(folder: &str) -> Result<()> {
    if folder.is_empty()
        || folder == "."
        || folder == ".."
        || folder.contains(['/', '\\', '\0'])
        || folder.contains(':')
    {
        return Err(Error::UnsafePath(folder.to_owned()));
    }
    Ok(())
}

/// The data packs in a world (`saves/<folder>/datapacks`): file and folder names.
pub fn world_datapacks(game_dir: &Path, folder: &str) -> Result<Vec<String>> {
    check_folder(folder)?;
    let dir = game_dir.join("saves").join(folder).join("datapacks");
    let Ok(read) = std::fs::read_dir(&dir) else {
        return Ok(Vec::new());
    };
    let mut names: Vec<String> = read
        .flatten()
        .filter_map(|e| e.file_name().to_str().map(str::to_owned))
        .collect();
    names.sort();
    Ok(names)
}

/// Puts a data pack from the instance's library (`datapacks/`, where installs go) into the chosen
/// worlds and takes it out of the others. `file` is the library name without `.disabled`. A world
/// loads it when it is next opened (or after `/reload`). Copies already in worlds are not updated
/// when the library's pack is.
pub fn set_datapack_worlds(game_dir: &Path, file: &str, worlds: &[String]) -> Result<()> {
    crate::util::fs::safe_file_name(file)?;
    for w in worlds {
        check_folder(w)?;
    }
    let library = game_dir.join("datapacks");
    let src = [library.join(file), library.join(format!("{file}.disabled"))]
        .into_iter()
        .find(|p| p.is_file())
        .ok_or_else(|| Error::NotADataPack(file.to_owned()))?;
    if !worlds.is_empty() {
        let ok = crate::util::archive::list_zip_entries(&src)
            .map(|names| names.iter().any(|n| n == "pack.mcmeta"))
            .unwrap_or(false);
        if !ok {
            return Err(Error::NotADataPack(file.to_owned()));
        }
    }
    let saves = game_dir.join("saves");
    for world in list_worlds(game_dir) {
        let dest = saves.join(&world.folder).join("datapacks").join(file);
        if worlds.contains(&world.folder) {
            if dest.is_file() {
                continue;
            }
            let dir = saves.join(&world.folder).join("datapacks");
            std::fs::create_dir_all(&dir).at(&dir)?;
            // Copied under another name first, so a world never sees half a file.
            let tmp = dir.join(format!(".{file}.copying"));
            std::fs::copy(&src, &tmp).at(&tmp)?;
            std::fs::rename(&tmp, &dest).at(&dest)?;
        } else if dest.is_file() {
            std::fs::remove_file(&dest).at(&dest)?;
        }
    }
    Ok(())
}

fn backups_dir(instance_dir: &Path) -> PathBuf {
    instance_dir
        .join(crate::paths::INSTANCE_BACKUPS)
        .join("worlds")
}

/// The world an instance's `join_world` setting points at, if it still exists.
pub fn resolve_join_world(game_dir: &Path, join_world: Option<&str>) -> Option<String> {
    let wanted = join_world?.trim();
    let worlds = list_worlds(game_dir);
    if wanted == "@last" {
        return worlds
            .into_iter()
            .max_by_key(|w| w.last_played)
            .map(|w| w.folder);
    }
    worlds
        .into_iter()
        .find(|w| w.folder == wanted)
        .map(|w| w.folder)
}

/// Worlds in `saves/`: folders with a `level.dat`.
pub fn count(game_dir: &Path) -> u32 {
    crate::util::fs::count_entries(&game_dir.join("saves"), |e| {
        e.path().join("level.dat").is_file()
    })
}

pub fn list_worlds(game_dir: &Path) -> Vec<WorldInfo> {
    let mut out: Vec<WorldInfo> = folders(game_dir)
        .into_iter()
        .filter_map(|path| {
            let Level { name, last_played } = level(&path)?;
            Some(WorldInfo {
                has_icon: path.join("icon.png").is_file(),
                size_bytes: crate::util::fs::dir_size_sync(&path),
                folder: path.file_name()?.to_string_lossy().into_owned(),
                name,
                last_played,
            })
        })
        .collect();
    out.sort_by_key(|w| std::cmp::Reverse(w.last_played));
    out
}

/// The folders in `saves/`, without a restore still being unpacked (see `restore`).
pub(crate) fn folders(game_dir: &Path) -> Vec<PathBuf> {
    std::fs::read_dir(game_dir.join("saves"))
        .into_iter()
        .flatten()
        .flatten()
        .filter(|e| !e.file_name().to_string_lossy().starts_with('.'))
        .map(|e| e.path())
        .collect()
}

/// What a world's `level.dat` says about it.
pub(crate) struct Level {
    /// `LevelName`, or the folder's name.
    pub name: String,
    /// Unix seconds.
    pub last_played: i64,
}

/// `None`: no world in this folder. A damaged `level.dat` still counts, by its file.
pub(crate) fn level(world: &Path) -> Option<Level> {
    let file = world.join("level.dat");
    let meta = file.metadata().ok()?;
    let tag = std::fs::read(&file)
        .ok()
        .and_then(|d| nbt::read_gzip(&d).ok());
    let data = tag.as_ref().and_then(|t| t.get("Data"));
    let name = data
        .and_then(|d| d.get("LevelName"))
        .and_then(nbt::Tag::as_str)
        .filter(|s| !s.trim().is_empty())
        .map(str::to_owned)
        .or_else(|| Some(world.file_name()?.to_string_lossy().into_owned()))?;
    let last_played = data
        .and_then(|d| d.get("LastPlayed"))
        .and_then(nbt::Tag::as_i64)
        .map(|ms| ms / 1000)
        .or_else(|| meta.modified().ok().map(crate::util::unix_secs))
        .unwrap_or(0);
    Some(Level { name, last_played })
}

fn parse_backup(path: &Path) -> Option<WorldBackup> {
    let file = path.file_name()?.to_str()?.to_owned();
    let stem = file.strip_suffix(".zip")?;
    let (stem, auto) = match stem.strip_suffix("_auto") {
        Some(s) => (s, true),
        None => (stem, false),
    };
    let (world, millis) = stem.rsplit_once("__")?;
    let millis: i64 = millis.parse().ok()?;
    Some(WorldBackup {
        world: world.to_owned(),
        created: millis / 1000,
        size_bytes: path.metadata().ok()?.len(),
        auto,
        file,
    })
}

/// Newest first.
pub fn list_backups(instance_dir: &Path) -> Vec<WorldBackup> {
    let mut out: Vec<WorldBackup> = std::fs::read_dir(backups_dir(instance_dir))
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| parse_backup(&e.path()))
        .collect();
    out.sort_by(|a, b| b.created.cmp(&a.created).then(b.file.cmp(&a.file)));
    out
}

/// Zip one world. Blocking: call from `spawn_blocking`.
pub fn backup_world(
    instance_dir: &Path,
    game_dir: &Path,
    folder: &str,
    auto: bool,
) -> Result<WorldBackup> {
    let dir = backups_dir(instance_dir);
    std::fs::create_dir_all(&dir).at(&dir)?;
    let millis = crate::util::now_millis();
    let name = format!("{folder}__{millis}{}.zip", if auto { "_auto" } else { "" });
    let path = dir.join(&name);
    zip_world(game_dir, folder, &path)?;
    if auto {
        prune_auto(instance_dir, folder);
    }
    parse_backup(&path).ok_or_else(|| Error::Invalid("backup name".into()))
}

/// Zip `saves/<folder>` to `dest` (entries under `<folder>/`), through a `.part` file.
/// Blocking.
pub fn zip_world(game_dir: &Path, folder: &str, dest: &Path) -> Result<()> {
    check_folder(folder)?;
    let src = game_dir.join("saves").join(folder);
    if !src.join("level.dat").is_file() {
        return Err(Error::Invalid(format!("world {folder} not found")));
    }
    let mut tmp = dest.as_os_str().to_owned();
    tmp.push(".part");
    let tmp = PathBuf::from(tmp);
    let mut zip = ZipBuilder::create(&tmp)?;
    // `session.lock` is held open by a running game and isn't needed to restore.
    zip.add_dir(folder, &src, &|p: &Path| {
        p.file_name().is_some_and(|n| n == "session.lock")
    })?;
    zip.finish()?;
    std::fs::rename(&tmp, dest).at(dest)
}

/// Where a backup of `world` made at `millis` lives (for backups brought from elsewhere,
/// e.g. the cloud). The folder is created.
pub fn backup_path(instance_dir: &Path, world: &str, millis: i64) -> Result<PathBuf> {
    check_folder(world)?;
    let dir = backups_dir(instance_dir);
    std::fs::create_dir_all(&dir).at(&dir)?;
    Ok(dir.join(format!("{world}__{millis}.zip")))
}

/// The newest change inside a world (`level.dat` is rewritten on every save), unix millis.
pub fn last_change(game_dir: &Path, folder: &str) -> Option<i64> {
    let m = game_dir
        .join("saves")
        .join(folder)
        .join("level.dat")
        .metadata()
        .ok()?
        .modified()
        .ok()?;
    let d = m.duration_since(std::time::UNIX_EPOCH).ok()?;
    i64::try_from(d.as_millis()).ok()
}

fn prune_auto(instance_dir: &Path, folder: &str) {
    let dir = backups_dir(instance_dir);
    for old in list_backups(instance_dir)
        .into_iter()
        .filter(|b| b.auto && b.world == folder)
        .skip(KEEP_AUTO)
    {
        let _ = std::fs::remove_file(dir.join(old.file));
    }
}

/// Automatic backup of every world (before mod updates or a version change).
pub fn backup_all(instance_dir: &Path, game_dir: &Path) -> Result<Vec<WorldBackup>> {
    list_worlds(game_dir)
        .iter()
        .map(|w| backup_world(instance_dir, game_dir, &w.folder, true))
        .collect()
}

/// Restore a backup into `saves/<world>`. The current state of that world is backed up first
/// (automatic backup), so a restore can itself be undone.
pub fn restore(instance_dir: &Path, game_dir: &Path, file: &str) -> Result<String> {
    let path = backups_dir(instance_dir).join(file);
    let backup = parse_backup(&path)
        .filter(|_| path.is_file() && !file.contains(['/', '\\']))
        .ok_or_else(|| Error::Invalid(format!("unknown backup {file}")))?;
    check_folder(&backup.world)?;
    let saves = game_dir.join("saves");
    let target = saves.join(&backup.world);
    // Unpacked beside it first: a broken archive (or a failed download) leaves the world as it
    // was, and no empty folder that the game would list as a world.
    let fresh = saves.join(format!(".{}.restoring", backup.world));
    if fresh.exists() {
        std::fs::remove_dir_all(&fresh).at(&fresh)?;
    }
    std::fs::create_dir_all(&fresh).at(&fresh)?;
    if let Err(e) = extract_zip_prefix(&path, &format!("{}/", backup.world), &fresh) {
        let _ = std::fs::remove_dir_all(&fresh);
        return Err(e);
    }
    if target.join("level.dat").is_file() {
        backup_world(instance_dir, game_dir, &backup.world, true)?;
    }
    if target.exists() {
        std::fs::remove_dir_all(&target).at(&target)?;
    }
    std::fs::rename(&fresh, &target).at(&target)?;
    Ok(backup.world)
}

/// Restore a backup beside the current world, as a new one: folder and in-game name get
/// ` (<label>)` (a number on top if that is taken), so an old state can be looked at without
/// touching the world. Returns the new folder.
pub fn restore_copy(
    instance_dir: &Path,
    game_dir: &Path,
    file: &str,
    label: &str,
) -> Result<String> {
    let path = backups_dir(instance_dir).join(file);
    let backup = parse_backup(&path)
        .filter(|_| path.is_file() && !file.contains(['/', '\\']))
        .ok_or_else(|| Error::Invalid(format!("unknown backup {file}")))?;
    check_folder(&backup.world)?;
    let label: String = label
        .chars()
        .map(|c| {
            if matches!(c, '/' | '\\' | ':' | '\0') {
                '.'
            } else {
                c
            }
        })
        .collect();
    let saves = game_dir.join("saves");
    let mut folder = format!("{} ({label})", backup.world);
    let mut n = 2;
    while saves.join(&folder).exists() {
        folder = format!("{} ({label}) {n}", backup.world);
        n += 1;
    }
    check_folder(&folder)?;
    let target = saves.join(&folder);
    std::fs::create_dir_all(&target).at(&target)?;
    if let Err(e) = extract_zip_prefix(&path, &format!("{}/", backup.world), &target) {
        let _ = std::fs::remove_dir_all(&target);
        return Err(e);
    }
    // The game lists worlds by this name: without it both would look the same.
    let _ = rename_level(&target.join("level.dat"), &label);
    Ok(folder)
}

/// Add ` (<label>)` to the world's `LevelName` in `level.dat`.
fn rename_level(level: &Path, label: &str) -> Result<()> {
    use std::io::Write;
    let data = std::fs::read(level).at(level)?;
    let mut root = nbt::read_gzip(&data)?;
    let nbt::Tag::Compound(top) = &mut root else {
        return Err(Error::Invalid("level.dat".into()));
    };
    let Some((_, nbt::Tag::Compound(fields))) = top.iter_mut().find(|(k, _)| k == "Data") else {
        return Err(Error::Invalid("level.dat".into()));
    };
    match fields.iter_mut().find(|(k, _)| k == "LevelName") {
        Some((_, nbt::Tag::String(name))) => *name = format!("{name} ({label})"),
        _ => return Ok(()),
    }
    let mut gz = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::default());
    gz.write_all(&nbt::write(&root)).at(level)?;
    let bytes = gz.finish().at(level)?;
    let tmp = level.with_extension("dat_new");
    std::fs::write(&tmp, bytes).at(&tmp)?;
    std::fs::rename(&tmp, level).at(level)
}

pub fn delete_backup(instance_dir: &Path, file: &str) -> Result<()> {
    if file.contains(['/', '\\']) || !file.ends_with(".zip") {
        return Err(Error::UnsafePath(file.to_owned()));
    }
    let path = backups_dir(instance_dir).join(file);
    std::fs::remove_file(&path).at(&path)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn pack(path: &Path, mcmeta: bool) {
        let mut z = ZipBuilder::create(path).unwrap();
        if mcmeta {
            z.add_bytes(
                "pack.mcmeta",
                br#"{"pack":{"pack_format":1,"description":"t"}}"#,
            )
            .unwrap();
        }
        z.add_bytes("data/t/function/a.mcfunction", b"say hi")
            .unwrap();
        z.finish().unwrap();
    }

    #[test]
    fn datapacks_go_into_chosen_worlds_only() {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path();
        for name in ["A", "B"] {
            let world = game.join("saves").join(name);
            std::fs::create_dir_all(&world).unwrap();
            std::fs::write(world.join("level.dat"), b"x").unwrap();
        }
        std::fs::create_dir_all(game.join("datapacks")).unwrap();
        pack(&game.join("datapacks/p.zip"), true);
        // Into A, whose datapacks folder doesn't exist yet.
        set_datapack_worlds(game, "p.zip", &["A".into()]).unwrap();
        assert_eq!(world_datapacks(game, "A").unwrap(), vec!["p.zip"]);
        assert!(world_datapacks(game, "B").unwrap().is_empty());
        // Moved to B: taken out of A.
        set_datapack_worlds(game, "p.zip", &["B".into()]).unwrap();
        assert!(world_datapacks(game, "A").unwrap().is_empty());
        assert_eq!(world_datapacks(game, "B").unwrap(), vec!["p.zip"]);
        // A switched-off library entry still works.
        std::fs::rename(
            game.join("datapacks/p.zip"),
            game.join("datapacks/p.zip.disabled"),
        )
        .unwrap();
        set_datapack_worlds(game, "p.zip", &["A".into(), "B".into()]).unwrap();
        assert_eq!(world_datapacks(game, "A").unwrap(), vec!["p.zip"]);
        set_datapack_worlds(game, "p.zip", &[]).unwrap();
        assert!(world_datapacks(game, "A").unwrap().is_empty());
    }

    #[test]
    fn datapack_names_and_contents_are_checked() {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path();
        std::fs::create_dir_all(game.join("saves/A")).unwrap();
        std::fs::write(game.join("saves/A/level.dat"), b"x").unwrap();
        std::fs::create_dir_all(game.join("datapacks")).unwrap();
        pack(&game.join("datapacks/mod.jar"), false);
        assert!(matches!(
            set_datapack_worlds(game, "mod.jar", &["A".into()]),
            Err(Error::NotADataPack(_))
        ));
        assert!(set_datapack_worlds(game, "../x.zip", &["A".into()]).is_err());
        pack(&game.join("datapacks/p.zip"), true);
        assert!(set_datapack_worlds(game, "p.zip", &["../A".into()]).is_err());
        assert!(world_datapacks(game, "..").is_err());
        assert!(!game.join("saves/A/datapacks/mod.jar").exists());
    }

    #[test]
    fn join_world_setting_finds_existing_worlds_only() {
        let dir = tempfile::tempdir().unwrap();
        for name in ["Old", "New"] {
            let world = dir.path().join("saves").join(name);
            std::fs::create_dir_all(&world).unwrap();
            std::fs::write(world.join("level.dat"), b"x").unwrap();
        }
        assert_eq!(resolve_join_world(dir.path(), None), None);
        assert_eq!(
            resolve_join_world(dir.path(), Some("Old")).as_deref(),
            Some("Old")
        );
        assert_eq!(resolve_join_world(dir.path(), Some("Gone")), None);
        assert!(resolve_join_world(dir.path(), Some("@last")).is_some());
    }
    use std::io::Write;

    fn level_dat(name: &str) -> Vec<u8> {
        let root = nbt::Tag::Compound(vec![(
            "Data".into(),
            nbt::Tag::Compound(vec![
                ("LevelName".into(), nbt::Tag::String(name.into())),
                ("LastPlayed".into(), nbt::Tag::Long(1_700_000_000_000)),
            ]),
        )]);
        let mut gz = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::fast());
        gz.write_all(&nbt::write(&root)).unwrap();
        gz.finish().unwrap()
    }

    #[test]
    fn restore_copy_keeps_the_world_and_renames_the_copy() {
        let dir = tempfile::tempdir().unwrap();
        let (inst, game) = (dir.path().join("inst"), dir.path().join("game"));
        let w = game.join("saves/Świat");
        std::fs::create_dir_all(&w).unwrap();
        std::fs::write(w.join("level.dat"), level_dat("Mój świat")).unwrap();
        let b = backup_world(&inst, &game, "Świat", false).unwrap();
        std::fs::write(w.join("level.dat"), level_dat("Zmieniony")).unwrap();
        let first = restore_copy(&inst, &game, &b.file, "18.12.2026 14:20").unwrap();
        assert_eq!(first, "Świat (18.12.2026 14.20)");
        let second = restore_copy(&inst, &game, &b.file, "18.12.2026 14:20").unwrap();
        assert_eq!(second, "Świat (18.12.2026 14.20) 2");
        let names: Vec<_> = list_worlds(&game).into_iter().map(|w| w.name).collect();
        assert!(names.contains(&"Zmieniony".to_owned()));
        assert!(names.contains(&"Mój świat (18.12.2026 14.20)".to_owned()));
    }

    #[test]
    fn list_backup_restore() {
        let dir = tempfile::tempdir().unwrap();
        let (inst, game) = (dir.path().join("inst"), dir.path().join("game"));
        let w = game.join("saves/Świat 1");
        std::fs::create_dir_all(w.join("region")).unwrap();
        std::fs::write(w.join("level.dat"), level_dat("Mój świat")).unwrap();
        std::fs::write(w.join("region/r.0.0.mca"), b"blocks").unwrap();
        std::fs::write(w.join("session.lock"), b"x").unwrap();

        let worlds = list_worlds(&game);
        assert_eq!(worlds.len(), 1);
        assert_eq!(
            (worlds[0].name.as_str(), worlds[0].last_played),
            ("Mój świat", 1_700_000_000)
        );

        let b = backup_world(&inst, &game, "Świat 1", false).unwrap();
        assert!(!b.auto);
        std::fs::write(w.join("region/r.0.0.mca"), b"griefed").unwrap();
        assert_eq!(restore(&inst, &game, &b.file).unwrap(), "Świat 1");
        assert_eq!(
            std::fs::read(w.join("region/r.0.0.mca")).unwrap(),
            b"blocks"
        );
        // The griefed state was saved automatically before restoring.
        assert!(list_backups(&inst).iter().any(|x| x.auto));

        for _ in 0..5 {
            std::thread::sleep(std::time::Duration::from_millis(3));
            backup_all(&inst, &game).unwrap();
        }
        let all = list_backups(&inst);
        assert_eq!(all.iter().filter(|x| x.auto).count(), KEEP_AUTO);
        assert_eq!(all.iter().filter(|x| !x.auto).count(), 1);

        assert!(backup_world(&inst, &game, "../x", false).is_err());
        assert!(restore(&inst, &game, "../../etc.zip").is_err());
        delete_backup(&inst, &b.file).unwrap();
    }

    #[test]
    fn a_broken_backup_leaves_no_world_behind() {
        let dir = tempfile::tempdir().unwrap();
        let (inst, game) = (dir.path().join("inst"), dir.path().join("game"));
        std::fs::create_dir_all(game.join("saves")).unwrap();
        // What a failed download leaves: not a zip at all.
        let path = backup_path(&inst, "Zamek", 1_700_000_000_000).unwrap();
        std::fs::write(&path, br#"{"trashed": false}"#).unwrap();
        let file = path.file_name().unwrap().to_str().unwrap().to_owned();
        assert!(restore(&inst, &game, &file).is_err());
        let left: Vec<_> = std::fs::read_dir(game.join("saves")).unwrap().collect();
        assert!(left.is_empty(), "{left:?}");

        // A world that is there stays as it was.
        let w = game.join("saves/Zamek");
        std::fs::create_dir_all(&w).unwrap();
        std::fs::write(w.join("level.dat"), level_dat("Zamek")).unwrap();
        assert!(restore(&inst, &game, &file).is_err());
        assert!(w.join("level.dat").is_file());
        assert_eq!(std::fs::read_dir(game.join("saves")).unwrap().count(), 1);
    }
}
