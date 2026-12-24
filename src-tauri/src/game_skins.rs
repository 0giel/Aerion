//! Skins and capes from the game's menu: the game asks through the same files as for mods
//! (`game_mods`), the launcher answers with its skin library, the account's own skin and capes as
//! PNG files the game can draw, and makes the changes on Minecraft services.

use launcher_core::accounts::{Account, AccountKind};
use launcher_core::auth::Profile;
use launcher_core::error::AuthError;
use launcher_core::net::client::check;
use launcher_core::skins::{self, SkinVariant};
use launcher_core::{Error, Result};
use serde_json::{Value, json};
use tauri::{AppHandle, Manager};

use crate::state::AppState;

/// Skin and cape pictures are small; anything bigger isn't one.
const MAX_TEXTURE: usize = 1024 * 1024;

/// The account the game plays with (its profile UUID, with or without dashes).
async fn account(state: &AppState, player: &str) -> Option<Account> {
    let id: String = player
        .chars()
        .filter(|c| *c != '-')
        .collect::<String>()
        .to_lowercase();
    state.accounts.get(&id).await
}

async fn token(state: &AppState, acc: &Account) -> Result<String> {
    if acc.kind != AccountKind::Microsoft {
        return Err(AuthError::NoAccount.into());
    }
    crate::commands::skins::token(state, &acc.id).await
}

/// A picture on Mojang's texture server as a file in the image cache: its path, size and the
/// SHA-1 of its bytes (to find the same skin in the library).
async fn texture(state: &AppState, url: &str) -> Option<(String, u32, u32, String)> {
    let url = skins::mojang_texture_url(url)?;
    let path = state.paths.image_cache_dir().join("game").join(format!(
        "tex-{}.png",
        launcher_core::util::hash::sha1_hex(url.as_bytes())
    ));
    let bytes = match tokio::fs::read(&path).await {
        Ok(b) => b,
        Err(_) => {
            let bytes = {
                let engine = state.engine.read().await;
                let resp = check(engine.http.send(|c| c.get(&url)).await.ok()?)
                    .await
                    .ok()?;
                resp.bytes().await.ok()?.to_vec()
            };
            if bytes.len() > MAX_TEXTURE {
                return None;
            }
            let to = path.clone();
            let write = bytes.clone();
            launcher_core::util::blocking(move || {
                launcher_core::util::fs::atomic_write_sync(&to, &write)
            })
            .await
            .ok()?;
            bytes
        }
    };
    picture(path, &bytes)
}

fn picture(path: std::path::PathBuf, bytes: &[u8]) -> Option<(String, u32, u32, String)> {
    let size = image::ImageReader::new(std::io::Cursor::new(bytes))
        .with_guessed_format()
        .ok()?
        .into_dimensions()
        .ok()?;
    (size.0 <= 1024 && size.1 <= 1024).then(|| {
        (
            launcher_core::paths::display_path(&path),
            size.0,
            size.1,
            launcher_core::util::hash::sha1_hex(bytes),
        )
    })
}

fn variant(v: SkinVariant) -> &'static str {
    match v {
        SkinVariant::Classic => "classic",
        SkinVariant::Slim => "slim",
    }
}

/// What the game's skin page shows.
pub async fn list(app: &AppHandle, player: &str) -> Result<Value> {
    let state = app.state::<AppState>();
    let acc = account(&state, player).await;
    let microsoft = acc
        .as_ref()
        .is_some_and(|a| a.kind == AccountKind::Microsoft);
    let profile = match &acc {
        Some(a) if microsoft => {
            let token = token(&state, a).await?;
            let engine = state.engine.read().await;
            let p = skins::fetch_profile(&engine.http, &state.endpoints, &token).await?;
            drop(engine);
            state.accounts.apply_profile(&a.id, &p).await?;
            Some(p)
        }
        _ => None,
    };
    answer(&state, microsoft, profile.as_ref()).await
}

