//! Custom URI schemes.
//!
//! * `img://localhost/<base64url(url)>[?nc=1]` — image proxy with a disk cache. The CSP allows
//!   no remote origins, so thumbnails, galleries and images inside mod descriptions all come
//!   through here. `nc=1` disables caching (CurseForge content, per their API terms).
//! * `themeasset://localhost/<name>` — files from `<root>/themes/assets` (backgrounds), with
//!   `Range` support for video.
//! * `localimg://localhost/instance/<id>/<icon file>` and `localimg://localhost/skin/<id>` —
//!   custom instance icons and skins from the library. File names are unique per change, so
//!   responses are cached forever.
//! * `localimg://localhost/mc/<item|block>/<name>` — a Minecraft texture, read from a client jar
//!   downloaded from Mojang (see `game::textures`).

use std::net::IpAddr;
use std::time::Duration;

use base64::Engine as _;
use launcher_core::util::hash::sha1_hex;
use tauri::http::{Request, Response, StatusCode, header};
use tauri::{AppHandle, Manager, Runtime, UriSchemeContext, UriSchemeResponder};

use crate::state::AppState;
use crate::themes::{content_type, valid_asset};

const MAX_IMAGE: usize = 15 * 1024 * 1024;

fn empty(status: StatusCode) -> Response<Vec<u8>> {
    Response::builder()
        .status(status)
        .body(Vec::new())
        .unwrap_or_default()
}

pub fn img<R: Runtime>(
    ctx: UriSchemeContext<'_, R>,
    request: Request<Vec<u8>>,
    responder: UriSchemeResponder,
) {
    let app = ctx.app_handle().clone();
    tauri::async_runtime::spawn(async move {
        let resp = match proxy(&app, &request).await {
            Ok(r) => r,
            Err(status) => empty(status),
        };
        responder.respond(resp);
    });
}

fn is_private(host: &str) -> bool {
    if host.eq_ignore_ascii_case("localhost")
        || host.ends_with(".localhost")
        || host.ends_with(".local")
    {
        return true;
    }
    host.trim_matches(['[', ']'])
        .parse::<IpAddr>()
        .is_ok_and(private_ip)
}

/// An address on this computer or its local network, which images from the web never need.
fn private_ip(ip: IpAddr) -> bool {
    match ip {
        IpAddr::V4(ip) => {
            let [a, b, ..] = ip.octets();
            ip.is_private()
                || ip.is_loopback()
                || ip.is_link_local()
                || ip.is_unspecified()
                || ip.is_broadcast()
                || ip.is_multicast()
                || a == 0
                // Shared address space (carrier-grade NAT), 100.64.0.0/10.
                || (a == 100 && (64..128).contains(&b))
        }
        IpAddr::V6(ip) => {
            if let Some(v4) = ip.to_ipv4_mapped() {
                return private_ip(IpAddr::V4(v4));
            }
            let first = ip.segments()[0];
            ip.is_loopback()
                || ip.is_unspecified()
                || ip.is_multicast()
                // Unique local fc00::/7 and link-local fe80::/10.
                || (first & 0xfe00) == 0xfc00
                || (first & 0xffc0) == 0xfe80
        }
    }
}

/// Name resolution for the image proxy that never yields a local address: a public name that
/// points at the local network (or is changed to after the first look, DNS rebinding) and
/// redirects to such names are refused at connection time.
struct PublicOnly;

impl reqwest::dns::Resolve for PublicOnly {
    fn resolve(&self, name: reqwest::dns::Name) -> reqwest::dns::Resolving {
        let host = name.as_str().to_owned();
        Box::pin(async move {
            let found: Vec<std::net::SocketAddr> = tokio::net::lookup_host((host.as_str(), 0))
                .await?
                .filter(|a| !private_ip(a.ip()))
                .collect();
            if found.is_empty() {
                return Err("the name points only at local addresses".into());
            }
            Ok(Box::new(found.into_iter()) as reqwest::dns::Addrs)
        })
    }
}

