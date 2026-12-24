//! `hud.json`: the Aerion mod's HUD modules and client features, edited by the launcher and by the
//! in-game menu (free-form text formats only in the launcher). Key bindings live in the game's
//! options.txt. Positions are per-mille of the
//! free space (0 = left/top, 1000 = right/bottom), scale is a percentage. The defaults match the
//! mod's (`mod/common/.../hud/HudConfig.java`).

use std::collections::BTreeMap;
use std::path::PathBuf;

use serde::{Deserialize, Serialize};

use crate::error::{Error, Result};
use crate::paths::Paths;

/// Look of a module. In the shared style every field is set; a module's own style overrides
/// only what it sets.
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct HudStyle {
    /// `theme`, `chroma` or `#rrggbb`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub text: Option<String>,
    /// `theme`, `none`, `chroma` or `#rrggbb`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub background: Option<String>,
    /// Background opacity, 0–100.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub opacity: Option<u8>,
    /// `none`, `accent`, `chroma` or `#rrggbb`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub border: Option<String>,
    /// Border thickness, 1–4.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub border_width: Option<u8>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub radius: Option<u8>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub padding: Option<u8>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub shadow: Option<bool>,
    /// `left`, `center` or `right`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub align: Option<String>,
    /// `game` (Minecraft's pixel font) or `smooth`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub font: Option<String>,
    /// How fast `chroma` colours move, 1–10.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub chroma_speed: Option<u8>,
    /// Chroma text as a wave across the letters.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub chroma_wave: Option<bool>,
    /// A dark edge around the letters, for readability over any background.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub outline: Option<bool>,
    /// The edge's colour: `#rrggbb`, `accent` or `chroma` (none: black).
    #[serde(skip_serializing_if = "Option::is_none")]
    pub outline_color: Option<String>,
    /// The background shades to this colour at the bottom: `none`, `accent` or `#rrggbb`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub gradient: Option<String>,
    /// A coloured strip on one side: `none`, `left`, `top`, `right` or `bottom`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub bar: Option<String>,
}

