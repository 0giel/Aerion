//! Answers the Aerion mod's requests about the running instance's mods (see
//! `launcher_core::aerion_mod::game_mods`): the game's menu searches, installs and switches
//! through the launcher, which keeps the list of what is installed. Mods the game has loaded are
//! never touched while it runs; those changes wait and are applied by [`apply_waiting`].

use std::collections::{HashMap, HashSet};
use std::path::{Path, PathBuf};
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

use launcher_core::aerion_mod::game_mods::{self as protocol, Request};
use launcher_core::aerion_mod::handover;
use launcher_core::mods::content::{ContentEntry, ContentManager};
use launcher_core::mods::health::{self, Related};
use launcher_core::mods::model::*;
use launcher_core::mods::pending::{PendingAction, leaving};
use launcher_core::{Error, Result, TaskCtx};
use serde_json::{Value, json};
use tauri::{AppHandle, Manager};
use tokio_util::sync::CancellationToken;

use crate::commands::mods::{apply_to_instance, make_plan};
use crate::state::AppState;

const PAGE: u32 = 20;

/// Answer the game until it exits. A request is looked for four times a second: a small empty
/// folder, only while a game runs.
pub async fn serve(app: AppHandle, instance_id: String, exited: CancellationToken) {
    let dir = protocol::dir(&app.state::<AppState>().paths, &instance_id);
    let mut tick = tokio::time::interval(Duration::from_millis(250));
    tick.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
    loop {
        tokio::select! {
            () = exited.cancelled() => return,
            _ = tick.tick() => {}
        }
        let look = dir.clone();
        let found = launcher_core::util::blocking(move || Ok(protocol::take(&look)))
            .await
            .unwrap_or_default();
        for (id, request) in found {
            let (app, dir, instance) = (app.clone(), dir.clone(), instance_id.clone());
            tauri::async_runtime::spawn(async move {
                let done = match request {
                    Some(r) => handle(&app, &instance, r).await,
                    None => Err(Error::Invalid("unreadable request".into())),
                };
                let body = done.unwrap_or_else(|e| {
                    tracing::warn!(error = %e, "a mod request from the game failed");
                    json!({ "error": e.info().code })
                });
                // The game may be gone by now, and its folder with it.
                if dir.is_dir()
                    && let Err(e) = protocol::reply(&dir, &id, &body)
                {
                    tracing::warn!(error = %e, "couldn't answer the game");
                }
            });
        }
    }
}

/// Apply what waited for the game to close. Called after it exits and before it starts; a change
/// that can't be made is logged and the game starts as it is.
pub async fn apply_waiting(app: &AppHandle, instance_id: &str, ctx: &TaskCtx) {
    let state = app.state::<AppState>();
    let _one = state.game_mods.lock().await;
    let done: Result<()> = async {
        let updates = state
            .instances
            .content(instance_id)?
            .apply_pending()
            .await?;
        if !updates.is_empty() {
            apply_to_instance(app, instance_id, &updates, false, ctx).await?;
        }
        Ok(())
    }
    .await;
    if let Err(e) = done {
        tracing::warn!(error = %e, "couldn't apply the mod changes made in the game");
    }
}

