//! World backups on the player's Google Drive.
//!
//! Sign-in is the installed-app flow (authorization code + PKCE through a loopback redirect)
//! with only the `drive.file` scope: the launcher sees nothing on the Drive but the files it
//! made itself, kept in one "Aerion" folder. The refresh token lives in the OS keyring; the
//! rest (which worlds go up, how many copies stay) in `cloud.json`.

use std::collections::{BTreeMap, BTreeSet};
use std::path::{Path, PathBuf};
use std::time::Duration;

use serde::{Deserialize, Serialize};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;
use tokio_util::sync::CancellationToken;

use crate::auth::msa::{accept_code, pkce_pair, random_b64};
use crate::error::{AuthError, Error, IoContext, Result};
use crate::net::client::{Http, check, json};
use crate::progress::TaskCtx;

pub const SCOPE: &str = "https://www.googleapis.com/auth/drive.file";
/// Keyring entry of the refresh token.
pub const SECRET_KEY: &str = "google-drive";
const FOLDER_NAME: &str = "Aerion";
const FOLDER_MIME: &str = "application/vnd.google-apps.folder";
/// Upload chunk: a multiple of 256 KiB, as resumable uploads require.
const CHUNK: usize = 8 * 1024 * 1024;

/// The launcher's OAuth client. Google's installed-app flow needs the secret too; it is not
/// confidential (every copy of a desktop app carries it) but stays out of the repository.
#[derive(Debug, Clone)]
pub struct GoogleApp {
    pub client_id: String,
    pub client_secret: String,
}

impl GoogleApp {
    /// From the environment, then the build. Debug builds also read the developer's
    /// `~/.config/aerion-signing/google-oauth.json` (the file Google Cloud Console gives).
    pub fn detect() -> Option<Self> {
        let pick = |run: Option<String>, built: Option<&str>| {
            run.or_else(|| built.map(str::to_owned))
                .map(|s| s.trim().to_owned())
                .filter(|s| !s.is_empty())
        };
        let id = pick(
            std::env::var("LAUNCHER_GOOGLE_CLIENT_ID").ok(),
            option_env!("LAUNCHER_GOOGLE_CLIENT_ID"),
        );
        let secret = pick(
            std::env::var("LAUNCHER_GOOGLE_CLIENT_SECRET").ok(),
            option_env!("LAUNCHER_GOOGLE_CLIENT_SECRET"),
        );
        if let (Some(client_id), Some(client_secret)) = (id, secret) {
            return Some(Self {
                client_id,
                client_secret,
            });
        }
        if cfg!(debug_assertions) {
            let file = directories::BaseDirs::new()?
                .home_dir()
                .join(".config/aerion-signing/google-oauth.json");
            return Self::from_console_json(&std::fs::read(file).ok()?);
        }
        None
    }

    /// The JSON Google Cloud Console downloads for a desktop client.
    pub fn from_console_json(bytes: &[u8]) -> Option<Self> {
        #[derive(Deserialize)]
        struct Inner {
            client_id: String,
            client_secret: String,
        }
        #[derive(Deserialize)]
        struct File {
            installed: Inner,
        }
        let f: File = serde_json::from_slice(bytes).ok()?;
        Some(Self {
            client_id: f.installed.client_id,
            client_secret: f.installed.client_secret,
        })
    }
}

/// Google's endpoints (tests point them at a local server).
#[derive(Debug, Clone)]
pub struct GoogleEndpoints {
    pub auth: String,
    pub token: String,
    pub revoke: String,
    pub api: String,
    pub upload: String,
}

impl Default for GoogleEndpoints {
    fn default() -> Self {
        Self {
            auth: "https://accounts.google.com/o/oauth2/v2/auth".into(),
            token: "https://oauth2.googleapis.com/token".into(),
            revoke: "https://oauth2.googleapis.com/revoke".into(),
            api: "https://www.googleapis.com/drive/v3".into(),
            upload: "https://www.googleapis.com/upload/drive/v3".into(),
        }
    }
}

#[derive(Debug, Clone)]
pub struct Tokens {
    pub access_token: String,
    pub refresh_token: String,
    /// Seconds the access token stays valid.
    pub expires_in: u64,
}

#[derive(Deserialize)]
struct TokenResponse {
    access_token: String,
    #[serde(default)]
    refresh_token: Option<String>,
    #[serde(default)]
    expires_in: Option<u64>,
}

#[derive(Deserialize)]
struct OAuthError {
    error: String,
    #[serde(default)]
    error_description: Option<String>,
}

async fn token_request(http: &Http, ep: &GoogleEndpoints, form: &[(&str, &str)]) -> Result<Tokens> {
    let resp = http.send(|c| c.post(&ep.token).form(form)).await?;
    let status = resp.status();
    let body = resp.bytes().await?;
    if !status.is_success() {
        return Err(match serde_json::from_slice::<OAuthError>(&body) {
            // Revoked, expired (7 days in testing mode) or the password changed.
            Ok(e) if e.error == "invalid_grant" => Error::CloudReconnect,
            Ok(e) if e.error == "access_denied" => AuthError::Declined.into(),
            Ok(e) => AuthError::OAuth {
                error: e.error,
                description: e.error_description,
            }
            .into(),
            Err(_) => Error::Http {
                status: status.as_u16(),
                url: ep.token.clone(),
                body: None,
            },
        });
    }
    let t: TokenResponse =
        serde_json::from_slice(&body).map_err(|e| Error::parse("token response", e))?;
    Ok(Tokens {
        access_token: t.access_token,
        refresh_token: t.refresh_token.unwrap_or_default(),
        expires_in: t.expires_in.unwrap_or(3600),
    })
}

