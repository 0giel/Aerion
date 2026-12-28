//! Launcher-wide settings (`settings.json` in the root directory).

use std::collections::BTreeMap;
use std::path::PathBuf;

use serde::{Deserialize, Serialize};

use crate::error::Result;
use crate::java::flags::JvmPreset;
use crate::paths::Paths;
use crate::util::fs::{read_json, write_json};

mod patch;

/// A game window size.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
pub struct Resolution {
    pub width: u32,
    pub height: u32,
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum AfterLaunch {
    /// Leave the launcher as it is.
    Keep,
    /// Minimise the window.
    #[default]
    Minimize,
    /// Hide the window (tray icon stays) and bring it back when the game exits.
    Hide,
    /// Quit the launcher.
    Close,
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum ModSource {
    #[default]
    Modrinth,
    Curseforge,
    Both,
}

/// One entry of a user-arranged list (sidebar items, home blocks): order is the list order.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct LayoutItem {
    pub id: String,
    pub visible: bool,
}

/// How the user arranged the sidebar and the home screen. Empty lists mean the built-in
/// default; unknown ids are ignored and new ones appended by the UI, so updates never lose items.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct LayoutPrefs {
    pub nav: Vec<LayoutItem>,
    /// Favourite instances listed in the sidebar for one-click access.
    pub nav_favorites: bool,
    /// Names under the icons of the bottom bar (the hotbar); off: icons and numbers only, the
    /// name shows on hover. On by default, also for settings saved before it existed.
    pub nav_labels: bool,
    pub home: Vec<LayoutItem>,
    /// `right`, `left` or `hidden`.
    pub home_player: String,
    /// Where the menu sits: `hotbar` (a row of slots floating over the bottom; the default for
    /// new settings), `theme` (what the theme says), `left`, `right`, `top` or `bottom`. Settings
    /// saved before keep what they had.
    pub nav_side: String,
    /// `theme` (what the theme says), `fixed`, `hover` (a slim rail that opens under the cursor)
    /// or `icons` (icons only).
    pub nav_mode: String,
    /// How the menu looks wherever it sits: `theme` (the theme's look; the default), `classic`,
    /// or a quieter look, few pages in the open and the rest under "More": `clean` (no panel), `glass`
    /// (a floating see-through panel), `neon` (the current page glows) or `float` (a floating
    /// solid panel, the current page on an accent block).
    pub nav_look: String,
    /// Menu icon size in pixels; 0 follows the theme.
    pub nav_icon_size: u8,
    /// Ids of menu items that have a divider after them (groups of buttons); none follows the theme.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub nav_gaps: Option<Vec<String>>,
    /// Springy clicks, entrances, a sliding highlight and the other effects: `theme`, `on` or `off`.
    pub effects: String,
    /// Shape of cards and buttons: `soft` (rounded, see-through; the default) or `block` (nearly
    /// square corners, solid panels and hard shadows, like blocks).
    pub card_style: String,
    /// Shape of buttons, fields and chips, whatever the look: `look` (as the menu look has
    /// them; the default), `square`, `rounded` or `pill`.
    pub button_shape: String,
    /// How the menu is laid out, apart from its look: `look` (the classic look gives the classic
    /// menu, the others the bar; the default), `classic` (side panel or slots) or `bar` (tabs).
    pub nav_arrangement: String,
    /// How the home screen looks: `view` (the last world's picture over the whole window; the
    /// default), `names` (only big names, chosen with the arrow keys) or `island`.
    pub home_style: String,
    /// What the home screen's scene shows: `both` (the player on the island; the default),
    /// `player` (the player alone) or `island` (the island alone).
    pub home_scene: String,
    /// Where an instance's page has its big picture with Play: at the `top` (the default) or at the
    /// `side`.
    pub instance_layout: String,
    /// Where the Skins page has the outfits and skins: `below` the big picture of the chosen one
    /// (the default) or `beside` it.
    pub skins_layout: String,
    /// The background follows the mouse a little (only while effects run and lite mode is off).
    pub bg_parallax: bool,
    /// The system's window title bar in place of Aerion's own.
    pub system_title_bar: bool,
    /// The interface's size in percent; 0: it grows with the window.
    pub ui_scale: u16,
    /// The order of the small buttons at the menu's foot (`search`, `console`, `settings`);
    /// empty: that order.
    pub tools: Vec<String>,
    /// One-time changes to a saved menu already made (1: Statistics and Performance left the
    /// menu for the account button's menu).
    pub nav_rev: u32,
}