async fn handle(app: &AppHandle, id: &str, request: Request) -> Result<Value> {
    if request == Request::Ping {
        return Ok(json!({}));
    }
    // The chat needs nothing of the instance, and never waits behind a mod install.
    if crate::game_chat::handles(&request) {
        return crate::game_chat::handle(app, request).await;
    }
    let state = app.state::<AppState>();
    let content = state.instances.content(id)?;
    // Everything but searching reads and writes the list of what is installed: one at a time,
    // or a slow one would save an old list over a newer one.
    let _one = match request {
        Request::Search { .. }
        | Request::Describe { .. }
        | Request::Versions { .. }
        | Request::Skins { .. }
        | Request::ApplySkin { .. }
        | Request::SetCape { .. }
        | Request::Accounts
        | Request::UseAccount { .. }
        | Request::CloudWorlds
        | Request::CloudSetWorld { .. }
        | Request::CloudConnect
        | Request::CloudBackups
        | Request::CloudHistory { .. }
        | Request::CloudOverview
        | Request::CloudSetEvery { .. }
        | Request::CloudRestore { .. } => None,
        _ => Some(state.game_mods.lock().await),
    };
    match request {
        Request::List => list(app, id, &content).await,
        Request::Check => {
            check(app, id, &content).await?;
            list(app, id, &content).await
        }
        Request::Search {
            kind,
            query,
            offset,
        } => search(app, id, &content, kind, query, offset).await,
        Request::Describe { project } => describe(app, &project).await,
        Request::Versions { project } => versions(app, id, &project).await,
        Request::Skins { player } => crate::game_skins::list(app, &player).await,
        Request::ApplySkin { player, skin } => {
            crate::game_skins::apply(app, &player, skin.as_deref()).await
        }
        Request::SetCape { player, cape } => {
            crate::game_skins::cape(app, &player, cape.as_deref()).await
        }
        Request::Accounts => crate::game_skins::accounts(app).await,
        Request::UseAccount { account } => crate::game_skins::use_account(app, &account).await,
        Request::CloudWorlds => crate::commands::cloud::for_game(app, id).await,
        Request::CloudSetWorld { folder, on } => {
            crate::commands::cloud::set_world(&app.state::<AppState>(), id, &folder, on).await?;
            crate::commands::cloud::for_game(app, id).await
        }
        Request::CloudConnect => {
            crate::commands::cloud::connect(app).await?;
            crate::commands::cloud::for_game(app, id).await
        }
        Request::CloudBackups => crate::commands::cloud::backups_for_game(app).await,
        Request::CloudHistory { folder } => {
            crate::commands::cloud::history_for_game(app, id, &folder).await
        }
        Request::CloudOverview => crate::commands::cloud::overview_for_game(app, id).await,
        Request::CloudSetEvery { on } => {
            crate::commands::cloud::set_every(app, &app.state::<AppState>(), id, on).await?;
            crate::commands::cloud::for_game(app, id).await
        }
        Request::CloudRestore { backup, copy } => {
            crate::commands::cloud::restore_in_game(app, id, &backup, copy).await
        }
        Request::Install { kind, project } => install(app, id, &content, kind, &project).await,
        Request::Switch { file, on, also } => switch(app, id, &content, &file, on, also).await,
        Request::Remove { kind, file, also } => remove(app, id, &content, kind, &file, also).await,
        Request::Update { file } => {
            let waiting = content.pending().await;
            let found = state.content_updates.read().await.get(id).cloned();
            for u in found.unwrap_or_default() {
                let wanted = match &file {
                    Some(f) => *f == u.file_name,
                    // "All" leaves alone what the player chose to switch off or remove.
                    None => !waiting.iter().any(|c| c.file == u.file_name),
                };
                if u.kind == ContentKind::Mod && wanted {
                    let name = u.file_name.clone();
                    content
                        .set_pending(&name, Some(PendingAction::Update(Box::new(u))))
                        .await?;
                }
            }
            Ok(json!({}))
        }
        Request::CanHandOver => {
            let fits = state
                .games
                .replaceable(id)
                .is_some_and(|(_, memory, _)| handover::possible(memory));
            Ok(json!({ "can": fits && !state.tasks.running_for(id, "launch") }))
        }
        Request::HandOver {
            width,
            height,
            place,
        } => {
            let place = handover::takeover(place.as_deref());
            crate::commands::launch::hand_over(app, id, width, height, place).await?;
            Ok(json!({}))
        }
        Request::Undo { file } => {
            content.set_pending(&file, None).await?;
            Ok(json!({}))
        }
        // Answered above, before the instance is looked at.
        Request::Ping => Ok(json!({})),
        Request::ChatState { .. }
        | Request::ChatTalk { .. }
        | Request::ChatSend { .. }
        | Request::ChatAnswer { .. }
        | Request::ChatBlock { .. } => crate::game_chat::handle(app, request).await,
    }
}