/// The client the image proxy fetches with: public addresses only (also after redirects), at
/// most 5 redirects, bounded times.
fn image_client() -> &'static reqwest::Client {
    static CLIENT: std::sync::OnceLock<reqwest::Client> = std::sync::OnceLock::new();
    CLIENT.get_or_init(|| {
        reqwest::Client::builder()
            .user_agent(launcher_core::net::client::user_agent())
            .dns_resolver(std::sync::Arc::new(PublicOnly))
            .redirect(reqwest::redirect::Policy::custom(|attempt| {
                let url = attempt.url();
                if attempt.previous().len() >= 5 {
                    attempt.error("too many redirects")
                } else if !matches!(url.scheme(), "https" | "http")
                    || url.host_str().is_none_or(is_private)
                {
                    attempt.error("redirect to a local address")
                } else {
                    attempt.follow()
                }
            }))
            .connect_timeout(Duration::from_secs(10))
            .timeout(Duration::from_secs(30))
            .build()
            .unwrap_or_default()
    })
}

/// A picture's bytes from a public address, or nothing when it is too big or can't be had.
pub async fn fetch_image(url: &str) -> Option<Vec<u8>> {
    let parsed = reqwest::Url::parse(url).ok()?;
    if parsed.scheme() != "https" || parsed.host_str().is_none_or(is_private) {
        return None;
    }
    let mut resp = image_client().get(parsed).send().await.ok()?;
    if !resp.status().is_success() {
        return None;
    }
    let mut body = Vec::new();
    while let Some(chunk) = resp.chunk().await.ok()? {
        if body.len() + chunk.len() > MAX_IMAGE {
            return None;
        }
        body.extend_from_slice(&chunk);
    }
    Some(body)
}

async fn proxy<R: Runtime>(
    app: &AppHandle<R>,
    request: &Request<Vec<u8>>,
) -> Result<Response<Vec<u8>>, StatusCode> {
    let uri = request.uri();
    let encoded = uri.path().trim_start_matches('/');
    let bytes = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(encoded)
        .map_err(|_| StatusCode::BAD_REQUEST)?;
    let url = String::from_utf8(bytes).map_err(|_| StatusCode::BAD_REQUEST)?;
    let parsed = reqwest::Url::parse(&url).map_err(|_| StatusCode::BAD_REQUEST)?;
    if !matches!(parsed.scheme(), "https" | "http") || parsed.host_str().is_none_or(is_private) {
        return Err(StatusCode::FORBIDDEN);
    }
    let no_cache = uri
        .query()
        .is_some_and(|q| q.split('&').any(|p| p == "nc=1"));
    let state = app.state::<AppState>();
    let cache_dir = state.paths.image_cache_dir();
    let key = sha1_hex(url.as_bytes());
    let (body_path, type_path) = (cache_dir.join(&key), cache_dir.join(format!("{key}.type")));
    if !no_cache
        && let (Ok(body), Ok(ct)) = (
            tokio::fs::read(&body_path).await,
            tokio::fs::read_to_string(&type_path).await,
        )
    {
        return Ok(image_response(body, &ct));
    }
    let mut resp = image_client()
        .get(parsed)
        .send()
        .await
        .map_err(|_| StatusCode::BAD_GATEWAY)?;
    if !resp.status().is_success() {
        return Err(StatusCode::NOT_FOUND);
    }
    let ct = resp
        .headers()
        .get(header::CONTENT_TYPE)
        .and_then(|v| v.to_str().ok())
        .unwrap_or("")
        .to_ascii_lowercase();
    // Some hosts send images untyped (newer capes on textures.minecraft.net come as
    // `application/octet-stream`); those are accepted only when the bytes are a raster image.
    let generic = ct.is_empty() || ct.starts_with("application/octet-stream");
    if !(ct.starts_with("image/") || generic)
        || resp
            .content_length()
            .is_some_and(|l| l as usize > MAX_IMAGE)
    {
        return Err(StatusCode::UNSUPPORTED_MEDIA_TYPE);
    }
    // Read in pieces, so a server that sends no size (or a wrong one) can't make us hold more.
    let mut body = Vec::new();
    while let Some(chunk) = resp.chunk().await.map_err(|_| StatusCode::BAD_GATEWAY)? {
        if body.len() + chunk.len() > MAX_IMAGE {
            return Err(StatusCode::PAYLOAD_TOO_LARGE);
        }
        body.extend_from_slice(&chunk);
    }
    let ct = if generic {
        sniff_image(&body)
            .ok_or(StatusCode::UNSUPPORTED_MEDIA_TYPE)?
            .to_owned()
    } else {
        ct
    };
    if !no_cache {
        let _ = tokio::fs::create_dir_all(&cache_dir).await;
        let _ = launcher_core::util::fs::atomic_write(&body_path, &body).await;
        let _ = tokio::fs::write(&type_path, &ct).await;
    }
    Ok(image_response(body, &ct))
}