/// A new access token from the stored refresh token.
pub async fn refresh(
    http: &Http,
    ep: &GoogleEndpoints,
    app: &GoogleApp,
    refresh_token: &str,
) -> Result<Tokens> {
    let mut t = token_request(
        http,
        ep,
        &[
            ("client_id", &app.client_id),
            ("client_secret", &app.client_secret),
            ("grant_type", "refresh_token"),
            ("refresh_token", refresh_token),
        ],
    )
    .await?;
    if t.refresh_token.is_empty() {
        t.refresh_token = refresh_token.to_owned();
    }
    Ok(t)
}

/// Best effort: tell Google the launcher no longer needs access.
pub async fn revoke(http: &Http, ep: &GoogleEndpoints, token: &str) {
    let _ = http
        .client()
        .post(&ep.revoke)
        .form(&[("token", token)])
        .timeout(Duration::from_secs(10))
        .send()
        .await;
}

/// A sign-in waiting for the browser to come back to the loopback port.
pub struct GoogleLogin {
    pub auth_url: String,
    redirect_uri: String,
    verifier: String,
    state: String,
    listeners: Vec<TcpListener>,
}

impl GoogleLogin {
    pub async fn start(ep: &GoogleEndpoints, app: &GoogleApp) -> Result<Self> {
        let listener = TcpListener::bind(("127.0.0.1", 0))
            .await
            .map_err(|e| Error::io("127.0.0.1", e))?;
        let port = listener
            .local_addr()
            .map_err(|e| Error::io("127.0.0.1", e))?
            .port();
        let redirect_uri = format!("http://127.0.0.1:{port}");
        let (verifier, challenge) = pkce_pair();
        let state = random_b64(16);
        let mut url = reqwest::Url::parse(&ep.auth).map_err(|e| Error::Invalid(e.to_string()))?;
        url.query_pairs_mut()
            .append_pair("client_id", &app.client_id)
            .append_pair("response_type", "code")
            .append_pair("redirect_uri", &redirect_uri)
            .append_pair("scope", SCOPE)
            .append_pair("state", &state)
            .append_pair("code_challenge", &challenge)
            .append_pair("code_challenge_method", "S256")
            // A refresh token comes only with offline access, and again only after consent.
            .append_pair("access_type", "offline")
            .append_pair("prompt", "consent select_account");
        Ok(Self {
            auth_url: url.to_string(),
            redirect_uri,
            verifier,
            state,
            listeners: vec![listener],
        })
    }

    pub async fn finish(
        self,
        http: &Http,
        ep: &GoogleEndpoints,
        app: &GoogleApp,
        cancel: &CancellationToken,
    ) -> Result<Tokens> {
        let code = tokio::select! {
            _ = cancel.cancelled() => return Err(Error::Cancelled),
            _ = tokio::time::sleep(Duration::from_secs(600)) => return Err(AuthError::Expired.into()),
            c = accept_code(&self.listeners, &self.state) => c?,
        };
        let t = token_request(
            http,
            ep,
            &[
                ("client_id", &app.client_id),
                ("client_secret", &app.client_secret),
                ("grant_type", "authorization_code"),
                ("code", &code),
                ("redirect_uri", &self.redirect_uri),
                ("code_verifier", &self.verifier),
            ],
        )
        .await?;
        if t.refresh_token.is_empty() {
            return Err(AuthError::OAuth {
                error: "no_refresh_token".into(),
                description: None,
            }
            .into());
        }
        Ok(t)
    }
}

/// A world backup on the Drive.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct CloudBackup {
    pub id: String,
    /// World folder inside `saves/`.
    pub world: String,
    pub world_name: String,
    /// Instance it came from (the id only means something on the same computer).
    pub instance_id: String,
    pub instance_name: String,
    pub game_version: String,
    /// Unix milliseconds of the backup.
    pub created: i64,
    pub size_bytes: u64,
}

/// What a new backup is labelled with on the Drive.
#[derive(Debug, Clone)]
pub struct BackupMeta {
    pub world: String,
    pub world_name: String,
    pub instance_id: String,
    pub instance_name: String,
    pub game_version: String,
    pub created_millis: i64,
}

impl BackupMeta {
    fn file_name(&self) -> String {
        let when = chrono::DateTime::from_timestamp_millis(self.created_millis)
            .map(|d| d.format("%Y-%m-%d %H-%M").to_string())
            .unwrap_or_default();
        let clean = |s: &str| s.replace(['/', '\\', ':'], "_");
        format!(
            "{} – {} – {when}.zip",
            clean(&self.instance_name),
            clean(&self.world_name)
        )
    }

    fn properties(&self) -> serde_json::Value {
        // A folder name too long for a property travels in the description instead.
        let world = if self.world.len() <= 100 {
            self.world.as_str()
        } else {
            ""
        };
        serde_json::json!({
            "aerionWorld": world,
            "aerionWorldName": cut(&self.world_name),
            "aerionInstance": self.instance_id,
            "aerionInstanceName": cut(&self.instance_name),
            "aerionVersion": self.game_version,
            "aerionCreated": self.created_millis.to_string(),
        })
    }
}