async fn list(app: &AppHandle, id: &str, content: &ContentManager) -> Result<Value> {
    let state = app.state::<AppState>();
    let inst = state.instances.get(id).await?;
    let entries = content.scan().await?;
    let waiting = content.pending().await;
    let loaded = state.games.loaded_mods(id);
    let updates: HashMap<String, Option<String>> = state
        .content_updates
        .read()
        .await
        .get(id)
        .into_iter()
        .flatten()
        .filter(|u| u.kind == ContentKind::Mod)
        .map(|u| (u.file_name.clone(), Some(u.version.version_number.clone())))
        .collect();
    let mut items = Vec::new();
    for e in entries.iter().filter(|e| e.kind != ContentKind::DataPack) {
        let is_mod = e.kind == ContentKind::Mod;
        let pending = waiting.iter().find(|c| is_mod && c.file == e.file_name);
        items.push(json!({
            "file": e.file_name,
            "kind": e.kind,
            "title": e.title,
            "version": e.version_number,
            "enabled": e.enabled,
            "loaded": is_mod && loaded.contains(&e.file_name),
            "pending": pending.map(|c| c.action.name()),
            "update": is_mod.then(|| updates.get(&e.file_name).cloned().flatten()).flatten(),
            "project": e.project_id.as_ref().filter(|_| e.provider == Some(Provider::Modrinth)),
            "dependency": e.dependency,
            // CurseForge's terms don't allow keeping its pictures: those get a letter tile.
            "icon": (e.provider == Some(Provider::Modrinth))
                .then(|| icon(app, e.icon_url.as_deref()))
                .flatten(),
        }));
    }
    // What would go wrong at the next start, with the waiting changes made.
    let (mods, gone) = (content.folder(ContentKind::Mod), leaving(&waiting));
    let problems = launcher_core::util::blocking(move || {
        Ok(health::check_without(
            &mods,
            &inst.game_version,
            inst.loader,
            &gone,
        ))
    })
    .await?;
    Ok(json!({
        "items": items,
        "problems": problems,
        "changed": !waiting.is_empty() || state.games.mods_changed(id),
    }))
}

async fn check(app: &AppHandle, id: &str, content: &ContentManager) -> Result<()> {
    let state = app.state::<AppState>();
    let inst = state.instances.get(id).await?;
    let (mr, cf) = (state.modrinth().await, state.curseforge().await);
    content.identify(&mr, Some(&cf)).await?;
    let updates = content
        .check_updates(&mr, Some(&cf), &inst.game_version, inst.loader)
        .await?;
    crate::content_watch::store(app, id, updates).await;
    Ok(())
}

async fn search(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    kind: ContentKind,
    query: String,
    offset: u32,
) -> Result<Value> {
    let state = app.state::<AppState>();
    let inst = state.instances.get(id).await?;
    let query: String = query.trim().chars().take(100).collect();
    let page = state
        .modrinth()
        .await
        .search(&SearchQuery {
            sort: if query.is_empty() {
                SortOrder::Downloads
            } else {
                SortOrder::Relevance
            },
            query,
            kind,
            game_version: Some(inst.game_version),
            loader: Some(inst.loader),
            categories: Vec::new(),
            offset,
            limit: PAGE,
        })
        .await?;
    let installed = content.installed_projects().await;
    let hits: Vec<Value> = page
        .hits
        .iter()
        .map(|h| {
            json!({
                "project": h.id,
                "title": h.title,
                "description": h.description,
                "author": h.author,
                "downloads": h.downloads,
                "installed": installed.contains(&(Provider::Modrinth, h.id.clone())),
                "icon": icon(app, h.icon_url.as_deref()),
            })
        })
        .collect();
    Ok(json!({ "hits": hits, "total": page.total, "offset": page.offset }))
}

/// A Modrinth project's page for the game, as the launcher shows it: who made it, its details
/// beside the text, the description as blocks (see `aerion_mod::page`) and the gallery. Pictures
/// come as PNG files the game can load, with their size; one that can't be made is left out (its
/// words stay).
async fn describe(app: &AppHandle, project: &str) -> Result<Value> {
    use launcher_core::aerion_mod::page;
    let state = app.state::<AppState>();
    let p = state.modrinth().await.project(project).await?;
    let mut blocks = page::blocks(&p.body);
    let mut wanted = page::pictures(&blocks);
    let gallery: Vec<_> = p.gallery.iter().take(page::MAX_PICTURES).collect();
    wanted.extend(gallery.iter().map(|g| g.url.clone()));
    let made = pictures(app, wanted).await;
    for block in &mut blocks {
        block.r.retain_mut(|r| match r.img.take() {
            None => true,
            Some(src) => match made.get(&src) {
                Some((file, w, h)) => {
                    // The page's own size wins, kept in proportion.
                    let (pw, ph) = match (r.w, r.h) {
                        (0, 0) => (*w, *h),
                        (rw, 0) => (rw, rw * h / (*w).max(1)),
                        (0, rh) => (rh * w / (*h).max(1), rh),
                        (rw, rh) => (rw, rh),
                    };
                    r.img = Some(file.clone());
                    r.w = pw;
                    r.h = ph;
                    r.t.clear();
                    true
                }
                None => !r.t.trim().is_empty(),
            },
        });
    }
    blocks.retain(|b| b.k == "hr" || !b.r.is_empty());
    let gallery: Vec<Value> = gallery
        .iter()
        .filter_map(|g| {
            let (file, w, h) = made.get(&g.url)?;
            Some(json!({ "img": file, "w": w, "h": h, "title": g.title, "about": g.description }))
        })
        .collect();
    let versions = match p.game_versions.as_slice() {
        [] => None,
        [one] => Some(one.clone()),
        [first, .., last] => Some(format!("{last} – {first}")),
    };
    Ok(json!({
        "title": p.summary.title,
        "description": p.summary.description,
        "author": p.summary.author,
        "downloads": p.summary.downloads,
        "follows": p.summary.follows,
        "updated": p.summary.updated,
        "license": p.license.as_ref().map(|l| l.name.clone()),
        "url": p.summary.page_url,
        "icon": icon(app, p.summary.icon_url.as_deref()),
        "loaders": p.loaders,
        "gameVersions": versions,
        "client": p.client_side,
        "server": p.server_side,
        "links": p.links.iter().map(|l| json!({ "kind": l.kind, "url": l.url })).collect::<Vec<_>>(),
        "blocks": blocks,
        "gallery": gallery,
    }))
}