/// The type of a raster image recognised by its magic bytes (never SVG: it can carry script).
fn sniff_image(body: &[u8]) -> Option<&'static str> {
    if body.starts_with(b"\x89PNG\r\n\x1a\n") {
        Some("image/png")
    } else if body.starts_with(b"\xff\xd8\xff") {
        Some("image/jpeg")
    } else if body.starts_with(b"GIF87a") || body.starts_with(b"GIF89a") {
        Some("image/gif")
    } else if body.len() >= 12 && body.starts_with(b"RIFF") && &body[8..12] == b"WEBP" {
        Some("image/webp")
    } else {
        None
    }
}

fn image_response(body: Vec<u8>, content_type: &str) -> Response<Vec<u8>> {
    let mut b = Response::builder()
        .status(StatusCode::OK)
        .header(header::CONTENT_TYPE, content_type)
        .header(header::CACHE_CONTROL, "max-age=604800")
        .header("X-Content-Type-Options", "nosniff");
    if content_type.contains("svg") {
        b = b.header(
            "Content-Security-Policy",
            "default-src 'none'; style-src 'unsafe-inline'",
        );
    }
    b.body(body).unwrap_or_default()
}

pub fn theme_asset<R: Runtime>(
    ctx: UriSchemeContext<'_, R>,
    request: Request<Vec<u8>>,
    responder: UriSchemeResponder,
) {
    let app = ctx.app_handle().clone();
    tauri::async_runtime::spawn(async move {
        let name = request.uri().path().trim_start_matches('/').to_owned();
        let name = percent_decode(&name);
        if !valid_asset(&name) {
            return responder.respond(empty(StatusCode::BAD_REQUEST));
        }
        let path = app.state::<AppState>().paths.theme_assets_dir().join(&name);
        let Ok(data) = tokio::fs::read(&path).await else {
            return responder.respond(empty(StatusCode::NOT_FOUND));
        };
        let ct = content_type(&name);
        let total = data.len();
        let range = request
            .headers()
            .get(header::RANGE)
            .and_then(|v| v.to_str().ok())
            .and_then(|r| r.strip_prefix("bytes="))
            .and_then(|r| r.split_once('-'))
            .and_then(|(s, e)| {
                let start: usize = s.parse().ok()?;
                let end: usize = if e.is_empty() {
                    total.saturating_sub(1)
                } else {
                    e.parse().ok()?
                };
                (start <= end && end < total).then_some((start, end))
            });
        let resp = match range {
            Some((start, end)) => Response::builder()
                .status(StatusCode::PARTIAL_CONTENT)
                .header(header::CONTENT_TYPE, ct)
                .header(header::ACCEPT_RANGES, "bytes")
                .header(header::ACCESS_CONTROL_ALLOW_ORIGIN, "*")
                .header(
                    header::CONTENT_RANGE,
                    format!("bytes {start}-{end}/{total}"),
                )
                .body(data[start..=end].to_vec()),
            None => Response::builder()
                .status(StatusCode::OK)
                .header(header::CONTENT_TYPE, ct)
                .header(header::ACCEPT_RANGES, "bytes")
                .header(header::ACCESS_CONTROL_ALLOW_ORIGIN, "*")
                .body(data),
        };
        responder.respond(resp.unwrap_or_default());
    });
}

/// A request path of the `localimg` scheme.
#[derive(Debug, PartialEq)]
enum LocalImg {
    InstanceIcon {
        id: String,
        file: String,
    },
    Screenshot {
        id: String,
        name: String,
    },
    WorldIcon {
        id: String,
        folder: String,
    },
    /// A picture for the Start page (`launcher_core::places::View`).
    View {
        id: String,
        name: String,
    },
    Skin(String),
    Texture(String),
}

