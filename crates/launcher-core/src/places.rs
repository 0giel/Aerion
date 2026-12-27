//! Where the player was lately, over all instances: the newest worlds and the servers played on,
//! each with a picture of how it looked. The Start page is made of these.
//!
//! Only small files are read, so it stays quick with many instances: the newest worlds'
//! `level.dat`, the servers the Aerion mod noted (`aerion-recent.json`), the game's own server
//! list and the names in the picture folders.

use std::collections::{BTreeMap, HashMap};
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::history::PlayEntry;
use crate::instances::{servers, worlds};
use crate::util::java_uuid;

/// Where the Aerion mod keeps its pictures, in the game's folder.
const PICTURES: &str = "aerion-backgrounds";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "lowercase")]
pub enum PlaceKind {
    World,
    Server,
}

/// A picture of a place or an instance; [`view_file`] says where it is.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct View {
    /// `seen:`, `picture:`, `panorama:` or `shot:` and a file's name.
    pub name: String,
    /// When it was made (Unix seconds): the same name may get another picture.
    pub made: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct Place {
    pub instance_id: String,
    pub kind: PlaceKind,
    /// A world's folder or a server's address.
    pub key: String,
    pub name: String,
    /// Unix seconds.
    pub last_played: i64,
    /// How it looked last, taken by the Aerion mod.
    pub view: Option<View>,
}

/// What the Start page shows.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct StartPage {
    /// The newest first.
    pub places: Vec<Place>,
    /// By instance: a picture for places without their own.
    pub views: BTreeMap<String, View>,
}

/// `instances`: (id, game folder).
pub fn start_page(instances: &[(String, PathBuf)], plays: &[PlayEntry], max: usize) -> StartPage {
    let mut places = recent_worlds(instances, max);
    places.extend(recent_servers(instances, plays));
    places.sort_by_key(|p| std::cmp::Reverse(p.last_played));
    places.truncate(max);
    let dirs: HashMap<&str, &Path> = instances
        .iter()
        .map(|(id, dir)| (id.as_str(), dir.as_path()))
        .collect();
    for p in &mut places {
        p.view = dirs
            .get(p.instance_id.as_str())
            .and_then(|game| seen(game, p.kind, &p.key));
    }
    let views = instances
        .iter()
        .filter_map(|(id, game)| Some((id.clone(), instance_view(game)?)))
        .collect();
    StartPage { places, views }
}

/// The newest worlds of all instances. The files' times choose which few are opened.
fn recent_worlds(instances: &[(String, PathBuf)], max: usize) -> Vec<Place> {
    let mut found: Vec<(std::time::SystemTime, &str, PathBuf)> = instances
        .iter()
        .flat_map(|(id, game)| {
            worlds::folders(game)
                .into_iter()
                .filter_map(|w| Some((modified(&w.join("level.dat"))?, id.as_str(), w)))
        })
        .collect();
    found.sort_by_key(|(at, ..)| std::cmp::Reverse(*at));
    // A copied world is newer by its file than by the game: some spare ones are read too.
    found.truncate(max * 2);
    found
        .into_iter()
        .filter_map(|(_, id, path)| {
            let level = worlds::level(&path)?;
            Some(Place {
                instance_id: id.to_owned(),
                kind: PlaceKind::World,
                key: path.file_name()?.to_string_lossy().into_owned(),
                name: level.name,
                last_played: level.last_played,
                view: None,
            })
        })
        .collect()
}

/// The Aerion mod's list of the servers played on (`aerion-recent.json`).
#[derive(Debug, Default, Deserialize)]
struct Noted {
    #[serde(default)]
    servers: Vec<NotedServer>,
}

#[derive(Debug, Deserialize)]
struct NotedServer {
    name: String,
    ip: String,
    /// Unix milliseconds.
    at: i64,
}