/// The project's versions that fit this instance, newest first.
async fn versions(app: &AppHandle, id: &str, project: &str) -> Result<Value> {
    let state = app.state::<AppState>();
    let inst = state.instances.get(id).await?;
    let loaders = launcher_core::mods::select::compatible_loaders(inst.loader, &inst.game_version);
    let list = state
        .modrinth()
        .await
        .versions(project, Some(&inst.game_version), &loaders)
        .await?;
    let out: Vec<Value> = list
        .iter()
        .take(50)
        .map(|v| {
            json!({
                "name": v.name,
                "number": v.version_number,
                "kind": v.kind,
                "published": v.published,
                "downloads": v.downloads,
            })
        })
        .collect();
    Ok(json!({ "versions": out, "game": inst.game_version, "loader": inst.loader.as_str() }))
}

/// Makes each picture a PNG in the image cache (at most 1000 px wide), several at once; the
/// answer maps the address to the file and its size. One that takes too long or isn't a
/// picture the game can draw (SVG) is left out.
async fn pictures(app: &AppHandle, urls: Vec<String>) -> HashMap<String, (String, u32, u32)> {
    let dir = app.state::<AppState>().paths.image_cache_dir().join("game");
    let turns = std::sync::Arc::new(tokio::sync::Semaphore::new(6));
    let mut jobs = tokio::task::JoinSet::new();
    for url in urls {
        let (dir, turns) = (dir.clone(), turns.clone());
        jobs.spawn(async move {
            let _turn = turns.acquire_owned().await.ok()?;
            let path = dir.join(format!(
                "page-{}.png",
                launcher_core::util::hash::sha1_hex(url.as_bytes())
            ));
            if !path.is_file() {
                let from = launcher_core::aerion_mod::page::raster(&url);
                let fetch = crate::protocols::fetch_image(&from);
                let bytes = tokio::time::timeout(std::time::Duration::from_secs(10), fetch)
                    .await
                    .ok()??;
                let to = path.clone();
                launcher_core::util::blocking(move || {
                    page_png(&bytes)
                        .ok_or(Error::UnsupportedImage)
                        .and_then(|png| launcher_core::util::fs::atomic_write_sync(&to, &png))
                })
                .await
                .ok()?;
            }
            let (w, h) = image::image_dimensions(&path).ok()?;
            Some((url, (launcher_core::paths::display_path(&path), w, h)))
        });
    }
    let mut out = HashMap::new();
    while let Some(done) = jobs.join_next().await {
        if let Ok(Some((url, made))) = done {
            out.insert(url, made);
        }
    }
    out
}

/// A picture from a page as a PNG at most 1000 px wide (an animation gives its first frame).
fn page_png(bytes: &[u8]) -> Option<Vec<u8>> {
    const WIDE: u32 = 1000;
    let mut reader = image::ImageReader::new(std::io::Cursor::new(bytes))
        .with_guessed_format()
        .ok()?;
    let mut limits = image::Limits::default();
    limits.max_image_width = Some(8192);
    limits.max_image_height = Some(8192);
    limits.max_alloc = Some(192 * 1024 * 1024);
    reader.limits(limits);
    let mut picture = reader.decode().ok()?;
    if picture.width() > WIDE {
        let h = (picture.height() as u64 * WIDE as u64 / picture.width() as u64).max(1) as u32;
        picture = picture.resize_exact(WIDE, h, image::imageops::FilterType::Triangle);
    }
    let mut out = std::io::Cursor::new(Vec::new());
    picture
        .into_rgba8()
        .write_to(&mut out, image::ImageFormat::Png)
        .ok()?;
    Some(out.into_inner())
}

