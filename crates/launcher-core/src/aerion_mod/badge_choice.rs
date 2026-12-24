//! Sharing the badge a player picked in the game (Game features → Badges → "My badge",
//! `features.badges.options.mine` in `hud.json`) with everyone, through the Aerion server.
//!
//! Only accounts that own a badge in the list ever sign in to the server, and only when their
//! choice differs from what was last sent (`badge-shared.json`). Players without a badge never
//! reach the server, so it keeps nothing about them.

use std::collections::BTreeMap;
use std::path::PathBuf;

use crate::accounts::{AccountKind, Accounts};
use crate::aerion_server::{self as server, Server};
use crate::auth::Endpoints;
use crate::engine::Engine;
use crate::error::Result;
use crate::paths::Paths;

/// What was last sent per account id (`auto`, `none` or a badge id).
fn shared_file(paths: &Paths) -> PathBuf {
    paths.aerion_mod_dir().join("badge-shared.json")
}

async fn shared(paths: &Paths) -> BTreeMap<String, String> {
    crate::util::fs::read_json(shared_file(paths))
        .await
        .ok()
        .flatten()
        .unwrap_or_default()
}

/// What to send for a player with `owned` badges who picked `pick` in the game: the badge,
/// `none`, or `auto` for anything else (the list's first).
fn choice(pick: &str, owned: &[String]) -> String {
    if pick == super::badges::HIDDEN || owned.iter().any(|b| b == pick) {
        pick.to_owned()
    } else {
        "auto".to_owned()
    }
}

/// The game's pick (`features.badges.options.mine`), `auto` when unset.
async fn game_pick(paths: &Paths) -> String {
    let hud = super::hud::load(paths).await;
    hud.features
        .badges
        .options
        .get("mine")
        .cloned()
        .unwrap_or_else(|| "auto".to_owned())
}

/// Sends the game's badge choice for every Microsoft account on this computer that owns a badge
/// (the choice in `hud.json` is one for the whole computer, as in the game). Errors only end this
/// try; the next one (a few minutes later, or the next game) tries again. `false` when something
/// that needed sending wasn't sent.
pub async fn share(
    engine: &Engine,
    accounts: &Accounts,
    ep: &Endpoints,
    client_id: Option<&str>,
) -> bool {
    let Some(owners) = super::badges::owners(engine).await else {
        return false;
    };
    let pick = game_pick(&engine.paths).await;
    let mut sent = shared(&engine.paths).await;
    let server = Server::current();
    let mut changed = false;
    let mut all_sent = true;
    for account in accounts.state().await.accounts {
        if account.kind != AccountKind::Microsoft || account.needs_relogin {
            continue;
        }
        let Some(owned) = owners.get(&account.id) else {
            continue;
        };
        let value = choice(&pick, owned);
        // Nothing saved on the server yet and nothing to save: no need to sign in at all.
        let previous = sent.get(&account.id).map(String::as_str).unwrap_or("auto");
        if previous == value {
            continue;
        }
        match send(engine, accounts, ep, client_id, &server, &account, &value).await {
            Ok(()) => {
                tracing::info!(account = %account.username, badge = %value, "badge choice shared");
                sent.insert(account.id.clone(), value);
                changed = true;
            }
            Err(e) => {
                tracing::warn!(error = %e, "badge choice not shared, trying later");
                all_sent = false;
            }
        }
    }
    if changed {
        let _ = crate::util::fs::write_json(shared_file(&engine.paths), &sent).await;
    }
    all_sent
}

/// A session for the account: the kept one, or a new sign-in (kept for next time).
async fn session(
    engine: &Engine,
    accounts: &Accounts,
    ep: &Endpoints,
    client_id: Option<&str>,
    server: &Server,
    account: &crate::accounts::Account,
    renew: bool,
) -> Result<String> {
    if !renew && let Some(t) = accounts.aerion_session(&account.id)? {
        return Ok(t);
    }
    let token = accounts
        .background_token(&account.id, &engine.http, ep, client_id)
        .await?;
    let session =
        server::sign_in(&engine.http, server, &token, &account.id, &account.username).await?;
    accounts.set_aerion_session(&account.id, Some(&session))?;
    Ok(session)
}

/// Runs `call` with a session; when the server no longer knows it, signs in again once.
async fn with_session<F, Fut>(
    engine: &Engine,
    accounts: &Accounts,
    ep: &Endpoints,
    client_id: Option<&str>,
    server: &Server,
    account: &crate::accounts::Account,
    call: F,
) -> Result<()>
where
    F: Fn(String) -> Fut,
    Fut: std::future::Future<Output = Result<()>>,
{
    let s = session(engine, accounts, ep, client_id, server, account, false).await?;
    match call(s).await {
        Err(e) if server::is_unauthorized(&e) => {
            let s = session(engine, accounts, ep, client_id, server, account, true).await?;
            call(s).await
        }
        other => other,
    }
}

async fn send(
    engine: &Engine,
    accounts: &Accounts,
    ep: &Endpoints,
    client_id: Option<&str>,
    server: &Server,
    account: &crate::accounts::Account,
    value: &str,
) -> Result<()> {
    with_session(
        engine,
        accounts,
        ep,
        client_id,
        server,
        account,
        |s| async move { server::set_badge(&engine.http, server, &s, value).await },
    )
    .await
}

/// "Delete my data" for one account: everything the server keeps goes, the session is
/// forgotten. The current choice is noted as sent, so the next game doesn't sign in again
/// (choosing another badge later does: that is sharing it anew).
pub async fn delete_my_data(
    engine: &Engine,
    accounts: &Accounts,
    ep: &Endpoints,
    client_id: Option<&str>,
    account_id: &str,
) -> Result<()> {
    let account = accounts
        .get(account_id)
        .await
        .ok_or(crate::error::AuthError::NoAccount)?;
    let server = Server::current();
    with_session(engine, accounts, ep, client_id, &server, &account, |s| {
        let server = server.clone();
        async move { server::delete_me(&engine.http, &server, &s).await }
    })
    .await?;
    accounts.set_aerion_session(account_id, None)?;
    let owned = super::badges::owners(engine)
        .await
        .and_then(|mut o| o.remove(account_id))
        .unwrap_or_default();
    let mut sent = shared(&engine.paths).await;
    sent.insert(
        account_id.to_owned(),
        choice(&game_pick(&engine.paths).await, &owned),
    );
    let _ = crate::util::fs::write_json(shared_file(&engine.paths), &sent).await;
    super::badges::refresh(engine).await;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_own_badges_are_sent() {
        let owned = vec!["creator".to_owned(), "tester".to_owned()];
        assert_eq!(choice("tester", &owned), "tester");
        assert_eq!(choice("none", &owned), "none");
        assert_eq!(choice("bugHunter", &owned), "auto");
        assert_eq!(choice("auto", &owned), "auto");
    }
}