/// Drive limits a property (key + value) to 124 bytes.
fn cut(s: &str) -> String {
    let mut out = String::new();
    for ch in s.chars() {
        if out.len() + ch.len_utf8() > 90 {
            break;
        }
        out.push(ch);
    }
    out
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct DriveFile {
    id: String,
    #[serde(default)]
    size: Option<String>,
    #[serde(default)]
    created_time: Option<String>,
    #[serde(default)]
    app_properties: BTreeMap<String, String>,
    #[serde(default)]
    description: Option<String>,
}

impl DriveFile {
    fn into_backup(self) -> Option<CloudBackup> {
        let p = &self.app_properties;
        // Marked as ours by the creation time; a long folder name is in the description.
        p.get("aerionCreated")?;
        let world = p
            .get("aerionWorld")
            .filter(|w| !w.is_empty())
            .or(self.description.as_ref())?
            .clone();
        let created = p
            .get("aerionCreated")
            .and_then(|c| c.parse::<i64>().ok())
            .or_else(|| {
                self.created_time
                    .as_deref()
                    .and_then(|t| chrono::DateTime::parse_from_rfc3339(t).ok())
                    .map(|t| t.timestamp_millis())
            })
            .unwrap_or(0);
        let get = |k: &str| p.get(k).cloned().unwrap_or_default();
        Some(CloudBackup {
            world_name: p.get("aerionWorldName").cloned().unwrap_or(world.clone()),
            world,
            instance_id: get("aerionInstance"),
            instance_name: get("aerionInstanceName"),
            game_version: get("aerionVersion"),
            created,
            size_bytes: self.size.and_then(|s| s.parse::<u64>().ok()).unwrap_or(0),
            id: self.id,
        })
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct FileList {
    #[serde(default)]
    files: Vec<DriveFile>,
    #[serde(default)]
    next_page_token: Option<String>,
}

/// Drive calls with one access token.
pub struct Drive<'a> {
    pub http: &'a Http,
    pub ep: &'a GoogleEndpoints,
    pub token: &'a str,
}

fn quote(s: &str) -> String {
    s.replace('\\', "\\\\").replace('\'', "\\'")
}

impl Drive<'_> {
    fn auth(&self) -> String {
        format!("Bearer {}", self.token)
    }

    /// Turn a refused token into "connect again".
    async fn ok(&self, resp: reqwest::Response) -> Result<reqwest::Response> {
        if resp.status() == reqwest::StatusCode::UNAUTHORIZED {
            return Err(Error::CloudReconnect);
        }
        check(resp).await
    }

    /// The account's e-mail, when Google shares it with this scope.
    pub async fn email(&self) -> Option<String> {
        #[derive(Deserialize)]
        #[serde(rename_all = "camelCase")]
        struct User {
            email_address: Option<String>,
        }
        #[derive(Deserialize)]
        struct About {
            user: User,
        }
        let url = format!("{}/about?fields=user(emailAddress)", self.ep.api);
        let resp = self
            .http
            .send(|c| c.get(&url).header("Authorization", self.auth()))
            .await
            .ok()?;
        let about: About = json(resp).await.ok()?;
        about.user.email_address
    }

    /// Space on the account's Drive: used and, unless unlimited, the limit (bytes).
    pub async fn space(&self) -> Result<(u64, Option<u64>)> {
        #[derive(Deserialize)]
        struct Quota {
            limit: Option<String>,
            usage: Option<String>,
        }
        #[derive(Deserialize)]
        #[serde(rename_all = "camelCase")]
        struct About {
            storage_quota: Quota,
        }
        let url = format!("{}/about?fields=storageQuota(limit,usage)", self.ep.api);
        let resp = self
            .http
            .send(|c| c.get(&url).header("Authorization", self.auth()))
            .await?;
        let about: About = json(self.ok(resp).await?).await?;
        let num = |v: Option<String>| v.and_then(|x| x.parse::<u64>().ok());
        Ok((
            num(about.storage_quota.usage).unwrap_or(0),
            num(about.storage_quota.limit),
        ))
    }

    /// The "Aerion" folder: the remembered one if it still exists, else found or made.
    pub async fn folder(&self, known: Option<&str>) -> Result<String> {
        if let Some(id) = known {
            #[derive(Deserialize)]
            struct Meta {
                #[serde(default)]
                trashed: bool,
            }
            let url = format!("{}/files/{id}?fields=trashed", self.ep.api);
            let resp = self
                .http
                .send(|c| c.get(&url).header("Authorization", self.auth()))
                .await?;
            if resp.status() == reqwest::StatusCode::UNAUTHORIZED {
                return Err(Error::CloudReconnect);
            }
            if resp.status().is_success()
                && let Ok(m) = resp.json::<Meta>().await
                && !m.trashed
            {
                return Ok(id.to_owned());
            }
        }
        let q = format!(
            "name = '{FOLDER_NAME}' and mimeType = '{FOLDER_MIME}' and trashed = false and 'root' in parents"
        );
        let url = format!("{}/files", self.ep.api);
        let resp = self
            .http
            .send(|c| {
                c.get(&url).header("Authorization", self.auth()).query(&[
                    ("q", q.as_str()),
                    ("fields", "files(id)"),
                    ("spaces", "drive"),
                ])
            })
            .await?;
        let list: FileList = json(self.ok(resp).await?).await?;
        if let Some(f) = list.files.into_iter().next() {
            return Ok(f.id);
        }
        let body = serde_json::json!({ "name": FOLDER_NAME, "mimeType": FOLDER_MIME });
        let resp = self
            .http
            .send(|c| {
                c.post(&url)
                    .header("Authorization", self.auth())
                    .query(&[("fields", "id")])
                    .json(&body)
            })
            .await?;
        #[derive(Deserialize)]
        struct Id {
            id: String,
        }
        let made: Id = json(self.ok(resp).await?).await?;
        Ok(made.id)
    }

    /// Every backup in the folder, newest first.
    pub async fn list(&self, folder: &str) -> Result<Vec<CloudBackup>> {
        let q = format!("'{}' in parents and trashed = false", quote(folder));
        let url = format!("{}/files", self.ep.api);
        let mut out = Vec::new();
        let mut page: Option<String> = None;
        loop {
            let resp = self
                .http
                .send(|c| {
                    let mut r = c.get(&url).header("Authorization", self.auth()).query(&[
                        ("q", q.as_str()),
                        (
                            "fields",
                            "nextPageToken,files(id,size,createdTime,appProperties,description)",
                        ),
                        ("pageSize", "1000"),
                        ("spaces", "drive"),
                    ]);
                    if let Some(p) = &page {
                        r = r.query(&[("pageToken", p.as_str())]);
                    }
                    r
                })
                .await?;
            let list: FileList = json(self.ok(resp).await?).await?;
            out.extend(list.files.into_iter().filter_map(DriveFile::into_backup));
            match list.next_page_token {
                Some(p) if !p.is_empty() => page = Some(p),
                _ => break,
            }
        }
        out.sort_by_key(|b| std::cmp::Reverse(b.created));
        Ok(out)
    }

    /// Resumable upload of `file` into `folder`, in chunks, with byte progress.
    pub async fn upload(
        &self,
        folder: &str,
        file: &Path,
        meta: &BackupMeta,
        ctx: &TaskCtx,
    ) -> Result<CloudBackup> {
        let size = tokio::fs::metadata(file).await.at(file)?.len();
        let body = serde_json::json!({
            "name": meta.file_name(),
            "description": meta.world,
            "parents": [folder],
            "mimeType": "application/zip",
            "appProperties": meta.properties(),
        });
        let url = format!("{}/files?uploadType=resumable", self.ep.upload);
        let resp = self
            .http
            .send(|c| {
                c.post(&url)
                    .header("Authorization", self.auth())
                    .header("X-Upload-Content-Type", "application/zip")
                    .header("X-Upload-Content-Length", size)
                    .json(&body)
            })
            .await?;
        let resp = self.ok(resp).await?;
        let session = resp
            .headers()
            .get(reqwest::header::LOCATION)
            .and_then(|v| v.to_str().ok())
            .map(str::to_owned)
            .ok_or_else(|| Error::parse("upload session", "no Location header"))?;

        ctx.progress.add_total(1, size);
        let mut f = tokio::fs::File::open(file).await.at(file)?;
        let mut sent: u64 = 0;
        let mut buf = vec![0u8; CHUNK];
        loop {
            ctx.check()?;
            let want = usize::try_from((size - sent).min(CHUNK as u64)).unwrap_or(CHUNK);
            let mut filled = 0;
            while filled < want {
                let n = f.read(&mut buf[filled..want]).await.at(file)?;
                if n == 0 {
                    break;
                }
                filled += n;
            }
            if filled < want {
                return Err(Error::Invalid("the backup changed while uploading".into()));
            }
            let chunk = buf[..filled].to_vec();
            let range = if size == 0 {
                "bytes */0".to_owned()
            } else {
                format!("bytes {sent}-{}/{size}", sent + filled as u64 - 1)
            };
            let resp = self
                .http
                .send(|c| {
                    c.put(&session)
                        .header("Content-Range", range.as_str())
                        .body(chunk.clone())
                })
                .await?;
            let status = resp.status().as_u16();
            if status == 308 {
                // Google says how much it kept; carry on from there.
                let kept = resp
                    .headers()
                    .get(reqwest::header::RANGE)
                    .and_then(|v| v.to_str().ok())
                    .and_then(|r| r.rsplit('-').next())
                    .and_then(|n| n.parse::<u64>().ok())
                    .map_or(0, |last| last + 1);
                if kept < sent {
                    return Err(Error::Invalid("the upload went back".into()));
                }
                ctx.progress.add_bytes(kept - sent);
                if kept != sent + filled as u64 {
                    use tokio::io::AsyncSeekExt;
                    f.seek(std::io::SeekFrom::Start(kept)).await.at(file)?;
                }
                sent = kept;
                continue;
            }
            let resp = self.ok(resp).await?;
            ctx.progress.add_bytes(size - sent);
            ctx.progress.item_done();
            let done: DriveFile = json(resp).await.unwrap_or(DriveFile {
                id: String::new(),
                size: None,
                created_time: None,
                app_properties: BTreeMap::new(),
                description: None,
            });
            let mut props: BTreeMap<String, String> = BTreeMap::new();
            if let serde_json::Value::Object(m) = meta.properties() {
                for (k, v) in m {
                    props.insert(k, v.as_str().unwrap_or_default().to_owned());
                }
            }
            return DriveFile {
                id: done.id,
                size: Some(size.to_string()),
                created_time: None,
                app_properties: props,
                description: Some(meta.world.clone()),
            }
            .into_backup()
            .ok_or_else(|| Error::parse("upload", "no file"));
        }
    }

    /// Download a backup to `dest` (through a `.part` file), with byte progress.
    pub async fn download(&self, id: &str, size: u64, dest: &Path, ctx: &TaskCtx) -> Result<()> {
        let url = format!("{}/files/{id}?alt=media", self.ep.api);
        let resp = self
            .http
            .send(|c| c.get(&url).header("Authorization", self.auth()))
            .await?;
        let mut resp = self.ok(resp).await?;
        ctx.progress.add_total(1, size);
        let mut part = dest.as_os_str().to_owned();
        part.push(".part");
        let part = PathBuf::from(part);
        let mut f = tokio::fs::File::create(&part).await.at(&part)?;
        loop {
            let chunk = tokio::select! {
                _ = ctx.cancel.cancelled() => {
                    drop(f);
                    let _ = tokio::fs::remove_file(&part).await;
                    return Err(Error::Cancelled);
                }
                c = resp.chunk() => c?,
            };
            let Some(chunk) = chunk else { break };
            f.write_all(&chunk).await.at(&part)?;
            ctx.progress.add_bytes(chunk.len() as u64);
        }
        f.flush().await.at(&part)?;
        drop(f);
        ctx.progress.item_done();
        tokio::fs::rename(&part, dest).await.at(dest)
    }

    pub async fn delete(&self, id: &str) -> Result<()> {
        let url = format!("{}/files/{id}", self.ep.api);
        let resp = self
            .http
            .send(|c| c.delete(&url).header("Authorization", self.auth()))
            .await?;
        if resp.status() == reqwest::StatusCode::NOT_FOUND {
            return Ok(());
        }
        self.ok(resp).await.map(|_| ())
    }
}

/// Backups past the newest `keep` of each world of each instance.
pub fn over_limit(backups: &[CloudBackup], keep: usize) -> Vec<CloudBackup> {
    let mut seen: BTreeMap<(String, String), usize> = BTreeMap::new();
    let mut sorted = backups.to_vec();
    sorted.sort_by_key(|b| std::cmp::Reverse(b.created));
    sorted
        .into_iter()
        .filter(|b| {
            let n = seen
                .entry((b.instance_id.clone(), b.world.clone()))
                .or_default();
            *n += 1;
            *n > keep
        })
        .collect()
}

/// Settings of the cloud backups (`cloud.json`); nothing secret.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct CloudConfig {
    /// Set while a refresh token is stored.
    pub connected: bool,
    pub email: Option<String>,
    pub folder_id: Option<String>,
    /// Copies kept per world.
    pub keep: u32,
    /// Upload the chosen worlds when a game closes.
    pub auto_upload: bool,
    /// `<instance id>/<world folder>` of the worlds that go up.
    pub worlds: BTreeSet<String>,
    /// Same keys: the world's `level.dat` time (unix ms) when it was last uploaded.
    pub uploaded: BTreeMap<String, i64>,
    /// The sign-in ended and the player has to connect again.
    pub needs_reconnect: bool,
    /// Instances whose every world goes up, new ones included.
    pub every: BTreeSet<String>,
    /// World keys of those instances already seen, so a world turned off by hand stays off.
    pub known: BTreeSet<String>,
}