/// Install a project and what it requires. Only new files are written: nothing the game has open
/// is replaced, so a mod it already has is updated instead (see [`Request::Update`]).
async fn install(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    kind: ContentKind,
    project: &str,
) -> Result<Value> {
    let state = app.state::<AppState>();
    // So a jar added by hand counts as the mod it is and isn't downloaded a second time.
    let _ = content.identify(&state.modrinth().await, None).await;
    let has = |p: &str, entries: &[ContentEntry]| {
        entries
            .iter()
            .any(|e| e.provider == Some(Provider::Modrinth) && e.project_id.as_deref() == Some(p))
    };
    if has(project, &content.entries().await) {
        return Ok(json!({ "installed": [], "already": true }));
    }
    let mut plan = make_plan(
        &state,
        id,
        Provider::Modrinth,
        project,
        None,
        kind,
        &HashSet::new(),
    )
    .await?;
    if kind != ContentKind::Mod {
        // A pack's dependencies are mods: they don't belong in its folder.
        plan.install.retain(|f| f.required_by.is_none());
    } else if let Some(missing) = plan.unavailable.first() {
        return Ok(json!({ "installed": [], "missing": missing.title }));
    }
    let folder = content.folder(kind);
    let mut main = None;
    let mut files = Vec::new();
    let mut keep = Vec::new();
    for f in std::mem::take(&mut plan.install) {
        let Some(name) = f.version.primary_file().map(|x| x.filename.clone()) else {
            continue;
        };
        launcher_core::util::fs::safe_file_name(&name)?;
        if f.required_by.is_none() {
            main = Some(name.clone());
        }
        files.push(name.clone());
        if folder.join(&name).exists() {
            continue;
        }
        if folder.join(format!("{name}.disabled")).exists() {
            content.set_enabled(kind, &name, true).await?;
            continue;
        }
        keep.push(f);
    }
    plan.install = keep;
    if !plan.install.is_empty() {
        let engine = state.engine().await;
        content
            .install(&engine.downloader, &plan, kind, &TaskCtx::new())
            .await?;
    }
    // What it needs may be here already, only switched off.
    let mut also = Vec::new();
    if kind == ContentKind::Mod
        && let Some(main) = &main
    {
        also = needs(app, id, content, main).await?;
        for r in &also {
            turn_on(content, &r.file).await?;
        }
    }
    Ok(json!({ "installed": files, "main": main, "also": names(&also) }))
}

async fn switch(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    file: &str,
    on: bool,
    also: bool,
) -> Result<Value> {
    if on {
        let with = needs(app, id, content, file).await?;
        turn_on(content, file).await?;
        for r in &with {
            turn_on(content, &r.file).await?;
        }
        return Ok(json!({ "also": names(&with) }));
    }
    let with = falls(app, id, content, file).await?;
    if !with.is_empty() && !also {
        return Ok(json!({ "confirm": names(&with) }));
    }
    let loaded = app.state::<AppState>().games.loaded_mods(id);
    for f in with.iter().map(|r| r.file.as_str()).chain([file]) {
        turn_off(content, &loaded, f).await?;
    }
    Ok(json!({ "also": names(&with) }))
}

async fn remove(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    kind: ContentKind,
    file: &str,
    also: bool,
) -> Result<Value> {
    if kind != ContentKind::Mod {
        // The game lets go of a pack it was using a moment after it is switched off, and until then
        // Windows doesn't let it be deleted.
        let mut tries = 0;
        while let Err(e) = content.remove(kind, file).await {
            tries += 1;
            if tries == 20 {
                return Err(e);
            }
            tokio::time::sleep(Duration::from_millis(500)).await;
        }
        return Ok(json!({}));
    }
    // The mods that need it are switched off, not removed: removing is for what was asked.
    let with = falls(app, id, content, file).await?;
    if !with.is_empty() && !also {
        return Ok(json!({ "confirm": names(&with) }));
    }
    let loaded = app.state::<AppState>().games.loaded_mods(id);
    for r in &with {
        turn_off(content, &loaded, &r.file).await?;
    }
    if loaded.contains(file) {
        content
            .set_pending(file, Some(PendingAction::Remove))
            .await?;
    } else {
        content.set_pending(file, None).await?;
        content.remove(ContentKind::Mod, file).await?;
    }
    Ok(json!({ "also": names(&with) }))
}

