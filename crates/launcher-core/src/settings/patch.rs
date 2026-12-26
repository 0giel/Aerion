//! Changing part of the settings. Whoever changes something (the window, a launch, the chat)
//! names only what it changes, so nobody writes an old copy over somebody else's change.

use serde_json::{Map, Value};

use super::Settings;
use crate::error::{Error, Result};

/// Groups of settings with a fixed set of fields: a patch of one names only the fields it
/// changes. Everything else is replaced whole (a list, or a map whose keys can be removed).
const GROUPS: &[&str] = &["layout", "gameUi"];

impl Settings {
    /// These settings with the values of `patch` (a JSON object, names as in `settings.json`).
    pub fn patched(&self, patch: Map<String, Value>) -> Result<Settings> {
        let invalid = |e: serde_json::Error| Error::Invalid(format!("settings: {e}"));
        let Value::Object(mut all) = serde_json::to_value(self).map_err(invalid)? else {
            unreachable!("a struct is a JSON object");
        };
        for (key, value) in patch {
            match (all.get_mut(&key), value) {
                (Some(Value::Object(group)), Value::Object(fields))
                    if GROUPS.contains(&key.as_str()) =>
                {
                    group.extend(fields);
                }
                (_, value) => {
                    all.insert(key, value);
                }
            }
        }
        let mut next: Settings = serde_json::from_value(Value::Object(all)).map_err(invalid)?;
        // The generated id stays the same whatever the patch says.
        next.client_id = self.client_id.clone();
        Ok(next)
    }

    /// Spaces and empty texts gone and numbers within their limits, as the settings are saved.
    pub fn tidied(mut self) -> Settings {
        let filled = |s: Option<String>| s.map(|s| s.trim().to_owned()).filter(|s| !s.is_empty());
        self.download_concurrency = self.download_concurrency.clamp(1, 64);
        self.wrapper = filled(self.wrapper);
        self.proxy = filled(self.proxy);
        self.msa_client_id = filled(self.msa_client_id);
        self
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    fn patch(v: Value) -> Map<String, Value> {
        v.as_object().unwrap().clone()
    }

    #[test]
    fn changes_only_what_the_patch_names() {
        let mut s = Settings {
            chat: true,
            last_instance: Some("a".into()),
            client_id: "id".into(),
            ..Settings::default()
        };
        s.layout.nav_side = "left".into();
        let next = s
            .patched(patch(json!({ "theme": "light", "clientId": "other" })))
            .unwrap();
        assert_eq!(next.theme, "light");
        assert!(next.chat);
        assert_eq!(next.last_instance.as_deref(), Some("a"));
        assert_eq!(next.client_id, "id");
        assert_eq!(next.layout, s.layout);
    }

    #[test]
    fn groups_change_by_field_and_maps_whole() {
        let mut s = Settings::default();
        s.layout.nav_side = "left".into();
        s.env_vars.insert("OLD".into(), "1".into());
        let next = s
            .patched(patch(
                json!({ "layout": { "uiScale": 110 }, "envVars": { "NEW": "1" } }),
            ))
            .unwrap();
        assert_eq!(next.layout.ui_scale, 110);
        assert_eq!(next.layout.nav_side, "left");
        assert_eq!(next.env_vars.keys().collect::<Vec<_>>(), ["NEW"]);
        // An optional value goes away with null.
        let s = next.patched(patch(json!({ "maxMemoryMb": 4096 }))).unwrap();
        assert_eq!(s.max_memory_mb, Some(4096));
        let s = s.patched(patch(json!({ "maxMemoryMb": null }))).unwrap();
        assert_eq!(s.max_memory_mb, None);
    }

    #[test]
    fn refuses_values_of_the_wrong_kind() {
        let s = Settings::default();
        assert!(s.patched(patch(json!({ "liteMode": "yes" }))).is_err());
    }

    #[test]
    fn tidies_texts_and_numbers() {
        let s = Settings {
            wrapper: Some("  ".into()),
            msa_client_id: Some(" abc ".into()),
            download_concurrency: 500,
            ..Settings::default()
        }
        .tidied();
        assert_eq!(s.wrapper, None);
        assert_eq!(s.msa_client_id.as_deref(), Some("abc"));
        assert_eq!(s.download_concurrency, 64);
    }
}
