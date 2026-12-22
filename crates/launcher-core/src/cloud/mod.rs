//! World backups on the player's Google Drive.
//!
//! Sign-in is the installed-app flow (authorization code + PKCE through a loopback redirect)
//! with only the `drive.file` scope: the launcher sees nothing on the Drive but the files it
//! made itself, kept in one "Aerion" folder. The refresh token lives in the OS keyring; the
//! rest (which worlds go up, how many copies stay) in `cloud.json`.
//!
//! Parts: `google` (sign-in and tokens), `drive` (backups on the Drive), `config` (`cloud.json`).

pub const SCOPE: &str = "https://www.googleapis.com/auth/drive.file";
/// Keyring entry of the refresh token.
pub const SECRET_KEY: &str = "google-drive";
pub(super) const FOLDER_NAME: &str = "Aerion";
pub(super) const FOLDER_MIME: &str = "application/vnd.google-apps.folder";
/// Upload chunk: a multiple of 256 KiB, as resumable uploads require.
pub(super) const CHUNK: usize = 8 * 1024 * 1024;

mod config;
mod drive;
mod google;

pub use config::*;
pub use drive::*;
pub use google::*;

#[cfg(test)]
mod tests {
    use super::*;
    use crate::error::Error;
    use crate::net::client::Http;
    use crate::progress::TaskCtx;
    use tokio_util::sync::CancellationToken;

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