impl Default for LayoutPrefs {
    fn default() -> Self {
        Self {
            nav: vec![],
            nav_favorites: true,
            nav_labels: true,
            home: vec![],
            home_player: "right".into(),
            nav_side: "hotbar".into(),
            nav_mode: "theme".into(),
            nav_look: "theme".into(),
            nav_icon_size: 0,
            nav_gaps: None,
            effects: "theme".into(),
            card_style: "soft".into(),
            button_shape: "look".into(),
            nav_arrangement: "look".into(),
            home_style: "view".into(),
            home_scene: "both".into(),
            instance_layout: "top".into(),
            skins_layout: "below".into(),
            bg_parallax: true,
            system_title_bar: false,
            ui_scale: 0,
            tools: Vec::new(),
            nav_rev: 0,
        }
    }
}

/// One widget on a dashboard: a 12-column grid, `x`/`w` in columns, `y`/`h` in rows.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct WidgetItem {
    pub id: String,
    pub kind: String,
    pub x: u8,
    pub y: u16,
    pub w: u8,
    pub h: u8,
    /// Widget-specific options (e.g. a server address, note text).
    #[serde(default)]
    pub config: BTreeMap<String, String>,
}

/// A page made of widgets: `home` replaces the home screen, others appear in the sidebar.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct Dashboard {
    pub id: String,
    pub name: String,
    pub icon: String,
    pub widgets: Vec<WidgetItem>,
}

/// What the Aerion mod changes in the game (Settings → Appearance → In game).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct GameUiPrefs {
    /// Buttons, sliders and menu backgrounds in the launcher theme's colours.
    pub colors: bool,
    /// The theme's background particles in the game's menus.
    pub particles: bool,
    /// The Aerion logo instead of the Minecraft logo on the title screen.
    pub logo: bool,
}