fn parse_local_img(path: &str) -> Option<LocalImg> {
    let mut parts = path.trim_start_matches('/').split('/');
    let img = match (parts.next()?, parts.next()?, parts.next()) {
        ("instance", id, Some(kind @ ("screenshots" | "world" | "view"))) => {
            let (id, item) = (percent_decode(id), percent_decode(parts.next()?));
            match kind {
                "world" => LocalImg::WorldIcon { id, folder: item },
                "view" => LocalImg::View { id, name: item },
                _ => LocalImg::Screenshot { id, name: item },
            }
        }
        ("instance", id, Some(file)) => LocalImg::InstanceIcon {
            id: percent_decode(id),
            file: percent_decode(file),
        },
        ("skin", id, None) => LocalImg::Skin(percent_decode(id)),
        ("mc", kind, Some(name)) => LocalImg::Texture(format!("{kind}/{name}")),
        _ => return None,
    };
    parts.next().is_none().then_some(img)
}

pub fn local_img<R: Runtime>(
    ctx: UriSchemeContext<'_, R>,
    request: Request<Vec<u8>>,
    responder: UriSchemeResponder,
) {
    let app = ctx.app_handle().clone();
    tauri::async_runtime::spawn(async move {
        let state = app.state::<AppState>();
        let asked = parse_local_img(request.uri().path());
        let size = asked
            .as_ref()
            .and_then(|img| copy_size(img, request.uri().query().unwrap_or_default()));
        let file = match asked {
            // An instance folder serves its icon and its banner.
            Some(LocalImg::InstanceIcon { id, file }) => {
                if launcher_core::instances::banner::is_banner_file(&file) {
                    state.instances.banner_file(&id, &file)
                } else {
                    state.instances.icon_file(&id, &file)
                }
            }
            Some(LocalImg::Skin(id)) => state.skins.file(&id),
            Some(LocalImg::Screenshot { id, name }) => state
                .instances
                .game_dir(&id)
                .and_then(|g| launcher_core::instances::screenshots::path(&g, &name)),
            Some(LocalImg::View { id, name }) => {
                let game = state.instances.game_dir(&id);
                match game.map(|g| launcher_core::places::view_file(&g, &name)) {
                    Ok(Some(path)) => Ok(path),
                    _ => return responder.respond(empty(StatusCode::NOT_FOUND)),
                }
            }
            Some(LocalImg::WorldIcon { id, folder }) => {
                if folder.contains(['/', '\\']) || folder.starts_with('.') {
                    return responder.respond(empty(StatusCode::BAD_REQUEST));
                }
                state
                    .instances
                    .game_dir(&id)
                    .map(|g| g.join("saves").join(&folder).join("icon.png"))
            }
            Some(LocalImg::Texture(name)) => {
                let engine = state.engine.read().await;
                return match state.textures.get(&engine, &name).await {
                    Ok(data) => responder.respond(
                        Response::builder()
                            .status(StatusCode::OK)
                            .header(header::CONTENT_TYPE, "image/png")
                            .header(header::CACHE_CONTROL, "max-age=604800")
                            .header("X-Content-Type-Options", "nosniff")
                            .body(data)
                            .unwrap_or_default(),
                    ),
                    Err(e) => {
                        tracing::debug!(%name, error = %e, "texture unavailable");
                        responder.respond(empty(StatusCode::NOT_FOUND))
                    }
                };
            }
            None => return responder.respond(empty(StatusCode::BAD_REQUEST)),
        };
        let Ok(path) = file else {
            return responder.respond(empty(StatusCode::BAD_REQUEST));
        };
        if let Some(size) = size {
            return match sized_copy(state.paths.image_cache_dir(), path, size).await {
                Some(data) => responder.respond(
                    Response::builder()
                        .status(StatusCode::OK)
                        .header(header::CONTENT_TYPE, "image/jpeg")
                        .header(header::CACHE_CONTROL, "max-age=31536000, immutable")
                        .header("X-Content-Type-Options", "nosniff")
                        .body(data)
                        .unwrap_or_default(),
                ),
                None => responder.respond(empty(StatusCode::NOT_FOUND)),
            };
        }
        let Ok(data) = tokio::fs::read(&path).await else {
            return responder.respond(empty(StatusCode::NOT_FOUND));
        };
        let Some(kind) = launcher_core::util::image::ImageKind::sniff(&data) else {
            return responder.respond(empty(StatusCode::UNSUPPORTED_MEDIA_TYPE));
        };
        let resp = Response::builder()
            .status(StatusCode::OK)
            .header(header::CONTENT_TYPE, kind.content_type())
            .header(header::CACHE_CONTROL, "max-age=31536000, immutable")
            .header("X-Content-Type-Options", "nosniff")
            .body(data);
        responder.respond(resp.unwrap_or_default());
    });
}