/// The launcher's accounts for the game's menu, each with its skin to show and whether it can
/// play now (a Microsoft one that owns the game and is still signed in, an offline one where the
/// launcher allows those).
pub async fn accounts(app: &AppHandle) -> Result<Value> {
    let state = app.state::<AppState>();
    let offline = state.accounts.offline_allowed().await;
    let mut out = Vec::new();
    for a in state.accounts.state().await.accounts {
        let microsoft = a.kind == AccountKind::Microsoft;
        let mut skin = Value::Null;
        if let Some(url) = &a.skin_url
            && let Some((file, w, h, _)) = texture(&state, url).await
        {
            let variant = a.skin_variant.as_deref().unwrap_or("classic");
            skin = json!({ "file": file, "w": w, "h": h, "variant": variant });
        }
        let usable = if microsoft {
            a.owns_game && !a.needs_relogin
        } else {
            offline
        };
        out.push(json!({
            "id": a.id,
            "name": a.username,
            "microsoft": microsoft,
            "usable": usable,
            "relogin": a.needs_relogin,
            "skin": skin,
        }));
    }
    Ok(json!({ "accounts": out }))
}

/// The game asked to play with another account: the launcher's choice, for the next start.
pub async fn use_account(app: &AppHandle, account: &str) -> Result<Value> {
    app.state::<AppState>().accounts.select(account).await?;
    // The chat runs for the selected account.
    crate::chat::follow(app).await;
    Ok(json!({}))
}

async fn answer(state: &AppState, microsoft: bool, profile: Option<&Profile>) -> Result<Value> {
    let mut current = Value::Null;
    let mut current_sha = String::new();
    if let Some(s) = profile.and_then(|p| p.active_skin())
        && let Some((file, w, h, sha)) = texture(state, &s.url).await
    {
        current = json!({ "file": file, "w": w, "h": h, "variant": s.variant.to_lowercase() });
        current_sha = sha;
    }
    let mut library = Vec::new();
    for s in state.skins.list().await {
        let Ok(path) = state.skins.file(&s.id) else {
            continue;
        };
        let Ok(bytes) = tokio::fs::read(&path).await else {
            continue;
        };
        let Some((file, w, h, sha)) = picture(path, &bytes) else {
            continue;
        };
        library.push(json!({
            "id": s.id,
            "name": s.name,
            "variant": variant(s.variant),
            "file": file,
            "w": w,
            "h": h,
            "current": !current_sha.is_empty() && sha == current_sha,
        }));
    }
    let mut capes = Vec::new();
    for c in profile.map(|p| p.capes.as_slice()).unwrap_or_default() {
        let Some((file, w, h, _)) = texture(state, &c.url).await else {
            continue;
        };
        capes.push(json!({
            "id": c.id,
            "name": c.alias.clone().unwrap_or_default(),
            "file": file,
            "w": w,
            "h": h,
            "active": c.state == "ACTIVE",
        }));
    }
    Ok(json!({
        "microsoft": microsoft,
        "current": current,
        "skins": library,
        "capes": capes,
    }))
}

/// Puts a library skin (or, without one, the default) on the account.
pub async fn apply(app: &AppHandle, player: &str, skin: Option<&str>) -> Result<Value> {
    let state = app.state::<AppState>();
    let acc = account(&state, player).await.ok_or(AuthError::NoAccount)?;
    let token = token(&state, &acc).await?;
    let profile = match skin {
        Some(id) => {
            let saved = state
                .skins
                .list()
                .await
                .into_iter()
                .find(|s| s.id == id)
                .ok_or_else(|| Error::Invalid(format!("unknown skin {id}")))?;
            let png = state.skins.read(id).await?;
            let engine = state.engine.read().await;
            skins::upload_skin(&engine.http, &state.endpoints, &token, saved.variant, &png).await?
        }
        None => {
            let engine = state.engine.read().await;
            skins::reset_skin(&engine.http, &state.endpoints, &token).await?
        }
    };
    state.accounts.apply_profile(&acc.id, &profile).await?;
    answer(&state, true, Some(&profile)).await
}

/// Shows one of the account's capes, or none.
pub async fn cape(app: &AppHandle, player: &str, cape: Option<&str>) -> Result<Value> {
    let state = app.state::<AppState>();
    let acc = account(&state, player).await.ok_or(AuthError::NoAccount)?;
    let token = token(&state, &acc).await?;
    let profile = {
        let engine = state.engine.read().await;
        skins::set_cape(&engine.http, &state.endpoints, &token, cape).await?
    };
    state.accounts.apply_profile(&acc.id, &profile).await?;
    answer(&state, true, Some(&profile)).await
}