impl HudStyle {
    fn is_empty(&self) -> bool {
        *self == Self::default()
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct HudModule {
    pub enabled: bool,
    pub x: u16,
    pub y: u16,
    pub scale: u16,
    #[serde(skip_serializing_if = "HudStyle::is_empty")]
    pub style: HudStyle,
    /// Module-specific options, as strings (formats, layouts, on/off as "1"/"0").
    pub options: BTreeMap<String, String>,
}

impl Default for HudModule {
    fn default() -> Self {
        Self {
            enabled: false,
            x: 0,
            y: 0,
            scale: 100,
            style: HudStyle::default(),
            options: BTreeMap::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct Zoom {
    pub enabled: bool,
    /// How many times closer, 2–10.
    pub factor: u8,
    pub smooth: bool,
    /// The mouse wheel zooms in and out while the key is held.
    pub scroll: bool,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct Freelook {
    pub enabled: bool,
    /// Look around while the key is held (otherwise the key switches it on and off).
    pub hold: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct Toggle {
    pub enabled: bool,
}

/// A feature whose settings the in-game menu owns (hitboxes, overlays, sounds); the launcher
/// keeps them and only switches the feature on and off.
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct FeatureOptions {
    pub enabled: bool,
    #[serde(skip_serializing_if = "BTreeMap::is_empty")]
    pub options: BTreeMap<String, String>,
}

/// A feature that is on unless switched off (the sound editor keeps a volume per sound id in
/// `options`).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct OnFeature {
    pub enabled: bool,
    #[serde(skip_serializing_if = "BTreeMap::is_empty")]
    pub options: BTreeMap<String, String>,
}

impl Default for OnFeature {
    fn default() -> Self {
        Self {
            enabled: true,
            options: BTreeMap::new(),
        }
    }
}

impl Default for Zoom {
    fn default() -> Self {
        Self {
            enabled: true,
            factor: 4,
            smooth: true,
            scroll: true,
        }
    }
}

impl Default for Freelook {
    fn default() -> Self {
        Self {
            enabled: false,
            hold: true,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct HudFeatures {
    pub zoom: Zoom,
    pub freelook: Freelook,
    /// `options.level`: gamma in percent (100–1500), also changed in the game with keys.
    pub fullbright: FeatureOptions,
    /// The field of view ignores sprinting, speed effects and bows (`options.spyglass`).
    pub fov_lock: FeatureOptions,
    pub toggle_sprint: Toggle,
    pub toggle_sneak: Toggle,
    pub hitboxes: FeatureOptions,
    pub overlays: FeatureOptions,
    pub sounds: OnFeature,
    pub crosshair: FeatureOptions,
    pub hurt_cam: FeatureOptions,
    pub light_levels: FeatureOptions,
    pub block_outline: FeatureOptions,
    pub chat: FeatureOptions,
    pub perspective: FeatureOptions,
    pub fov_key: FeatureOptions,
    pub world_look: FeatureOptions,
    pub hit_color: FeatureOptions,
    pub screens: FeatureOptions,
    /// The look of inventories and other containers (colours and opacity of panel and slots,
    /// `options.edges`); on unless switched off.
    pub inventory: OnFeature,
    /// Which parts of the game's menus follow the theme (`options.buttons`, `background`,
    /// `player`, "0" turns one off); all on unless switched off.
    pub menus: OnFeature,
    pub waypoints: FeatureOptions,
    /// Badges next to players' names ([`super::badges`]); on unless switched off.
    pub badges: OnFeature,
    /// The edges of the chunks around the player.
    pub chunk_borders: FeatureOptions,
    /// The player's own name above their head in third person.
    pub own_name: FeatureOptions,
    /// Seconds left above lit TNT nearby.
    pub tnt_timer: FeatureOptions,
    /// Hides the own name, the server address and coordinates (streams, recordings).
    pub streamer: FeatureOptions,
    /// The inside of shulker boxes as a grid in their tooltip; on unless switched off.
    pub shulker_preview: OnFeature,
    /// A horse's (donkey's, llama's, camel's) stats in its inventory (`options.score`: a horse's
    /// score after the title, `options.beside`: on a card beside the window even without a
    /// chest); on unless switched off.
    pub mount_stats: OnFeature,
    /// Quick moving in inventories: Shift + drag moves stacks (`options.drag`), the wheel moves
    /// single items (`options.wheel`, `options.wheelInvert`); on unless switched off.
    pub quick_move: OnFeature,
    /// Fewer frames while the game window isn't in front (`options.unfocused`,
    /// `options.minimized`); on unless switched off.
    pub background_fps: OnFeature,
    /// "Reconnect" on the disconnect screen (`options.auto`: seconds before trying by itself, 0
    /// never); on unless switched off.
    pub reconnect: OnFeature,
    /// The enchantment glint's colour (`options.glint`, `options.glintColor`) and strength
    /// (`options.glintStrength`, %), glint on potions (`options.shinyPots`) and the share of
    /// particles kept (`options.particles`, %).
    pub effects: FeatureOptions,
    /// The quick wheel (`options.slot1`…`slot8`: an action each).
    pub wheel: FeatureOptions,
    /// The map keeps the terrain the player has seen; on unless switched off.
    pub map_memory: OnFeature,
    /// The computer's windows on panels in the world (test).
    pub mirrors: FeatureOptions,
    /// Saturation and the held food's value on the hunger bar (`options.saturation`,
    /// `options.preview`); on unless switched off.
    pub food: OnFeature,
    /// [Copy] [Folder] [Delete] after "Saved screenshot" in the chat (`options.buttons`), copying
    /// each new screenshot by itself (`options.autoCopy`); on unless switched off.
    pub screenshots: OnFeature,
    /// The held item's size (`options.scale`, `options.offScale`, %) and place (`options.x`,
    /// `options.y`, `options.z`) in first person.
    pub held_item: FeatureOptions,
    /// A search box over chests and the inventory that lights up matching items
    /// (`options.remember`, `options.dim`); on unless switched off.
    pub inv_search: OnFeature,
    /// More in item tooltips: durability as numbers (`options.durability`), a map's picture
    /// (`options.maps`), a book's first page (`options.books`); on unless switched off.
    pub tooltips: OnFeature,
    /// 1.7-style looks in first person: the sword held as a block while a shield is raised
    /// (`options.swordBlock`), no dip of the item after hitting (`options.noDip`), the camera
    /// down at once when sneaking (`options.instantSneak`).
    pub old_animations: FeatureOptions,
    /// Dropped items lie flat on the ground and tumble in the air (`options.spin`, %).
    pub item_physics: FeatureOptions,
    /// Names above heads: size (`options.scale`, %), the box behind them (`options.background`,
    /// %), a text shadow (`options.shadow`).
    pub name_tags: FeatureOptions,
    /// The player list: ping as a number (`options.ping`), the server's header and footer hidden
    /// (`options.hideHeader`, `options.hideFooter`).
    pub tab_list: FeatureOptions,
    /// Hides the game's pop-ups by kind (`options.advancements`, `recipes`, `tutorial`, `music`,
    /// `system`).
    pub toasts: FeatureOptions,
    /// Glass without its streaks (`options.frame`: keep the frame, `options.join`: joined between
    /// blocks, `options.stained`: stained glass too).
    pub clear_glass: FeatureOptions,
    /// The world's picture mixed with the previous frame (`options.strength`, 1–5).
    pub motion_blur: FeatureOptions,
    /// The world's colours made stronger or weaker (`options.level`, 0–200 %, steps of 10).
    pub world_color: FeatureOptions,
    /// The particle editor: a percentage per particle id (`options.<id>`, 0–2000; 0 hides it)
    /// and how big it is (`options.size:<id>`, 10–1000),
    /// `aerion:block_break` and `aerion:block_hit` for the bits of broken and hit blocks.
    pub particles: FeatureOptions,
    /// The fog editor: fog far away (`options.distance`), the Nether's thick fog
    /// (`options.nether`), sight under water in % (`options.water`, 100–400), clear lava and
    /// powder snow (`options.lava`, `options.snow`).
    pub fog: FeatureOptions,
    /// 3D skin layers: the outer skin as blocks on the head, body, arms and legs
    /// (`options.head`, `body`, `arms`, `legs`), up to `options.distance` blocks away (4–64).
    pub skin_layers: FeatureOptions,
}

/// A saved HUD layout (e.g. PvP, building) the player switches to with a key, in the menus, or
/// by joining one of its servers. The mod does the same switching (`hud/Profiles.java`).
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct HudProfile {
    pub name: String,
    pub style: HudStyle,
    pub modules: BTreeMap<String, HudModule>,
    /// Server addresses that switch to this profile on joining (`hypixel.net` also matches
    /// `mc.hypixel.net`); empty for a profile chosen by hand only.
    pub servers: Vec<String>,
    /// The key that switches to this profile in game (a key name as the game writes it, e.g.
    /// `key.keyboard.f6`); set in the mod's menu.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub key: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct HudConfig {
    pub enabled: bool,
    /// The layout in use (the active profile's, when there are profiles).
    pub style: HudStyle,
    pub modules: BTreeMap<String, HudModule>,
    pub features: HudFeatures,
    /// Every profile; the active one's own copy is refreshed from `style`/`modules` on switching.
    #[serde(skip_serializing_if = "Vec::is_empty")]
    pub profiles: Vec<HudProfile>,
    /// Name of the active profile (none while there are no profiles).
    #[serde(skip_serializing_if = "Option::is_none")]
    pub profile: Option<String>,
    /// Springy menus and fading modules; modules can opt out one by one. Unset follows the theme.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub animations: Option<bool>,
}

/// Every module the mod knows: id, on by default, x, y. The mod's own list is
/// `mod/common/src/main/java/pl/aerion/mod/hud/Modules.java`; the test
/// `same_modules_as_the_mod` fails when the two differ.
const MODULES: &[(&str, bool, u16, u16)] = &[
    ("fps", true, 8, 10),
    ("coords", true, 8, 110),
    ("potions", true, 992, 480),
    ("armor", true, 992, 900),
    ("toggles", true, 8, 960),
    ("keystrokes", false, 8, 760),
    ("cps", false, 8, 290),
    ("direction", false, 500, 10),
    ("ping", false, 8, 390),
    ("clock", false, 700, 10),
    ("minimap", false, 992, 10),
    ("memory", false, 8, 490),
    ("speed", false, 8, 590),
    ("death", false, 8, 680),
    ("totems", false, 860, 900),
    ("items", false, 860, 560),
    ("session", false, 500, 170),
    ("day", false, 500, 250),
    ("light", false, 500, 90),
    ("armorWarn", false, 500, 330),
    ("totemWarn", false, 500, 370),
    ("text", false, 500, 450),
    ("packs", false, 500, 410),
    ("bossbar", false, 500, 55),
    ("scoreboard", false, 1000, 500),
    ("chatbox", false, 0, 733),
    ("title", false, 500, 470),
    ("actionbar", false, 500, 770),
    ("blockInfo", false, 300, 90),
    ("horseStats", false, 300, 130),
    ("fpsGraph", false, 992, 700),
    ("playerList", false, 992, 300),
    ("reach", false, 500, 620),
    ("combo", false, 500, 680),
    ("stopwatch", false, 700, 90),
    ("server", false, 8, 200),
    ("cooldowns", false, 700, 560),
];

impl Default for HudConfig {
    fn default() -> Self {
        Self {
            enabled: true,
            style: HudStyle {
                text: Some("theme".into()),
                background: Some("theme".into()),
                opacity: Some(55),
                border: Some("none".into()),
                border_width: Some(1),
                radius: Some(0),
                padding: Some(3),
                shadow: Some(true),
                align: Some("left".into()),
                font: Some("smooth".into()),
                chroma_speed: Some(5),
                chroma_wave: Some(false),
                outline: Some(false),
                outline_color: Some("#000000".into()),
                gradient: Some("none".into()),
                bar: Some("none".into()),
            },
            modules: MODULES
                .iter()
                .map(|(id, enabled, x, y)| {
                    (
                        (*id).to_owned(),
                        HudModule {
                            enabled: *enabled,
                            x: *x,
                            y: *y,
                            ..HudModule::default()
                        },
                    )
                })
                .collect(),
            features: HudFeatures::default(),
            profiles: Vec::new(),
            profile: None,
            animations: None,
        }
    }
}

fn color_ok(c: &str, words: &[&str]) -> bool {
    words.contains(&c)
        || (c.len() == 7 && c.starts_with('#') && c[1..].bytes().all(|b| b.is_ascii_hexdigit()))
}

fn style_ok(s: &HudStyle) -> bool {
    s.text
        .as_deref()
        .is_none_or(|c| color_ok(c, &["theme", "chroma"]))
        && s.background
            .as_deref()
            .is_none_or(|c| color_ok(c, &["theme", "none", "chroma"]))
        && s.border
            .as_deref()
            .is_none_or(|c| color_ok(c, &["none", "accent", "chroma"]))
        && s.opacity.is_none_or(|o| o <= 100)
        && s.radius.is_none_or(|r| r <= 8)
        && s.padding.is_none_or(|p| p <= 10)
        && s.align
            .as_deref()
            .is_none_or(|a| matches!(a, "left" | "center" | "right"))
        && s.border_width.is_none_or(|w| (1..=4).contains(&w))
        && s.chroma_speed.is_none_or(|v| (1..=10).contains(&v))
        && s.font
            .as_deref()
            .is_none_or(|f| matches!(f, "game" | "smooth"))
        && s.gradient
            .as_deref()
            .is_none_or(|c| color_ok(c, &["none", "accent"]))
        && s.bar
            .as_deref()
            .is_none_or(|b| matches!(b, "none" | "left" | "top" | "right" | "bottom"))
}

const MAX_PROFILES: usize = 16;

fn layout_ok(style: &HudStyle, modules: &BTreeMap<String, HudModule>) -> bool {
    style_ok(style)
        && modules.len() <= 64
        && modules.iter().all(|(id, m)| {
            !id.is_empty()
                && id.len() <= 32
                && id.bytes().all(|b| b.is_ascii_alphanumeric())
                && m.x <= 1000
                && m.y <= 1000
                && (25..=400).contains(&m.scale)
                && style_ok(&m.style)
                && m.options.len() <= 24
                && m.options
                    .iter()
                    .all(|(k, v)| k.len() <= 32 && v.len() <= 200)
        })
}

fn profile_name_ok(name: &str) -> bool {
    !name.trim().is_empty() && name.chars().count() <= 32 && !name.chars().any(char::is_control)
}

/// A host name, optionally with a port, or a `*.` wildcard in front.
fn server_ok(s: &str) -> bool {
    let host = s.strip_prefix("*.").unwrap_or(s);
    !host.is_empty()
        && s.len() <= 253
        && host
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || matches!(b, b'.' | b'-' | b'_' | b':'))
}

impl HudConfig {
    /// Make `name` the layout in use. The current layout is first kept as the active profile's
    /// (or, before the first profile exists, as a profile named `current_name`). A new name
    /// starts as a copy of the current layout.
    pub fn switch_profile(&mut self, name: &str, current_name: &str) -> Result<()> {
        if !profile_name_ok(name) || !profile_name_ok(current_name) {
            return Err(Error::Invalid("invalid profile name".into()));
        }
        let active = self
            .profile
            .clone()
            .unwrap_or_else(|| current_name.to_owned());
        let current = HudProfile {
            name: active.clone(),
            style: self.style.clone(),
            modules: self.modules.clone(),
            servers: Vec::new(),
            key: None,
        };
        match self.profiles.iter_mut().find(|p| p.name == active) {
            Some(p) => {
                p.style = current.style;
                p.modules = current.modules;
            }
            None => self.profiles.push(current),
        }
        match self.profiles.iter().find(|p| p.name == name) {
            Some(p) => {
                self.style = p.style.clone();
                self.modules = p.modules.clone();
            }
            None => {
                if self.profiles.len() >= MAX_PROFILES {
                    return Err(Error::Invalid("too many HUD profiles".into()));
                }
                self.profiles.push(HudProfile {
                    name: name.to_owned(),
                    style: self.style.clone(),
                    modules: self.modules.clone(),
                    servers: Vec::new(),
                    key: None,
                });
            }
        }
        self.profile = Some(name.to_owned());
        Ok(())
    }

    pub fn validate(&self) -> Result<()> {
        let names: std::collections::BTreeSet<&str> =
            self.profiles.iter().map(|p| p.name.as_str()).collect();
        let ok = layout_ok(&self.style, &self.modules)
            && self.profiles.len() <= MAX_PROFILES
            && names.len() == self.profiles.len()
            && self.profiles.iter().all(|p| {
                profile_name_ok(&p.name)
                    && layout_ok(&p.style, &p.modules)
                    && p.servers.len() <= 32
                    && p.servers.iter().all(|s| server_ok(s))
            })
            && self.profile.as_deref().is_none_or(|n| names.contains(n))
            && (2..=10).contains(&self.features.zoom.factor)
            && self.features.hitboxes.options.len() <= 1024
            && self.features.overlays.options.len() <= 32
            && self.features.sounds.options.len() <= 8192
            && self.features.badges.options.len() <= 32
            && self.features.inventory.options.len() <= 32
            && self.features.menus.options.len() <= 256
            && [
                &self.features.hitboxes.options,
                &self.features.overlays.options,
                &self.features.crosshair.options,
                &self.features.hurt_cam.options,
                &self.features.light_levels.options,
                &self.features.block_outline.options,
                &self.features.chat.options,
                &self.features.perspective.options,
                &self.features.fov_key.options,
                &self.features.fullbright.options,
                &self.features.fov_lock.options,
                &self.features.world_look.options,
                &self.features.hit_color.options,
                &self.features.screens.options,
                &self.features.waypoints.options,
                &self.features.sounds.options,
                &self.features.badges.options,
                &self.features.inventory.options,
                &self.features.menus.options,
                &self.features.chunk_borders.options,
                &self.features.own_name.options,
                &self.features.tnt_timer.options,
                &self.features.streamer.options,
                &self.features.shulker_preview.options,
                &self.features.mount_stats.options,
                &self.features.quick_move.options,
                &self.features.background_fps.options,
                &self.features.reconnect.options,
                &self.features.effects.options,
                &self.features.wheel.options,
                &self.features.map_memory.options,
                &self.features.mirrors.options,
                &self.features.food.options,
                &self.features.screenshots.options,
                &self.features.held_item.options,
                &self.features.inv_search.options,
                &self.features.tooltips.options,
                &self.features.old_animations.options,
                &self.features.item_physics.options,
                &self.features.name_tags.options,
                &self.features.tab_list.options,
                &self.features.toasts.options,
                &self.features.clear_glass.options,
                &self.features.motion_blur.options,
                &self.features.world_color.options,
                &self.features.particles.options,
                &self.features.fog.options,
                &self.features.skin_layers.options,
            ]
            .iter()
            .all(|o| {
                o.iter().all(|(k, v)| {
                    // The menu's picture is kept by its file name, which can be long.
                    k.len() <= 200 && v.len() <= if k == "picture" { 260 } else { 64 }
                })
            });
        if ok {
            Ok(())
        } else {
            Err(Error::Invalid("invalid HUD settings".into()))
        }
    }
}

pub fn file(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("hud.json")
}

/// The saved settings with every known module present (new modules get their defaults).
pub async fn load(paths: &Paths) -> HudConfig {
    let mut cfg: HudConfig = crate::util::fs::read_json_or_keep(file(paths)).await;
    let defaults = HudConfig::default().modules;
    for modules in
        std::iter::once(&mut cfg.modules).chain(cfg.profiles.iter_mut().map(|p| &mut p.modules))
    {
        for (id, m) in &defaults {
            modules.entry(id.clone()).or_insert_with(|| m.clone());
        }
    }
    cfg
}

pub async fn save(paths: &Paths, cfg: &HudConfig) -> Result<()> {
    cfg.validate()?;
    crate::util::fs::write_json(file(paths), cfg).await
}

#[cfg(test)]
mod tests {

    /// Every game feature and setting in the mod's registry must have a field in `HudFeatures`:
    /// the launcher would drop an unknown one from hud.json the next time it saves.
    #[test]
    fn knows_every_feature_of_the_mod() {
        let java =
            include_str!("../../../../mod/common/src/main/java/pl/aerion/mod/hud/Modules.java");
        let re = regex::Regex::new(r#"(?:feature|setting)\("(\w+)""#).unwrap();
        // Kept in files of their own by the mod (CommandKeys, PackSets), not in hud.json.
        const OWN_FILES: &[&str] = &["hotkeys", "packSets"];
        let json = serde_json::to_value(super::HudFeatures::default()).unwrap();
        let ours = json.as_object().unwrap();
        let missing: Vec<&str> = re
            .captures_iter(java)
            .map(|c| c.get(1).unwrap().as_str())
            .filter(|id| !ours.contains_key(*id) && !OWN_FILES.contains(id))
            .collect();
        assert!(
            re.is_match(java),
            "no feature(...) entries found in Modules.java"
        );
        assert!(
            missing.is_empty(),
            "HudFeatures has no field for {missing:?}"
        );
    }

    /// The launcher's module table must match the mod's registry (ids, on/off, place).
    #[test]
    fn same_modules_as_the_mod() {
        let java =
            include_str!("../../../../mod/common/src/main/java/pl/aerion/mod/hud/Modules.java");
        let re = regex::Regex::new(r#"hud\("(\w+)", "\w+", (true|false), (\d+), (\d+)"#).unwrap();
        let mut theirs: Vec<(String, bool, u16, u16)> = re
            .captures_iter(java)
            .map(|c| {
                (
                    c[1].to_string(),
                    &c[2] == "true",
                    c[3].parse().unwrap(),
                    c[4].parse().unwrap(),
                )
            })
            .collect();
        let mut ours: Vec<(String, bool, u16, u16)> = super::MODULES
            .iter()
            .map(|&(id, on, x, y)| (id.to_string(), on, x, y))
            .collect();
        theirs.sort();
        ours.sort();
        assert!(
            !theirs.is_empty(),
            "no hud(...) entries found in Modules.java"
        );
        assert_eq!(
            ours, theirs,
            "MODULES here and Modules.java in the mod differ"
        );
    }

    #[test]
    fn profiles_keep_their_own_layouts() {
        let mut c = HudConfig::default();
        c.modules.get_mut("fps").unwrap().x = 111;
        c.switch_profile("PvP", "Main").unwrap();
        // The first switch keeps the old layout as "Main"; a new profile starts as its copy.
        assert_eq!(c.profiles.len(), 2);
        assert_eq!(c.profile.as_deref(), Some("PvP"));
        assert_eq!(c.modules["fps"].x, 111);
        c.modules.get_mut("fps").unwrap().x = 500;
        c.switch_profile("Main", "Main").unwrap();
        assert_eq!(c.modules["fps"].x, 111);
        c.switch_profile("PvP", "Main").unwrap();
        assert_eq!(c.modules["fps"].x, 500);
        c.profiles[1].servers = vec!["hypixel.net".into(), "*.minemen.club".into()];
        c.validate().unwrap();
        c.profiles[1].servers.push("bad server/".into());
        assert!(c.validate().is_err());
        c.profiles[1].servers.pop();
        c.profile = Some("Gone".into());
        assert!(c.validate().is_err());
        assert!(c.clone().switch_profile(" ", "Main").is_err());
    }
    use super::*;

    #[test]
    fn long_picture_names_and_many_entity_settings_are_valid() {
        let mut d = HudConfig::default();
        let name = format!("b/{}.png", "x".repeat(250));
        d.features.menus.options.insert("picture".into(), name);
        for i in 0..400 {
            for what in ["show", "color"] {
                let key = format!("{what}:minecraft:mob_{i}");
                d.features.hitboxes.options.insert(key, "#00ff00".into());
            }
            let key = format!("size:minecraft:particle_{i}");
            d.features.particles.options.insert(key, "1000".into());
        }
        d.validate().unwrap();
        d.features
            .menus
            .options
            .insert("scene".into(), "x".repeat(65));
        assert!(d.validate().is_err());
    }

    #[test]
    fn defaults_are_valid_and_complete() {
        let d = HudConfig::default();
        d.validate().unwrap();
        // Unset module styles are not written, so the mod falls back to the shared style.
        let json = serde_json::to_value(&d).unwrap();
        assert!(json["modules"]["fps"].get("style").is_none());
        assert_eq!(json["features"]["toggleSprint"]["enabled"], false);
    }

    #[test]
    fn rejects_bad_values() {
        let mut c = HudConfig::default();
        c.modules.get_mut("fps").unwrap().scale = 900;
        assert!(c.validate().is_err());
        let mut c = HudConfig::default();
        c.style.text = Some("red; drop".into());
        assert!(c.validate().is_err());
        let mut c = HudConfig::default();
        c.style.font = Some("comic".into());
        assert!(c.validate().is_err());
    }

    #[test]
    fn keeps_a_module_look_set_in_the_game() {
        // The in-game menu writes only the fields a module changes.
        let m: HudModule = serde_json::from_str(
            r##"{"style":{"font":"smooth","borderWidth":2,"text":"#ffe25a"}}"##,
        )
        .unwrap();
        assert_eq!(m.style.font.as_deref(), Some("smooth"));
        assert_eq!(m.style.border_width, Some(2));
        let back = serde_json::to_value(&m).unwrap();
        assert_eq!(back["style"]["borderWidth"], 2);
        assert!(back["style"].get("align").is_none());
    }

    #[test]
    fn accepts_chroma_and_keeps_new_features() {
        let mut c: HudConfig = serde_json::from_str(
            r##"{"features":{"hurtCam":{"enabled":true,"options":{"strength":"25"}},
                "crosshair":{"enabled":true,"options":{"color":"chroma"}}}}"##,
        )
        .unwrap();
        c.style.text = Some("chroma".into());
        c.style.border = Some("chroma".into());
        c.style.chroma_speed = Some(10);
        c.validate().unwrap();
        let back = serde_json::to_value(&c).unwrap();
        assert_eq!(back["features"]["hurtCam"]["options"]["strength"], "25");
        assert_eq!(back["features"]["crosshair"]["options"]["color"], "chroma");
        c.style.chroma_speed = Some(11);
        assert!(c.validate().is_err());
    }

    #[test]
    fn keeps_feature_settings_from_the_game() {
        let c: HudConfig = serde_json::from_str(
            r##"{"features":{"sounds":{"options":{"minecraft:entity.zombie.ambient":"25"}},
                "hitboxes":{"enabled":true,"options":{"reachColor":"#ff0000"}}}}"##,
        )
        .unwrap();
        c.validate().unwrap();
        assert!(c.features.sounds.enabled);
        let back = serde_json::to_value(&c).unwrap();
        assert_eq!(
            back["features"]["sounds"]["options"]["minecraft:entity.zombie.ambient"],
            "25"
        );
        assert_eq!(
            back["features"]["hitboxes"]["options"]["reachColor"],
            "#ff0000"
        );
    }

    #[tokio::test]
    async fn fills_missing_modules() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::at(dir.path().to_path_buf(), false);
        std::fs::create_dir_all(paths.aerion_mod_dir()).unwrap();
        std::fs::write(
            file(&paths),
            r#"{"modules":{"fps":{"enabled":false,"x":5,"y":5,"scale":150}}}"#,
        )
        .unwrap();
        let c = load(&paths).await;
        assert_eq!(c.modules["fps"].scale, 150);
        assert!(c.modules.contains_key("minimap"));
    }
}