impl Default for CloudConfig {
    fn default() -> Self {
        Self {
            connected: false,
            email: None,
            folder_id: None,
            keep: 5,
            auto_upload: true,
            worlds: BTreeSet::new(),
            uploaded: BTreeMap::new(),
            needs_reconnect: false,
            every: BTreeSet::new(),
            known: BTreeSet::new(),
        }
    }
}

/// Where a world's cloud copy stands, as far as this computer knows.
#[derive(Debug, Clone, Copy, Serialize, PartialEq, Eq)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub enum WorldSync {
    /// The last upload has the world as it is now.
    Synced,
    /// Played since the last upload.
    Pending,
    /// Never uploaded from this computer.
    Never,
    /// Being uploaded right now.
    Uploading,
    /// The world (or its instance) isn't on this computer.
    Missing,
}

/// The local date and time of a copy, for the name of a world restored beside the current one.
pub fn copy_label(created_millis: i64) -> String {
    chrono::DateTime::from_timestamp_millis(created_millis)
        .map(|t| {
            t.with_timezone(&chrono::Local)
                .format("%d.%m.%Y %H.%M")
                .to_string()
        })
        .unwrap_or_else(|| created_millis.to_string())
}

pub fn world_key(instance_id: &str, folder: &str) -> String {
    format!("{instance_id}/{folder}")
}

