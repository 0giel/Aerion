//! Outfits: a skin from the library and a cape under one name, put on together.
//!
//! They are kept beside the skins, in `skins/outfits.json`, so the launcher's export takes them too.

use std::path::PathBuf;

use serde::{Deserialize, Serialize};
use tokio::sync::Mutex;

use crate::error::{Error, Result};
use crate::skins::{SkinLibrary, mojang_texture_url};
use crate::util::fs::{read_json_or_keep, write_json};
use crate::util::names::validate_display_name;
use crate::util::now_secs;

const INDEX: &str = "outfits.json";

/// A cape as it was when the outfit was made: capes belong to the account, but the outfit's
/// picture is shown without asking Minecraft services for them.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct OutfitCape {
    /// Mojang's texture id.
    pub id: String,
    pub url: String,
    pub name: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct Outfit {
    pub id: String,
    pub name: String,
    pub skin_id: String,
    /// `None`: worn without a cape.
    pub cape: Option<OutfitCape>,
    pub added_at: i64,
}

/// What the player chooses in an outfit.
#[derive(Debug, Clone, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct OutfitChoice {
    pub name: String,
    pub skin_id: String,
    pub cape: Option<OutfitCape>,
}

impl OutfitChoice {
    fn check(self) -> Result<Self> {
        let cape = match self.cape {
            None => None,
            Some(c) if c.id.is_empty() => return Err(Error::Invalid("a cape without id".into())),
            Some(c) => Some(OutfitCape {
                url: mojang_texture_url(&c.url)
                    .ok_or_else(|| Error::Invalid("capes come only from Mojang".into()))?,
                ..c
            }),
        };
        Ok(Self {
            name: validate_display_name(&self.name)?,
            cape,
            ..self
        })
    }
}

pub struct Outfits {
    dir: PathBuf,
    lock: Mutex<()>,
}

impl Outfits {
    /// `dir`: the skin library's folder.
    pub fn new(dir: PathBuf) -> Self {
        Self {
            dir,
            lock: Mutex::new(()),
        }
    }

    /// In the order they were made; those whose skin was deleted are left out.
    pub async fn list(&self, skins: &SkinLibrary) -> Vec<Outfit> {
        let mut all: Vec<Outfit> = read_json_or_keep(self.dir.join(INDEX)).await;
        all.retain(|o| {
            skins.file(&o.skin_id).is_ok_and(|f| f.is_file())
                && o.cape
                    .as_ref()
                    .is_none_or(|c| mojang_texture_url(&c.url).as_deref() == Some(c.url.as_str()))
        });
        all.sort_by_key(|o| o.added_at);
        all
    }

    /// Makes an outfit, or changes the one with this `id`.
    pub async fn save(
        &self,
        skins: &SkinLibrary,
        id: Option<&str>,
        choice: OutfitChoice,
    ) -> Result<Outfit> {
        let OutfitChoice {
            name,
            skin_id,
            cape,
        } = choice.check()?;
        if !skins.file(&skin_id)?.is_file() {
            return Err(Error::Invalid(format!("unknown skin {skin_id}")));
        }
        let _g = self.lock.lock().await;
        let mut all = self.list(skins).await;
        let mut outfit = Outfit {
            id: uuid::Uuid::new_v4().simple().to_string(),
            name,
            skin_id,
            cape,
            added_at: now_secs(),
        };
        match id {
            None => all.push(outfit.clone()),
            Some(id) => {
                let old = all
                    .iter_mut()
                    .find(|o| o.id == id)
                    .ok_or_else(|| Error::Invalid(format!("unknown outfit {id}")))?;
                outfit.id.clone_from(&old.id);
                outfit.added_at = old.added_at;
                *old = outfit.clone();
            }
        }
        write_json(self.dir.join(INDEX), &all).await?;
        Ok(outfit)
    }

    pub async fn delete(&self, skins: &SkinLibrary, id: &str) -> Result<()> {
        let _g = self.lock.lock().await;
        let mut all = self.list(skins).await;
        all.retain(|o| o.id != id);
        write_json(self.dir.join(INDEX), &all).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::skins::SkinVariant;
    use crate::util::image::test_png;

    fn choice(name: &str, skin_id: &str, cape_url: Option<&str>) -> OutfitChoice {
        OutfitChoice {
            name: name.into(),
            skin_id: skin_id.into(),
            cape: cape_url.map(|url| OutfitCape {
                id: "c1".into(),
                url: url.into(),
                name: "Migrator".into(),
            }),
        }
    }

    #[tokio::test]
    async fn made_changed_and_gone_with_their_skin() {
        let dir = tempfile::tempdir().unwrap();
        let skins = SkinLibrary::new(dir.path().join("skins"));
        let outfits = Outfits::new(dir.path().join("skins"));
        let skin = skins
            .add("Alex", SkinVariant::Slim, &test_png(64, 64))
            .await
            .unwrap();
        let cape = "http://textures.minecraft.net/texture/cape";
        let a = outfits
            .save(&skins, None, choice(" Zima ", &skin.id, Some(cape)))
            .await
            .unwrap();
        assert_eq!(a.name, "Zima");
        assert_eq!(
            a.cape.as_ref().unwrap().url,
            "https://textures.minecraft.net/texture/cape"
        );
        let b = outfits
            .save(&skins, Some(&a.id), choice("Lato", &skin.id, None))
            .await
            .unwrap();
        assert_eq!(
            (b.id.as_str(), b.added_at, &b.cape),
            (a.id.as_str(), a.added_at, &None)
        );
        assert_eq!(outfits.list(&skins).await, vec![b]);

        skins.delete(&skin.id).await.unwrap();
        assert!(outfits.list(&skins).await.is_empty());
    }

    #[tokio::test]
    async fn refuses_what_it_cannot_put_on() {
        let dir = tempfile::tempdir().unwrap();
        let skins = SkinLibrary::new(dir.path().join("skins"));
        let outfits = Outfits::new(dir.path().join("skins"));
        let skin = skins
            .add("Alex", SkinVariant::Slim, &test_png(64, 64))
            .await
            .unwrap();
        let unknown = "0".repeat(32);
        for bad in [
            choice("", &skin.id, None),
            choice("a", &unknown, None),
            choice("a", "../skins", None),
            choice("a", &skin.id, Some("https://example.com/cape.png")),
        ] {
            assert!(outfits.save(&skins, None, bad).await.is_err());
        }
        let ok = choice("a", &skin.id, None);
        assert!(outfits.save(&skins, Some("nope"), ok).await.is_err());
    }
}