/// How big a copy of a picture is made, in pixels. Never bigger than the picture itself.
#[derive(Clone, Copy, Debug, PartialEq)]
enum Size {
    /// Its longest side is at most this.
    Within(u32),
    /// It fills a box this wide and high, with nothing to spare on one of the sides.
    Filling(u32, u32),
}

/// A screenshot in the gallery.
const THUMB: Size = Size::Within(480);
/// A card on the Start and Instances pages, also in a maximized window on a big screen.
const CARD: Size = Size::Within(720);
/// A window nobody told the size of.
const WINDOW: Size = Size::Filling(1920, 1080);
/// The biggest window a picture is made for: 4K takes 33 MB decoded.
const BIGGEST: (u32, u32) = (3840, 2160);

/// The copy an address asks for: `?thumb=1` is the small one of a screenshot or a view,
/// `?fill=<width>x<height>` a view for a window of that size. None: the file as it is.
fn copy_size(img: &LocalImg, query: &str) -> Option<Size> {
    let param = |name: &str| {
        query
            .split('&')
            .find_map(|p| p.strip_prefix(name)?.strip_prefix('='))
    };
    let small = param("thumb") == Some("1");
    match img {
        LocalImg::Screenshot { .. } => small.then_some(THUMB),
        LocalImg::View { .. } if small => Some(CARD),
        LocalImg::View { .. } => Some(
            param("fill")
                .and_then(|v| v.split_once('x'))
                .and_then(|(w, h)| Some((w.parse().ok()?, h.parse().ok()?)))
                .map_or(WINDOW, |(w, h): (u32, u32)| {
                    Size::Filling(w.clamp(1, BIGGEST.0), h.clamp(1, BIGGEST.1))
                }),
        ),
        _ => None,
    }
}

/// A picture's JPEG copy of this size, from the image cache or made now (keyed by the file's
/// path, time and size, so a changed file gets a new one; the cache trimming removes old ones).
async fn sized_copy(
    cache_dir: std::path::PathBuf,
    path: std::path::PathBuf,
    size: Size,
) -> Option<Vec<u8>> {
    let meta = tokio::fs::metadata(&path).await.ok()?;
    let stamp = meta
        .modified()
        .ok()?
        .duration_since(std::time::UNIX_EPOCH)
        .ok()?
        .as_millis();
    let label = match size {
        Size::Within(side) => side.to_string(),
        Size::Filling(w, h) => format!("{w}x{h}"),
    };
    let key = format!(
        "shot-{label}-{}",
        sha1_hex(format!("{}|{stamp}|{}", path.display(), meta.len()).as_bytes())
    );
    let cached = cache_dir.join(&key);
    if let Ok(data) = tokio::fs::read(&cached).await {
        return Some(data);
    }
    let data = tokio::fs::read(&path).await.ok()?;
    let copy = tokio::task::spawn_blocking(move || jpeg_of(data, size))
        .await
        .ok()??;
    let _ = tokio::fs::create_dir_all(&cache_dir).await;
    let _ = tokio::fs::write(&cached, &copy).await;
    Some(copy)
}