impl CloudConfig {
    pub fn file(root: &Path) -> PathBuf {
        root.join("cloud.json")
    }

    pub async fn load(root: &Path) -> Self {
        match tokio::fs::read(Self::file(root)).await {
            Ok(b) => serde_json::from_slice(&b).unwrap_or_default(),
            Err(_) => Self::default(),
        }
    }

    pub async fn save(&self, root: &Path) -> Result<()> {
        let path = Self::file(root);
        let tmp = root.join("cloud.json.tmp");
        let bytes = serde_json::to_vec_pretty(self).map_err(|e| Error::parse("cloud.json", e))?;
        tokio::fs::write(&tmp, bytes).await.at(&tmp)?;
        tokio::fs::rename(&tmp, &path).await.at(&path)
    }

    /// `changed` is the world's [`crate::instances::worlds::last_change`] (`None`: no such world).
    pub fn sync_state(&self, instance_id: &str, folder: &str, changed: Option<i64>) -> WorldSync {
        let Some(changed) = changed else {
            return WorldSync::Missing;
        };
        match self.uploaded.get(&world_key(instance_id, folder)) {
            None => WorldSync::Never,
            Some(&at) if at == changed => WorldSync::Synced,
            Some(_) => WorldSync::Pending,
        }
    }

    /// With every world of the instance going up: chooses the worlds not seen before. Returns
    /// whether anything changed.
    pub fn add_new(&mut self, instance_id: &str, folders: &[String]) -> bool {
        if !self.every.contains(instance_id) {
            return false;
        }
        let mut changed = false;
        for f in folders {
            let key = world_key(instance_id, f);
            if self.known.insert(key.clone()) {
                self.worlds.insert(key);
                changed = true;
            }
        }
        changed
    }

