//! For the status bar: are the services playing needs reachable? Each is asked once with a
//! short timeout; any answer that isn't a server error counts as working.

use std::time::Duration;

use serde::Serialize;

/// The services: sign-in (Microsoft, Xbox), Minecraft's own, and the one servers check players
/// with when they join.
pub const SERVICES: [(&str, &str); 4] = [
    ("microsoft", "https://login.microsoftonline.com/"),
    ("xbox", "https://user.auth.xboxlive.com/"),
    ("minecraft", "https://api.minecraftservices.com/"),
    ("session", "https://sessionserver.mojang.com/"),
];

#[derive(Debug, Clone, Default, Serialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ServiceStatus {
    /// Some service answered (else: no internet, or all down at once).
    pub online: bool,
    /// Services that didn't answer or answered with a server error.
    pub down: Vec<String>,
    /// The selected account must sign in again.
    pub relogin: bool,
}

/// `answers`: each service's HTTP status, `None` when it didn't answer at all.
pub fn classify(answers: &[(&str, Option<u16>)]) -> ServiceStatus {
    let works = |code: &Option<u16>| matches!(code, Some(c) if !matches!(c, 500 | 502 | 503 | 504));
    ServiceStatus {
        online: answers.iter().any(|(_, c)| c.is_some()),
        down: answers
            .iter()
            .filter(|(_, c)| !works(c))
            .map(|(n, _)| (*n).to_string())
            .collect(),
        relogin: false,
    }
}

/// Ask every service at once.
pub async fn probe(client: &reqwest::Client) -> ServiceStatus {
    let asks = SERVICES.iter().map(|(name, url)| async move {
        let code = client
            .get(*url)
            .timeout(Duration::from_secs(8))
            .send()
            .await
            .ok()
            .map(|r| r.status().as_u16());
        (*name, code)
    });
    let answers = futures_util::future::join_all(asks).await;
    classify(&answers)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn classifies() {
        let all_ok = classify(&[("a", Some(200)), ("b", Some(404)), ("c", Some(401))]);
        assert!(all_ok.online && all_ok.down.is_empty());
        let one_down = classify(&[("a", Some(200)), ("b", Some(503)), ("c", None)]);
        assert!(one_down.online);
        assert_eq!(one_down.down, vec!["b".to_string(), "c".to_string()]);
        let offline = classify(&[("a", None), ("b", None)]);
        assert!(!offline.online && offline.down.len() == 2);
    }
}