/// The picture as a JPEG of this size. A JPEG that is small enough stays as it is: saving it
/// again would only blur it.
fn jpeg_of(bytes: Vec<u8>, size: Size) -> Option<Vec<u8>> {
    let mut reader = image::ImageReader::new(std::io::Cursor::new(&bytes))
        .with_guessed_format()
        .ok()?;
    let mut limits = image::Limits::default();
    limits.max_image_width = Some(16384);
    limits.max_image_height = Some(16384);
    limits.max_alloc = Some(512 * 1024 * 1024);
    reader.limits(limits);
    let is_jpeg = reader.format() == Some(image::ImageFormat::Jpeg);
    let full = reader.decode().ok()?;
    let (w, h) = (f64::from(full.width()), f64::from(full.height()));
    let scale = match size {
        Size::Within(side) => f64::from(side) / w.max(h),
        Size::Filling(to_w, to_h) => (f64::from(to_w) / w).max(f64::from(to_h) / h),
    };
    if scale >= 1.0 && is_jpeg {
        return Some(bytes);
    }
    let copy = if scale < 1.0 {
        let scaled = |side: f64| ((side * scale).round() as u32).max(1);
        // Every pixel counts in: skipping some makes leaves and edges jagged.
        full.resize_exact(scaled(w), scaled(h), image::imageops::FilterType::Triangle)
    } else {
        full
    }
    .into_rgb8();
    let quality = match size {
        Size::Within(_) => 82,
        Size::Filling(..) => 90,
    };
    let mut out = Vec::new();
    image::codecs::jpeg::JpegEncoder::new_with_quality(&mut out, quality)
        .encode_image(&copy)
        .ok()?;
    Some(out)
}

