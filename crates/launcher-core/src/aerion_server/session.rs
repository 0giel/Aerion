//! A session on the Aerion server for one account: the one kept in the keyring, or a new
//! sign-in. One sign-in at a time per account, so the badge sync and the chat never both sign in.

use std::collections::HashMap;
use std::sync::{Arc, Mutex, OnceLock};

use super::{Server, is_unauthorized, sign_in};
use crate::accounts::{Account, AccountKind, Accounts};
use crate::auth::Endpoints;
use crate::error::{AuthError, Result};
use crate::net::client::Http;

/// What signing in needs.
pub struct Signer<'a> {
    pub http: &'a Http,
    pub accounts: &'a Accounts,
    pub ep: &'a Endpoints,
    pub client_id: Option<&'a str>,
    pub server: Server,
}

fn lock_of(account_id: &str) -> Arc<tokio::sync::Mutex<()>> {
    static LOCKS: OnceLock<Mutex<HashMap<String, Arc<tokio::sync::Mutex<()>>>>> = OnceLock::new();
    let mut map = LOCKS
        .get_or_init(Default::default)
        .lock()
        .unwrap_or_else(|e| e.into_inner());
    map.entry(account_id.to_owned()).or_default().clone()
}

/// Debug builds only: `AERION_TEST_SESSION` is used as the session of any account, for tests
/// with offline accounts against a test server.
fn test_session() -> Option<String> {
    cfg!(debug_assertions)
        .then(|| std::env::var("AERION_TEST_SESSION").ok())
        .flatten()
}

/// Whether this account can have a session at all (Microsoft, signed in; any in tests).
pub fn can_sign_in(account: &Account) -> bool {
    test_session().is_some() || (account.kind == AccountKind::Microsoft && !account.needs_relogin)
}

impl Signer<'_> {
    async fn session(&self, account: &Account, renew: bool) -> Result<String> {
        if let Some(t) = test_session() {
            return Ok(t);
        }
        let lock = lock_of(&account.id);
        let _g = lock.lock().await;
        if !renew && let Some(t) = self.accounts.aerion_session(&account.id)? {
            return Ok(t);
        }
        if !can_sign_in(account) {
            return Err(AuthError::SessionExpired.into());
        }
        let token = self
            .accounts
            .background_token(&account.id, self.http, self.ep, self.client_id)
            .await?;
        let session = sign_in(
            self.http,
            &self.server,
            &token,
            &account.id,
            &account.username,
        )
        .await?;
        self.accounts
            .set_aerion_session(&account.id, Some(&session))?;
        Ok(session)
    }

    /// Runs `call` with a session; when the server no longer knows it, signs in again once.
    pub async fn with_session<T, F, Fut>(&self, account: &Account, call: F) -> Result<T>
    where
        F: Fn(String) -> Fut,
        Fut: std::future::Future<Output = Result<T>>,
    {
        let s = self.session(account, false).await?;
        match call(s).await {
            Err(e) if is_unauthorized(&e) && test_session().is_none() => {
                let s = self.session(account, true).await?;
                call(s).await
            }
            other => other,
        }
    }

    /// Forgets the kept session (after "delete my data").
    pub fn forget(&self, account: &Account) -> Result<()> {
        self.accounts.set_aerion_session(&account.id, None)
    }
}
