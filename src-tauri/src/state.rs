//! Application state shared by all commands.

use std::sync::{Arc, Mutex};

use launcher_core::accounts::{Accounts, KeyringStore, SecretStore};
use launcher_core::auth::Endpoints;
use launcher_core::auth::msa::DeviceCode;
use launcher_core::game::textures::Textures;
use launcher_core::instances::InstanceManager;
use launcher_core::mods::curseforge::CurseForge;
use launcher_core::mods::modrinth::Modrinth;
use launcher_core::outfits::Outfits;
use launcher_core::paths::Paths;
use launcher_core::settings::Settings;
use launcher_core::skins::SkinLibrary;
use launcher_core::{Engine, Result};
use tokio::sync::RwLock;
use tokio_util::sync::CancellationToken;

use crate::games::GameRegistry;
use crate::tasks::TaskRegistry;

pub const KEYRING_SERVICE: &str = "aerion";
pub const CF_KEY_ENTRY: &str = "curseforge-api-key";

/// Built from `mod/` by `scripts/build-mod.sh`, one jar per supported Minecraft version.
const AERION_MOD_JARS: &[(&str, &[u8])] = &[
    ("26.4", include_bytes!("../resources/aerion-ui-26.4.jar")),
    ("26.3", include_bytes!("../resources/aerion-ui-26.3.jar")),
    (
        "1.21.11",
        include_bytes!("../resources/aerion-ui-1.21.11.jar"),
    ),
];

/// The Aerion mod ships inside the launcher; games load it from the data folder. Written at
/// start and again before each launch: another Aerion sharing the folder (an installed release
/// next to a test build) may have put its own copy there meanwhile.
pub fn install_bundled_mod(paths: &Paths) {
    for (version, bytes) in AERION_MOD_JARS {
        if let Err(e) = launcher_core::aerion_mod::install_jar(paths, version, bytes) {
            tracing::warn!(error = %e, version, "can't install the Aerion mod");
        }
    }
}

pub struct AppState {
    pub paths: Paths,
    /// Damaged data files found at startup, until the player chooses what to do.
    pub startup_issues: std::sync::Mutex<Vec<launcher_core::rescue::StartupIssue>>,
    pub settings: RwLock<Settings>,
    pub engine: RwLock<Engine>,
    pub accounts: Accounts,
    pub instances: InstanceManager,
    pub skins: SkinLibrary,
    pub outfits: Outfits,
    pub textures: Textures,
    pub tasks: TaskRegistry,
    pub games: GameRegistry,
    pub endpoints: Endpoints,
    pub keyring: Arc<KeyringStore>,
    /// Google Drive backups.
    pub cloud: crate::commands::cloud::CloudRuntime,
    /// Friends' chat ([`crate::chat`]).
    pub chat: crate::chat::ChatService,
    pub cf_key: RwLock<Option<String>>,
    pub cf_key_from_env: bool,
    pub login: Mutex<Option<CancellationToken>>,
    pub device_code: tokio::sync::Mutex<Option<DeviceCode>>,
    /// Mod updates found per instance (background check or the Content tab).
    pub content_updates: tokio::sync::RwLock<
        std::collections::HashMap<String, Vec<launcher_core::mods::content::UpdateInfo>>,
    >,
    /// Held while a game's mods change from its menu, or the waiting changes are applied.
    pub game_mods: tokio::sync::Mutex<()>,
    /// Resource sampler of the performance page (created on first use).
    pub perf: tokio::sync::Mutex<Option<launcher_core::perf::Monitor>>,
    /// Found by `check_app_update`, installed by `install_app_update`.
    pub pending_update: tokio::sync::Mutex<Option<tauri_plugin_updater::Update>>,
    /// A downloaded launcher update (its version and installer) waiting to be installed.
    pub downloaded_update: tokio::sync::Mutex<Option<(String, Vec<u8>)>>,
}

impl AppState {
    pub async fn init() -> Result<Self> {
        let base = Paths::detect()?;
        let settings = Settings::load(&base).await?;
        let paths = base.with_data_dir(settings.data_dir.clone());
        for dir in [
            paths.root.clone(),
            paths.data.clone(),
            paths.instances_dir(),
            paths.themes_dir(),
            paths.logs_dir(),
        ] {
            let _ = tokio::fs::create_dir_all(&dir).await;
        }
        let startup_issues = {
            let p = paths.clone();
            tokio::task::spawn_blocking(move || launcher_core::rescue::scan_paths(&p))
                .await
                .unwrap_or_default()
        };
        let engine = Engine::new(paths.clone(), &settings)?;
        let keyring = Arc::new(KeyringStore::new(KEYRING_SERVICE));
        let env_key = std::env::var("CURSEFORGE_API_KEY")
            .ok()
            .filter(|k| !k.trim().is_empty());
        let cf_key_from_env = env_key.is_some();
        let cf_key = match env_key {
            Some(k) => Some(k),
            None => {
                let k = keyring.clone();
                tokio::task::spawn_blocking(move || k.get(CF_KEY_ENTRY).ok().flatten())
                    .await
                    .ok()
                    .flatten()
            }
        };
        install_bundled_mod(&paths);
        Ok(Self {
            accounts: Accounts::new(paths.accounts_file(), keyring.clone()),
            instances: InstanceManager::new(paths.instances_dir()),
            skins: SkinLibrary::new(paths.skins_dir()),
            outfits: Outfits::new(paths.skins_dir()),
            textures: Textures::default(),
            settings: RwLock::new(settings),
            engine: RwLock::new(engine),
            tasks: TaskRegistry::default(),
            games: GameRegistry::default(),
            endpoints: Endpoints::default(),
            keyring,
            cloud: crate::commands::cloud::CloudRuntime::new(),
            chat: Default::default(),
            cf_key: RwLock::new(cf_key),
            cf_key_from_env,
            login: Mutex::new(None),
            device_code: tokio::sync::Mutex::new(None),
            content_updates: Default::default(),
            game_mods: tokio::sync::Mutex::new(()),
            perf: tokio::sync::Mutex::new(None),
            pending_update: tokio::sync::Mutex::new(None),
            downloaded_update: tokio::sync::Mutex::new(None),
            startup_issues: std::sync::Mutex::new(startup_issues),
            paths,
        })
    }

    pub async fn engine(&self) -> Engine {
        self.engine.read().await.clone()
    }

    pub async fn modrinth(&self) -> Modrinth {
        let e = self.engine().await;
        Modrinth::new(e.http.clone(), e.cache.clone())
    }

    pub async fn curseforge(&self) -> CurseForge {
        let e = self.engine().await;
        CurseForge::new(e.http.clone(), self.cf_key.read().await.clone())
    }
}

#[cfg(test)]
mod tests {
    #[test]
    fn a_bundled_mod_jar_for_every_supported_version() {
        let bundled: Vec<&str> = super::AERION_MOD_JARS.iter().map(|(v, _)| *v).collect();
        let builds: Vec<&str> = launcher_core::aerion_mod::builds().collect();
        assert_eq!(bundled, builds);
    }

    #[test]
    fn mod_updates_are_checked_with_the_updater_key() {
        let conf: serde_json::Value =
            serde_json::from_str(include_str!("../tauri.conf.json")).unwrap();
        assert_eq!(
            conf["plugins"]["updater"]["pubkey"],
            launcher_core::aerion_mod::update::PUBLIC_KEY
        );
    }
}