pub(crate) fn percent_decode(s: &str) -> String {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%'
            && i + 2 < bytes.len()
            && let Some(v) = std::str::from_utf8(&bytes[i + 1..i + 3])
                .ok()
                .and_then(|h| u8::from_str_radix(h, 16).ok())
        {
            out.push(v);
            i += 3;
            continue;
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

/// Keep the thumbnail cache under ~300 MB (oldest files go first).
pub async fn trim_image_cache(dir: std::path::PathBuf) {
    let Ok(mut rd) = tokio::fs::read_dir(&dir).await else {
        return;
    };
    let mut files = Vec::new();
    let mut total = 0u64;
    while let Ok(Some(e)) = rd.next_entry().await {
        if let Ok(m) = e.metadata().await {
            total += m.len();
            files.push((m.modified().ok(), m.len(), e.path()));
        }
    }
    if total < 300 * 1024 * 1024 {
        return;
    }
    files.sort_by_key(|f| f.0);
    for (_, len, path) in files {
        if total < 200 * 1024 * 1024 {
            break;
        }
        if tokio::fs::remove_file(&path).await.is_ok() {
            total -= len;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sniffs_untyped_images() {
        assert_eq!(sniff_image(b"\x89PNG\r\n\x1a\n...."), Some("image/png"));
        assert_eq!(sniff_image(b"\xff\xd8\xff\xe0"), Some("image/jpeg"));
        assert_eq!(sniff_image(b"GIF89a.."), Some("image/gif"));
        assert_eq!(sniff_image(b"RIFF\0\0\0\0WEBPVP8 "), Some("image/webp"));
        assert_eq!(
            sniff_image(b"<svg xmlns=\"http://www.w3.org/2000/svg\"/>"),
            None
        );
        assert_eq!(sniff_image(b"<html>"), None);
    }

    /// A public name that points at this computer is refused when it is looked up.
    #[tokio::test]
    async fn names_of_local_addresses_are_not_resolved() {
        use reqwest::dns::Resolve as _;
        let name: reqwest::dns::Name = "localhost".parse().unwrap();
        assert!(PublicOnly.resolve(name).await.is_err());
    }

    #[test]
    fn blocks_private_hosts() {
        for h in [
            "localhost",
            "127.0.0.1",
            "10.0.0.5",
            "192.168.1.1",
            "[::1]",
            "printer.local",
            "169.254.1.1",
            "0.0.0.0",
            "100.64.0.1",
            "[fe80::1]",
            "[fd00::1]",
            "[::ffff:127.0.0.1]",
            "[::ffff:192.168.0.1]",
            "224.0.0.1",
        ] {
            assert!(is_private(h), "{h}");
        }
        for h in [
            "cdn.modrinth.com",
            "media.forgecdn.net",
            "8.8.8.8",
            "100.128.0.1",
            "[2606:4700::1111]",
        ] {
            assert!(!is_private(h), "{h}");
        }
    }

    #[test]
    fn percent_decode_never_panics() {
        assert_eq!(percent_decode("%aż"), "%aż");
        assert_eq!(percent_decode("a%2"), "a%2");
    }

    #[test]
    fn local_img_paths() {
        assert_eq!(
            parse_local_img("/instance/M%C3%B3j%20%C5%9Bwiat/icon-1.png"),
            Some(LocalImg::InstanceIcon {
                id: "Mój świat".into(),
                file: "icon-1.png".into()
            })
        );
        assert_eq!(
            parse_local_img("/skin/0123abcd"),
            Some(LocalImg::Skin("0123abcd".into()))
        );
        assert_eq!(
            parse_local_img("/mc/item/diamond"),
            Some(LocalImg::Texture("item/diamond".into()))
        );
        assert_eq!(
            parse_local_img("/instance/A/screenshots/shot%201.png"),
            Some(LocalImg::Screenshot {
                id: "A".into(),
                name: "shot 1.png".into()
            })
        );
        assert_eq!(
            parse_local_img("/instance/A/view/shot%3Aa.png"),
            Some(LocalImg::View {
                id: "A".into(),
                name: "shot:a.png".into()
            })
        );
        assert_eq!(parse_local_img("/instance/a/b/c"), None);
        assert_eq!(parse_local_img("/other/x"), None);
        assert_eq!(parse_local_img("/skin/a/b"), None);
    }

    #[test]
    fn copies_of_pictures_have_the_size_asked_for() {
        let view = LocalImg::View {
            id: "A".into(),
            name: "seen:a.jpg".into(),
        };
        let shot = LocalImg::Screenshot {
            id: "A".into(),
            name: "a.png".into(),
        };
        assert_eq!(copy_size(&view, "thumb=1&v=5"), Some(CARD));
        assert_eq!(
            copy_size(&view, "fill=2560x1440&v=5"),
            Some(Size::Filling(2560, 1440))
        );
        assert_eq!(
            copy_size(&view, "fill=99999x99999"),
            Some(Size::Filling(BIGGEST.0, BIGGEST.1))
        );
        assert_eq!(copy_size(&view, "fill=wide&v=5"), Some(WINDOW));
        assert_eq!(copy_size(&shot, "thumb=1"), Some(THUMB));
        assert_eq!(copy_size(&shot, ""), None);
        assert_eq!(copy_size(&LocalImg::Skin("a".into()), "thumb=1"), None);
    }

    #[test]
    fn a_picture_fills_the_window_and_is_never_blown_up() {
        let encoded = |format| {
            let mut out = std::io::Cursor::new(Vec::new());
            image::DynamicImage::new_rgb8(3440, 1440)
                .write_to(&mut out, format)
                .unwrap();
            out.into_inner()
        };
        let size_of = |bytes: &[u8]| {
            let img = image::load_from_memory(bytes).unwrap();
            (img.width(), img.height())
        };
        let jpeg = encoded(image::ImageFormat::Jpeg);
        // A window less wide than the picture: its height decides.
        let copy = jpeg_of(jpeg.clone(), Size::Filling(1600, 960)).unwrap();
        assert_eq!(size_of(&copy), (2293, 960));
        let copy = jpeg_of(jpeg.clone(), CARD).unwrap();
        assert_eq!(size_of(&copy), (720, 301));
        // Big enough already: the same file, not saved again.
        assert_eq!(
            jpeg_of(jpeg.clone(), Size::Filling(3840, 1440)).unwrap(),
            jpeg
        );
        // A PNG becomes a JPEG of its own size.
        let copy = jpeg_of(encoded(image::ImageFormat::Png), Size::Filling(3840, 2160)).unwrap();
        assert_eq!(size_of(&copy), (3440, 1440));
        assert_eq!(sniff_image(&copy), Some("image/jpeg"));
    }

    #[test]
    fn decodes_percent() {
        assert_eq!(percent_decode("bg-a%2Eb.png"), "bg-a.b.png");
    }
}