/// Every server played on, once, in the instance it was last played with. The mod notes them with
/// their address; for games without it, the play history knows the host, and the address comes
/// from the game's list (a server that isn't there is left out: its port isn't known).
fn recent_servers(instances: &[(String, PathBuf)], plays: &[PlayEntry]) -> Vec<Place> {
    let mut newest: HashMap<String, Place> = HashMap::new();
    let mut add = |id: &str, name: &str, address: &str, at: i64| {
        let known = newest.get(&address.to_lowercase());
        if known.is_none_or(|k| k.last_played < at) {
            let place = Place {
                instance_id: id.to_owned(),
                kind: PlaceKind::Server,
                key: address.to_owned(),
                name: if name.trim().is_empty() {
                    address
                } else {
                    name
                }
                .to_owned(),
                last_played: at,
                view: None,
            };
            newest.insert(address.to_lowercase(), place);
        }
    };
    for (id, game) in instances {
        let saved = servers::list(game).unwrap_or_default();
        let saved_name = |address: &str| {
            saved
                .iter()
                .find(|s| s.address.eq_ignore_ascii_case(address))
                .map(|s| s.name.clone())
        };
        for s in noted(game) {
            let name = saved_name(&s.ip).unwrap_or(s.name);
            add(id, &name, &s.ip, s.at / 1000);
        }
        for play in plays.iter().filter(|p| &p.instance_id == id) {
            for host in &play.servers {
                if let Some(s) = saved.iter().find(|s| same_host(&s.address, &host.host)) {
                    add(
                        id,
                        &s.name,
                        &s.address,
                        play.start + play.secs.cast_signed(),
                    );
                }
            }
        }
    }
    newest.into_values().collect()
}

fn noted(game: &Path) -> Vec<NotedServer> {
    std::fs::read(game.join("aerion-recent.json"))
        .ok()
        .and_then(|b| serde_json::from_slice::<Noted>(&b).ok())
        .unwrap_or_default()
        .servers
}

/// `play.example.org:25566` is on the host `play.example.org`.
fn same_host(address: &str, host: &str) -> bool {
    let without_port = address.rsplit_once(':').map_or(address, |(h, _)| h);
    without_port.eq_ignore_ascii_case(host) || address.eq_ignore_ascii_case(host)
}

// --- pictures -----------------------------------------------------------------------------------

/// How a place looked last: the mod's picture, named after the place (`LastSeen.java`).
fn seen(game: &Path, kind: PlaceKind, key: &str) -> Option<View> {
    let key = match kind {
        PlaceKind::World => format!("world:{key}"),
        PlaceKind::Server => format!("server:{}", key.to_lowercase()),
    };
    view(game, format!("seen:{}.jpg", java_uuid(key.as_bytes())))
}

/// The best picture of an instance: one taken with the mod (no HUD on it), else a panorama, else
/// a screenshot; the newest of its kind. All of them are named after their date.
fn instance_view(game: &Path) -> Option<View> {
    let own = game.join(PICTURES);
    let sources = [
        ("picture", own.clone()),
        ("panorama", own.join("panoramas")),
        ("shot", game.join("screenshots")),
    ];
    sources.iter().find_map(|(kind, dir)| {
        let mut names: Vec<String> = std::fs::read_dir(dir)
            .ok()?
            .flatten()
            .map(|e| e.file_name().to_string_lossy().into_owned())
            .collect();
        names.sort_unstable_by(|a, b| b.cmp(a));
        names
            .into_iter()
            .find_map(|n| view(game, format!("{kind}:{n}")))
    })
}

fn view(game: &Path, name: String) -> Option<View> {
    let made = modified(&view_file(game, &name)?)?;
    Some(View {
        name,
        made: crate::util::unix_secs(made),
    })
}

/// The file of a [`View`]'s name; none when the name isn't one (it comes back from the page).
pub fn view_file(game: &Path, name: &str) -> Option<PathBuf> {
    let (kind, file) = name.split_once(':')?;
    if file.is_empty() || file.starts_with('.') || file.contains(['/', '\\', ':']) {
        return None;
    }
    let is = |ext: &str| {
        Path::new(file)
            .extension()
            .is_some_and(|e| e.eq_ignore_ascii_case(ext))
    };
    let own = game.join(PICTURES);
    let path = match kind {
        "seen" if is("jpg") => own.join("last").join(file),
        "picture" if is("png") => own.join(file),
        // The side the player was looking at.
        "panorama" => own
            .join("panoramas")
            .join(file)
            .join("screenshots/panorama_0.png"),
        "shot" if is("png") => game.join("screenshots").join(file),
        _ => return None,
    };
    path.is_file().then_some(path)
}

