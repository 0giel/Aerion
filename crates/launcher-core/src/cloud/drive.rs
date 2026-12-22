//! The Drive itself: what a backup is, how it is labelled, and the calls that list, upload,
//! download and delete copies in the "Aerion" folder.

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};
use tokio::io::{AsyncReadExt, AsyncWriteExt};

use crate::error::{Error, IoContext, Result};
use crate::net::client::{Http, check, json};
use crate::progress::TaskCtx;

use super::*;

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
    pub(super) fn file_name(&self) -> String {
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

    pub(super) fn properties(&self) -> serde_json::Value {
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
pub(super) fn cut(s: &str) -> String {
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
pub(super) struct DriveFile {
    pub(super) id: String,
    #[serde(default)]
    pub(super) size: Option<String>,
    #[serde(default)]
    pub(super) created_time: Option<String>,
    #[serde(default)]
    pub(super) app_properties: BTreeMap<String, String>,
    #[serde(default)]
    pub(super) description: Option<String>,
}

impl DriveFile {
    pub(super) fn into_backup(self) -> Option<CloudBackup> {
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
pub(super) struct FileList {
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

pub(super) fn quote(s: &str) -> String {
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