impl Default for GameUiPrefs {
    fn default() -> Self {
        Self {
            colors: true,
            particles: true,
            logo: true,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct Settings {
    /// `pl`, `en`, `de`, or `None` to follow the system language.
    pub language: Option<String>,
    pub theme: String,
    /// Switch between `theme_light` / `theme_dark` with the OS appearance.
    pub theme_follow_system: bool,
    pub theme_light: String,
    pub theme_dark: String,
    /// Where instances, libraries, assets and runtimes live (`None` = next to settings).
    pub data_dir: Option<PathBuf>,
    /// Default Java per major version (`"21"` → path); empty = managed runtimes.
    pub java_overrides: BTreeMap<String, PathBuf>,
    pub java_auto_install: bool,
    /// Default maximum heap; `None` = derived from installed RAM.
    pub max_memory_mb: Option<u32>,
    /// Default initial heap (`-Xms`); `None` = the JVM's own default.
    pub min_memory_mb: Option<u32>,
    pub jvm_preset: JvmPreset,
    /// Heap size and GC picked from the computer and the instance (see
    /// [`crate::java::flags::auto_plan`]) wherever the player didn't choose one. `None` (settings
    /// written before this existed) counts as on. Older launchers ignore the field.
    pub java_auto: Option<bool>,
    // Game defaults for every instance. An instance's own values are added after these (JVM and
    // game arguments, environment) or replace them (resolution, fullscreen, wrapper).
    pub jvm_args: Vec<String>,
    pub game_args: Vec<String>,
    pub resolution: Option<Resolution>,
    pub fullscreen: bool,
    pub env_vars: BTreeMap<String, String>,
    /// Command the game runs under, e.g. `gamemoderun` or `mangohud`.
    pub wrapper: Option<String>,
    /// GameMode, MangoHud and the stronger graphics card on Linux (switches in Settings → Game).
    pub linux_launch: crate::game::linux_tools::LinuxLaunch,
    /// Everything that talks to the Aerion server (badge choices, friends' chat). Off: the
    /// launcher never contacts it. Settings → Advanced.
    pub aerion_server: bool,
    /// Friends' chat through the Aerion server (Friends page); off until the player turns it on.
    pub chat: bool,
    /// Friends don't see that the player is online.
    pub chat_hidden: bool,
    pub download_concurrency: u32,
    pub proxy: Option<String>,
    pub after_launch: AfterLaunch,
    pub close_to_tray: bool,
    pub show_console_on_launch: bool,
    /// Azure application (client) ID; `LAUNCHER_MSA_CLIENT_ID` overrides it.
    pub msa_client_id: Option<String>,
    pub mod_source: ModSource,
    /// Anonymous per-installation id passed as `--clientId`.
    pub client_id: String,
    pub onboarding_done: bool,
    pub last_instance: Option<String>,
    pub selected_account: Option<String>,
    pub check_updates: bool,
    /// Lite mode: no blurs, background particles, moving wallpapers or tilting cards, and no
    /// particles in the game's menus, for computers that struggle with the effects.
    pub lite_mode: bool,
    /// The launcher already suggested lite mode (it asks once).
    pub lite_prompted: bool,
    /// "Playing Aerion: Minecraft <version>" on the player's Discord profile while a game runs.
    pub discord_presence: bool,
    /// Download a launcher update in the background as soon as it is found.
    pub update_in_background: bool,
    /// Look for mod updates of every instance in the background (at start, then every 6 h).
    pub check_mod_updates: bool,
    /// Download newer versions of the Aerion mod between launcher releases
    /// ([`crate::aerion_mod::update`]).
    pub aerion_mod_updates: bool,
    /// The player model on the home screen turns its head towards the cursor.
    pub follow_cursor: bool,
    pub layout: LayoutPrefs,
    /// Version whose "What's new" notes the user has seen; `None` before 0.1.9.
    pub last_seen_version: Option<String>,
    pub game_ui: GameUiPrefs,
    /// Experimental: widget dashboards and user-made pages.
    pub experimental_widgets: bool,
    /// With experimental widgets: the home screen is the `home` dashboard.
    pub home_dashboard: bool,
    pub dashboards: Vec<Dashboard>,
    /// Friends to join (no server of ours involved: they share an e4mc or LAN address).
    pub friends: Vec<crate::friends::Friend>,
}

/// Reject launch settings that would break every start; the same rules hold globally and for
/// one instance.
pub fn validate_launch_overrides(
    jvm_args: &[String],
    game_args: &[String],
    memory_mb: [Option<u32>; 2],
    env_vars: &BTreeMap<String, String>,
) -> Result<()> {
    crate::java::flags::validate_syntax(jvm_args)?;
    if game_args.iter().any(|a| a.contains(['\0', '\n', '\r'])) {
        return Err(crate::Error::Invalid(
            "game arguments may not contain line breaks".into(),
        ));
    }
    if memory_mb
        .into_iter()
        .flatten()
        .any(|m| !(256..=262_144).contains(&m))
    {
        return Err(crate::Error::Invalid(
            "memory must be between 256 MB and 256 GB".into(),
        ));
    }
    if env_vars
        .keys()
        .any(|k| k.is_empty() || k.contains(['=', '\0']))
    {
        return Err(crate::Error::Invalid(
            "invalid environment variable name".into(),
        ));
    }
    Ok(())
}

impl Default for Settings {
    fn default() -> Self {
        Self {
            language: None,
            theme: "amber".into(),
            theme_follow_system: false,
            theme_light: "light".into(),
            theme_dark: "amber".into(),
            data_dir: None,
            java_overrides: BTreeMap::new(),
            java_auto_install: true,
            max_memory_mb: None,
            min_memory_mb: None,
            jvm_preset: JvmPreset::Standard,
            java_auto: None,
            jvm_args: vec![],
            game_args: vec![],
            resolution: None,
            fullscreen: false,
            env_vars: BTreeMap::new(),
            wrapper: None,
            linux_launch: Default::default(),
            aerion_server: false,
            chat: false,
            chat_hidden: false,
            download_concurrency: 12,
            proxy: None,
            after_launch: AfterLaunch::Minimize,
            close_to_tray: false,
            show_console_on_launch: false,
            msa_client_id: None,
            mod_source: ModSource::Modrinth,
            client_id: String::new(),
            onboarding_done: false,
            last_instance: None,
            selected_account: None,
            check_updates: true,
            lite_mode: false,
            lite_prompted: false,
            discord_presence: true,
            update_in_background: true,
            check_mod_updates: true,
            aerion_mod_updates: true,
            follow_cursor: true,
            layout: LayoutPrefs::default(),
            last_seen_version: None,
            game_ui: GameUiPrefs::default(),
            experimental_widgets: false,
            home_dashboard: false,
            dashboards: Vec::new(),
            friends: Vec::new(),
        }
    }
}

impl Settings {
    pub async fn load(paths: &Paths) -> Result<Self> {
        let file = paths.settings_file();
        let mut s = match read_json::<Settings>(&file).await {
            Ok(Some(s)) => s,
            Ok(None) => Settings::default(),
            Err(e) => {
                // Keep the broken file for the user and start from defaults.
                tracing::warn!(error = %e, "settings.json is invalid; using defaults");
                let _ = tokio::fs::rename(&file, file.with_extension("json.broken")).await;
                Settings::default()
            }
        };
        if s.client_id.is_empty() {
            use base64::Engine as _;
            let id = uuid::Uuid::new_v4().to_string();
            s.client_id = base64::engine::general_purpose::STANDARD.encode(id);
            s.save(paths).await?;
        }
        s.download_concurrency = s.download_concurrency.clamp(1, 64);
        Ok(s)
    }

    pub fn validate(&self) -> Result<()> {
        validate_launch_overrides(
            &self.jvm_args,
            &self.game_args,
            [self.max_memory_mb, self.min_memory_mb],
            &self.env_vars,
        )?;
        crate::friends::validate(&self.friends)?;
        let id_ok = |id: &str| {
            !id.is_empty()
                && id.len() <= 40
                && id
                    .bytes()
                    .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
        };
        if self.dashboards.len() > 16
            || self.dashboards.iter().any(|d| {
                !id_ok(&d.id)
                    || d.name.chars().count() > 40
                    || !id_ok(&d.icon)
                    || d.widgets.len() > 40
                    || d.widgets.iter().any(|w| {
                        !id_ok(&w.id)
                            || !id_ok(&w.kind)
                            || !(1..=12).contains(&w.w)
                            || !(1..=12).contains(&w.h)
                            || u16::from(w.x) + u16::from(w.w) > 12
                            || w.y > 200
                            || w.config.len() > 12
                            || w.config.iter().any(|(k, v)| k.len() > 32 || v.len() > 4000)
                    })
            })
        {
            return Err(crate::Error::Invalid("invalid dashboard".into()));
        }
        let l = &self.layout;
        if l.nav.len() > 64
            || l.home.len() > 64
            || l.nav.iter().chain(&l.home).any(|i| {
                i.id.is_empty()
                    || i.id.len() > 32
                    || !i.id.bytes().all(|b| b.is_ascii_alphanumeric())
            })
            || !matches!(l.home_player.as_str(), "right" | "left" | "hidden")
        {
            return Err(crate::Error::Invalid("invalid layout".into()));
        }
        Ok(())
    }

    pub async fn save(&self, paths: &Paths) -> Result<()> {
        write_json(paths.settings_file(), self).await
    }

    /// These settings with `other`'s values for what belongs to one computer (folders, Java
    /// paths, this install's id, the last account and instance used).
    pub fn with_machine_values_of(mut self, other: &Settings) -> Settings {
        // What could run a program or code on this computer never comes from a settings file
        // made elsewhere (and isn't written into one).
        self.jvm_args = other.jvm_args.clone();
        self.game_args = other.game_args.clone();
        self.env_vars = other.env_vars.clone();
        self.wrapper = other.wrapper.clone();
        self.linux_launch = other.linux_launch.clone();
        self.data_dir = other.data_dir.clone();
        self.java_overrides = other.java_overrides.clone();
        self.client_id = other.client_id.clone();
        self.selected_account = other.selected_account.clone();
        self.last_instance = other.last_instance.clone();
        self.last_seen_version = other.last_seen_version.clone();
        self
    }

    /// Client ID from the environment (or build) first, then settings.
    pub fn effective_client_id(&self) -> Option<String> {
        std::env::var("LAUNCHER_MSA_CLIENT_ID")
            .ok()
            .or_else(|| option_env!("LAUNCHER_MSA_CLIENT_ID").map(str::to_owned))
            .filter(|s| !s.trim().is_empty())
            .or_else(|| self.msa_client_id.clone())
            .map(|s| s.trim().to_owned())
            .filter(|s| !s.is_empty())
    }
}