fn modified(path: &Path) -> Option<std::time::SystemTime> {
    path.metadata().ok()?.modified().ok()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::history::ServerTime;
    use crate::util::nbt::{self, Tag};

    fn put(path: &Path, data: &[u8]) {
        std::fs::create_dir_all(path.parent().unwrap()).unwrap();
        std::fs::write(path, data).unwrap();
    }

    fn gzip(data: &[u8]) -> Vec<u8> {
        use std::io::Write;
        let mut gz = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::fast());
        gz.write_all(data).unwrap();
        gz.finish().unwrap()
    }

    fn world(game: &Path, folder: &str, name: &str, last_played: i64) {
        let data = Tag::Compound(vec![
            ("LevelName".into(), Tag::String(name.into())),
            ("LastPlayed".into(), Tag::Long(last_played * 1000)),
        ]);
        let root = Tag::Compound(vec![("Data".into(), data)]);
        put(
            &game.join("saves").join(folder).join("level.dat"),
            &gzip(&nbt::write(&root)),
        );
    }

    fn played(id: &str, start: i64, secs: u64, host: &str) -> PlayEntry {
        PlayEntry {
            instance_id: id.into(),
            start,
            secs,
            servers: vec![ServerTime {
                host: host.into(),
                secs,
            }],
        }
    }

    #[test]
    fn newest_places_of_all_instances() {
        let dir = tempfile::tempdir().unwrap();
        let (a, b) = (dir.path().join("a"), dir.path().join("b"));
        world(&a, "Las", "Jesienny las", 500);
        world(&b, "Kopalnia", "Kopalnia", 100);
        servers::add(&b, "Moi", "play.example.org:25570").unwrap();
        let instances = [("a".to_owned(), a), ("b".to_owned(), b)];
        // The second host isn't in the game's list, so where to join is not known.
        let plays = [
            played("b", 200, 50, "play.example.org"),
            played("b", 900, 50, "gone.example.org"),
        ];
        let page = start_page(&instances, &plays, 5);
        let got: Vec<_> = page
            .places
            .iter()
            .map(|p| (p.name.as_str(), p.key.as_str(), p.last_played))
            .collect();
        assert_eq!(
            got,
            [
                ("Jesienny las", "Las", 500),
                ("Moi", "play.example.org:25570", 250),
                ("Kopalnia", "Kopalnia", 100)
            ]
        );
        assert_eq!(start_page(&instances, &plays, 1).places.len(), 1);
    }

    #[test]
    fn a_server_noted_by_the_mod_shows_once_with_its_newest_time() {
        let dir = tempfile::tempdir().unwrap();
        let (a, b) = (dir.path().join("a"), dir.path().join("b"));
        let note = |at: i64| {
            format!(r#"{{"servers":[{{"name":"Stary","ip":"mc.example.org","at":{at}}}]}}"#)
        };
        put(&a.join("aerion-recent.json"), note(100_000).as_bytes());
        put(&b.join("aerion-recent.json"), note(300_000).as_bytes());
        servers::add(&b, "Nowy", "MC.example.org").unwrap();
        let page = start_page(&[("a".into(), a), ("b".into(), b)], &[], 5);
        assert_eq!(page.places.len(), 1);
        let p = &page.places[0];
        assert_eq!(
            (p.instance_id.as_str(), p.name.as_str(), p.last_played),
            ("b", "Nowy", 300)
        );
    }

    #[test]
    fn pictures_of_places_and_instances() {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path().join("g");
        world(&game, "Nowy świat", "Nowy świat", 10);
        let pictures = game.join(PICTURES);
        // Java: UUID.nameUUIDFromBytes("world:Nowy świat".getBytes(UTF_8))
        let seen = format!("{}.jpg", java_uuid("world:Nowy świat".as_bytes()));
        put(&pictures.join("last").join(&seen), b"x");
        put(&game.join("screenshots/2026-01-01.png"), b"x");
        let instances = [("g".to_owned(), game.clone())];
        let page = start_page(&instances, &[], 5);
        assert_eq!(
            page.places[0].view.as_ref().unwrap().name,
            format!("seen:{seen}")
        );
        assert_eq!(page.views["g"].name, "shot:2026-01-01.png");
        // A panorama is better than a screenshot, the mod's own picture better than both.
        put(
            &pictures.join("panoramas/2026-02-01/screenshots/panorama_0.png"),
            b"x",
        );
        assert_eq!(instance_view(&game).unwrap().name, "panorama:2026-02-01");
        put(&pictures.join("2026-01-05.png"), b"x");
        put(&pictures.join("2026-01-07.png"), b"x");
        assert_eq!(instance_view(&game).unwrap().name, "picture:2026-01-07.png");
    }

    #[test]
    fn only_pictures_can_be_asked_for() {
        let dir = tempfile::tempdir().unwrap();
        let game = dir.path();
        put(&game.join("options.txt"), b"x");
        put(&game.join("screenshots/a.png"), b"x");
        assert!(view_file(game, "shot:a.png").is_some());
        for bad in [
            "shot:../options.txt",
            "shot:..\\a.png",
            "picture:options.txt",
            "seen:",
            "a.png",
            "panorama:..",
            "file:a.png",
        ] {
            assert!(view_file(game, bad).is_none(), "{bad}");
        }
    }
}