async fn turn_on(content: &ContentManager, file: &str) -> Result<()> {
    content.set_pending(file, None).await?;
    content.set_enabled(ContentKind::Mod, file, true).await
}

/// A jar the game has loaded stays as it is until the game closes.
async fn turn_off(content: &ContentManager, loaded: &HashSet<String>, file: &str) -> Result<()> {
    if loaded.contains(file) {
        return content.set_pending(file, Some(PendingAction::Off)).await;
    }
    content.set_enabled(ContentKind::Mod, file, false).await
}

fn names(related: &[Related]) -> Vec<&str> {
    related.iter().map(|r| r.name.as_str()).collect()
}

async fn falls(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    file: &str,
) -> Result<Vec<Related>> {
    related(app, id, content, file, health::dependents).await
}

async fn needs(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    file: &str,
) -> Result<Vec<Related>> {
    related(app, id, content, file, health::needs_enabled).await
}

async fn related(
    app: &AppHandle,
    id: &str,
    content: &ContentManager,
    file: &str,
    find: fn(&Path, launcher_core::loaders::LoaderKind, &str, &HashSet<String>) -> Vec<Related>,
) -> Result<Vec<Related>> {
    let loader = app.state::<AppState>().instances.get(id).await?.loader;
    let (mods, gone) = (
        content.folder(ContentKind::Mod),
        leaving(&content.pending().await),
    );
    let file = file.to_owned();
    launcher_core::util::blocking(move || Ok(find(&mods, loader, &file, &gone))).await
}

/// Where the game finds a project's icon as a small PNG (Java reads no WebP). The answer doesn't
/// wait for it: the file appears once it is fetched.
fn icon(app: &AppHandle, url: Option<&str>) -> Option<String> {
    static ASKED: OnceLock<Mutex<HashSet<PathBuf>>> = OnceLock::new();
    static AT_ONCE: tokio::sync::Semaphore = tokio::sync::Semaphore::const_new(6);
    let url = url?.to_owned();
    let path = app
        .state::<AppState>()
        .paths
        .image_cache_dir()
        .join("game")
        .join(format!(
            "{}.png",
            launcher_core::util::hash::sha1_hex(url.as_bytes())
        ));
    let first = ASKED
        .get_or_init(Default::default)
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .insert(path.clone());
    if first && !path.is_file() {
        let to = path.clone();
        tauri::async_runtime::spawn(async move {
            let Ok(_turn) = AT_ONCE.acquire().await else {
                return;
            };
            let Some(bytes) = crate::protocols::fetch_image(&url).await else {
                return;
            };
            let _ = launcher_core::util::blocking(move || {
                small_png(&bytes)
                    .ok_or(Error::UnsupportedImage)
                    .and_then(|png| launcher_core::util::fs::atomic_write_sync(&to, &png))
            })
            .await;
        });
    }
    Some(launcher_core::paths::display_path(&path))
}

fn small_png(bytes: &[u8]) -> Option<Vec<u8>> {
    const SIDE: u32 = 96;
    let mut reader = image::ImageReader::new(std::io::Cursor::new(bytes))
        .with_guessed_format()
        .ok()?;
    let mut limits = image::Limits::default();
    limits.max_image_width = Some(4096);
    limits.max_image_height = Some(4096);
    limits.max_alloc = Some(96 * 1024 * 1024);
    reader.limits(limits);
    let picture = reader
        .decode()
        .ok()?
        .resize_to_fill(SIDE, SIDE, image::imageops::FilterType::Triangle)
        .into_rgba8();
    let mut out = std::io::Cursor::new(Vec::new());
    picture.write_to(&mut out, image::ImageFormat::Png).ok()?;
    Some(out.into_inner())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn icons_become_small_pngs() {
        for format in [image::ImageFormat::WebP, image::ImageFormat::Png] {
            let mut src = std::io::Cursor::new(Vec::new());
            image::RgbaImage::from_pixel(300, 200, image::Rgba([10, 200, 30, 255]))
                .write_to(&mut src, format)
                .unwrap();
            let png = small_png(src.get_ref()).unwrap();
            let back = image::load_from_memory(&png).unwrap().into_rgba8();
            assert_eq!(back.dimensions(), (96, 96));
            assert_eq!(back.get_pixel(40, 40).0, [10, 200, 30, 255]);
        }
        assert!(small_png(b"<svg/>").is_none());
    }
}