    /// Every world of the instance up (now and new ones), or none of them.
    pub fn set_every(&mut self, instance_id: &str, on: bool, folders: &[String]) {
        let prefix = format!("{instance_id}/");
        if on {
            self.every.insert(instance_id.to_owned());
            for f in folders {
                let key = world_key(instance_id, f);
                self.known.insert(key.clone());
                self.worlds.insert(key);
            }
        } else {
            self.every.remove(instance_id);
            self.known.retain(|k| !k.starts_with(&prefix));
            self.worlds.retain(|k| !k.starts_with(&prefix));
        }
    }

    /// Chosen worlds of one instance.
    pub fn worlds_of(&self, instance_id: &str) -> Vec<String> {
        let prefix = format!("{instance_id}/");
        self.worlds
            .iter()
            .filter_map(|k| k.strip_prefix(&prefix).map(str::to_owned))
            .collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_world_takes_new_ones_but_keeps_choices() {
        let mut c = CloudConfig::default();
        let f = |v: &[&str]| v.iter().map(|x| x.to_string()).collect::<Vec<_>>();
        assert!(!c.add_new("a", &f(&["w1"])), "off: nothing chosen");
        c.set_every("a", true, &f(&["w1", "w2"]));
        assert_eq!(c.worlds_of("a"), f(&["w1", "w2"]));
        // Turned off by hand: stays off when the list is checked again.
        c.worlds.remove(&world_key("a", "w2"));
        assert!(!c.add_new("a", &f(&["w1", "w2"])));
        assert!(c.add_new("a", &f(&["w1", "w2", "w3"])));
        assert_eq!(c.worlds_of("a"), f(&["w1", "w3"]));
        // Other instances are left alone.
        c.worlds.insert(world_key("b", "x"));
        c.set_every("a", false, &[]);
        assert!(c.worlds_of("a").is_empty());
        assert!(c.known.is_empty());
        assert_eq!(c.worlds_of("b"), f(&["x"]));
    }
    use wiremock::matchers::{body_string_contains, header, method, path, query_param};
    use wiremock::{Mock, MockServer, ResponseTemplate};

    fn http() -> Http {
        Http::new(&crate::net::client::NetConfig::default()).unwrap()
    }

    fn eps(server: &MockServer) -> GoogleEndpoints {
        GoogleEndpoints {
            auth: format!("{}/auth", server.uri()),
            token: format!("{}/token", server.uri()),
            revoke: format!("{}/revoke", server.uri()),
            api: format!("{}/drive/v3", server.uri()),
            upload: format!("{}/upload/drive/v3", server.uri()),
        }
    }

    fn app() -> GoogleApp {
        GoogleApp {
            client_id: "id".into(),
            client_secret: "secret".into(),
        }
    }

    fn meta(world: &str, created: i64) -> BackupMeta {
        BackupMeta {
            world: world.into(),
            world_name: "Mój świat".into(),
            instance_id: "inst".into(),
            instance_name: "Aerion 26.4".into(),
            game_version: "26.4".into(),
            created_millis: created,
        }
    }

    #[test]
    fn reads_the_console_file() {
        let a = GoogleApp::from_console_json(
            br#"{"installed":{"client_id":"a.apps.googleusercontent.com","client_secret":"s","redirect_uris":["http://localhost"]}}"#,
        )
        .unwrap();
        assert_eq!(a.client_id, "a.apps.googleusercontent.com");
        assert_eq!(a.client_secret, "s");
        assert!(GoogleApp::from_console_json(b"{}").is_none());
    }

    #[tokio::test]
    async fn sign_in_asks_for_offline_drive_file_access() {
        let server = MockServer::start().await;
        Mock::given(method("POST"))
            .and(path("/token"))
            .and(body_string_contains("grant_type=authorization_code"))
            .and(body_string_contains("client_secret=secret"))
            .and(body_string_contains("code=xyz"))
            .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({
                "access_token": "at", "refresh_token": "rt", "expires_in": 3599
            })))
            .mount(&server)
            .await;
        let ep = eps(&server);
        let login = GoogleLogin::start(&ep, &app()).await.unwrap();
        let url = reqwest::Url::parse(&login.auth_url).unwrap();
        let q: std::collections::HashMap<_, _> = url.query_pairs().into_owned().collect();
        assert_eq!(q["scope"], SCOPE);
        assert_eq!(q["access_type"], "offline");
        assert!(q["prompt"].contains("consent"));
        assert!(q["redirect_uri"].starts_with("http://127.0.0.1:"));
        let target = format!("{}/?code=xyz&state={}", q["redirect_uri"], q["state"]);
        let browser = tokio::spawn(async move { http().client().get(target).send().await });
        let t = login
            .finish(&http(), &ep, &app(), &CancellationToken::new())
            .await
            .unwrap();
        browser.await.unwrap().unwrap();
        assert_eq!(t.access_token, "at");
        assert_eq!(t.refresh_token, "rt");
    }

    #[tokio::test]
    async fn an_ended_sign_in_asks_to_connect_again() {
        let server = MockServer::start().await;
        Mock::given(method("POST"))
            .and(path("/token"))
            .respond_with(
                ResponseTemplate::new(400)
                    .set_body_json(serde_json::json!({"error": "invalid_grant"})),
            )
            .mount(&server)
            .await;
        let e = refresh(&http(), &eps(&server), &app(), "old")
            .await
            .unwrap_err();
        assert!(matches!(e, Error::CloudReconnect));
    }

    #[tokio::test]
    async fn refresh_keeps_the_old_refresh_token() {
        let server = MockServer::start().await;
        Mock::given(method("POST"))
            .and(path("/token"))
            .respond_with(
                ResponseTemplate::new(200)
                    .set_body_json(serde_json::json!({"access_token": "new", "expires_in": 3599})),
            )
            .mount(&server)
            .await;
        let t = refresh(&http(), &eps(&server), &app(), "keep")
            .await
            .unwrap();
        assert_eq!(
            (t.access_token.as_str(), t.refresh_token.as_str()),
            ("new", "keep")
        );
    }

    #[tokio::test]
    async fn folder_is_found_or_made() {
        let server = MockServer::start().await;
        Mock::given(method("GET"))
            .and(path("/drive/v3/files"))
            .respond_with(
                ResponseTemplate::new(200).set_body_json(serde_json::json!({"files": []})),
            )
            .mount(&server)
            .await;
        Mock::given(method("POST"))
            .and(path("/drive/v3/files"))
            .and(header("Authorization", "Bearer tok"))
            .and(body_string_contains(FOLDER_MIME))
            .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({"id": "F1"})))
            .expect(1)
            .mount(&server)
            .await;
        let (h, ep) = (http(), eps(&server));
        let d = Drive {
            http: &h,
            ep: &ep,
            token: "tok",
        };
        assert_eq!(d.folder(None).await.unwrap(), "F1");
    }

    #[tokio::test]
    async fn a_refused_token_means_connect_again() {
        let server = MockServer::start().await;
        Mock::given(method("GET"))
            .respond_with(ResponseTemplate::new(401))
            .mount(&server)
            .await;
        let (h, ep) = (http(), eps(&server));
        let d = Drive {
            http: &h,
            ep: &ep,
            token: "tok",
        };
        assert!(matches!(
            d.list("F").await.unwrap_err(),
            Error::CloudReconnect
        ));
    }

    #[tokio::test]
    async fn uploads_in_chunks_and_resumes_where_google_says() {
        let server = MockServer::start().await;
        let session = format!("{}/session/1", server.uri());
        Mock::given(method("POST"))
            .and(path("/upload/drive/v3/files"))
            .and(query_param("uploadType", "resumable"))
            .and(body_string_contains("aerionWorld"))
            .respond_with(ResponseTemplate::new(200).insert_header("Location", session.as_str()))
            .mount(&server)
            .await;
        // The first chunk is only partly kept; the rest is sent again from there.
        let size = CHUNK + 1000;
        Mock::given(method("PUT"))
            .and(path("/session/1"))
            .and(header(
                "Content-Range",
                format!("bytes 0-{}/{size}", CHUNK - 1).as_str(),
            ))
            .respond_with(ResponseTemplate::new(308).insert_header("Range", "bytes=0-99"))
            .expect(1)
            .mount(&server)
            .await;
        Mock::given(method("PUT"))
            .and(path("/session/1"))
            .and(header(
                "Content-Range",
                format!("bytes 100-{}/{size}", 100 + CHUNK - 1).as_str(),
            ))
            .respond_with(
                ResponseTemplate::new(308)
                    .insert_header("Range", format!("bytes=0-{}", 100 + CHUNK - 1).as_str()),
            )
            .expect(1)
            .mount(&server)
            .await;
        Mock::given(method("PUT"))
            .and(path("/session/1"))
            .and(header(
                "Content-Range",
                format!("bytes {}-{}/{size}", 100 + CHUNK, size - 1).as_str(),
            ))
            .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({"id": "B1"})))
            .expect(1)
            .mount(&server)
            .await;
        let dir = tempfile::tempdir().unwrap();
        let file = dir.path().join("w.zip");
        std::fs::write(&file, vec![7u8; size]).unwrap();
        let (h, ep) = (http(), eps(&server));
        let d = Drive {
            http: &h,
            ep: &ep,
            token: "tok",
        };
        let ctx = TaskCtx::new();
        let b = d
            .upload("F", &file, &meta("Świat 1", 1_700_000_000_000), &ctx)
            .await
            .unwrap();
        assert_eq!(b.id, "B1");
        assert_eq!(b.world, "Świat 1");
        assert_eq!(b.size_bytes, size as u64);
        let snap = ctx.progress.snapshot();
        assert_eq!(snap.done_bytes, snap.total_bytes);
    }

    #[tokio::test]
    async fn reads_the_drive_space() {
        let server = MockServer::start().await;
        Mock::given(method("GET"))
            .and(path("/drive/v3/about"))
            .and(query_param("fields", "storageQuota(limit,usage)"))
            .respond_with(ResponseTemplate::new(200).set_body_json(
                serde_json::json!({"storageQuota": {"limit": "16106127360", "usage": "5368709120"}}),
            ))
            .up_to_n_times(1)
            .mount(&server)
            .await;
        // A plan without a limit leaves it out.
        Mock::given(method("GET"))
            .and(path("/drive/v3/about"))
            .respond_with(
                ResponseTemplate::new(200)
                    .set_body_json(serde_json::json!({"storageQuota": {"usage": "7"}})),
            )
            .mount(&server)
            .await;
        let (h, ep) = (http(), eps(&server));
        let d = Drive {
            http: &h,
            ep: &ep,
            token: "tok",
        };
        assert_eq!(
            d.space().await.unwrap(),
            (5_368_709_120, Some(16_106_127_360))
        );
        assert_eq!(d.space().await.unwrap(), (7, None));
    }

    #[tokio::test]
    async fn lists_only_launcher_backups_newest_first() {
        let server = MockServer::start().await;
        Mock::given(method("GET"))
            .and(path("/drive/v3/files"))
            .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({"files": [
                {"id": "a", "size": "10", "appProperties": {"aerionWorld": "W", "aerionCreated": "1000"}},
                {"id": "x", "size": "5"},
                {"id": "b", "size": "20", "appProperties": {"aerionWorld": "W", "aerionWorldName": "Wioska", "aerionCreated": "2000"}}
            ]})))
            .mount(&server)
            .await;
        let (h, ep) = (http(), eps(&server));
        let d = Drive {
            http: &h,
            ep: &ep,
            token: "tok",
        };
        let l = d.list("F").await.unwrap();
        assert_eq!(
            l.iter().map(|b| b.id.as_str()).collect::<Vec<_>>(),
            ["b", "a"]
        );
        assert_eq!(l[0].world_name, "Wioska");
        assert_eq!(l[1].world_name, "W");
    }

    #[test]
    fn keeps_the_newest_copies_of_each_world() {
        let b = |id: &str, inst: &str, world: &str, t: i64| CloudBackup {
            id: id.into(),
            world: world.into(),
            world_name: world.into(),
            instance_id: inst.into(),
            instance_name: String::new(),
            game_version: String::new(),
            created: t,
            size_bytes: 0,
        };
        let all = vec![
            b("1", "i", "A", 1),
            b("2", "i", "A", 2),
            b("3", "i", "A", 3),
            b("4", "i", "B", 1),
            b("5", "j", "A", 1),
        ];
        let gone: Vec<String> = over_limit(&all, 2).into_iter().map(|b| b.id).collect();
        assert_eq!(gone, ["1"]);
    }

    #[test]
    fn a_long_world_folder_travels_in_the_description() {
        let long = "ś".repeat(80);
        let m = meta(&long, 5);
        assert_eq!(m.properties()["aerionWorld"], "");
        let f = DriveFile {
            id: "x".into(),
            size: None,
            created_time: None,
            app_properties: [
                ("aerionCreated".to_owned(), "5".to_owned()),
                ("aerionWorld".to_owned(), String::new()),
            ]
            .into(),
            description: Some(long.clone()),
        };
        assert_eq!(f.into_backup().unwrap().world, long);
    }

    #[test]
    fn long_names_fit_in_drive_properties() {
        let long = "ż".repeat(200);
        assert!(cut(&long).len() <= 90);
        let m = BackupMeta {
            world_name: long,
            ..meta("W", 0)
        };
        assert!(m.file_name().ends_with(".zip"));
    }

    #[tokio::test]
    async fn config_round_trips() {
        let dir = tempfile::tempdir().unwrap();
        let mut c = CloudConfig::load(dir.path()).await;
        assert_eq!(c.keep, 5);
        c.worlds.insert(world_key("inst", "Świat"));
        c.worlds.insert(world_key("other", "X"));
        c.save(dir.path()).await.unwrap();
        let back = CloudConfig::load(dir.path()).await;
        assert_eq!(back.worlds_of("inst"), ["Świat"]);
    }

    #[test]
    fn sync_state_follows_the_last_upload() {
        let mut c = CloudConfig::default();
        assert_eq!(c.sync_state("i", "W", None), WorldSync::Missing);
        assert_eq!(c.sync_state("i", "W", Some(10)), WorldSync::Never);
        c.uploaded.insert(world_key("i", "W"), 10);
        assert_eq!(c.sync_state("i", "W", Some(10)), WorldSync::Synced);
        assert_eq!(c.sync_state("i", "W", Some(11)), WorldSync::Pending);
        assert_eq!(c.sync_state("j", "W", Some(10)), WorldSync::Never);
    }
}
