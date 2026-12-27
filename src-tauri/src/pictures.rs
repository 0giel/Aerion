//! Copies of players' pictures (screenshots, views of worlds and servers) at the size the page
//! shows them, kept in the image cache.

use std::path::{Path, PathBuf};

use image::DynamicImage;
use launcher_core::util::hash::sha1_hex;

use crate::panorama;

/// How big a copy of a picture is made, in pixels. Never bigger than the picture itself.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Size {
    /// Its longest side is at most this.
    Within(u32),
    /// It fills a box this wide and high, with nothing to spare on one of the sides.
    Filling(u32, u32),
}

/// A screenshot in the gallery.
pub const THUMB: Size = Size::Within(480);
/// A card on the Start and Instances pages, also in a maximized window on a big screen.
pub const CARD: Size = Size::Within(720);
/// A window nobody told the size of.
pub const WINDOW: Size = Size::Filling(1920, 1080);
/// The biggest window a picture is made for: 4K takes 33 MB decoded.
pub const BIGGEST: (u32, u32) = (3840, 2160);

/// A picture's JPEG copy of this size, from the image cache or made now (keyed by the file's
/// path, time and size, so a changed file gets a new one; the cache trimming removes old ones).
/// Of a panorama's front side it is the wide view made of three sides.
pub async fn sized_copy(cache_dir: PathBuf, path: PathBuf, size: Size) -> Option<Vec<u8>> {
    let meta = tokio::fs::metadata(&path).await.ok()?;
    let stamp = meta
        .modified()
        .ok()?
        .duration_since(std::time::UNIX_EPOCH)
        .ok()?
        .as_millis();
    let kind = if panorama::is_front(&path) {
        "wide"
    } else {
        "shot"
    };
    let label = match size {
        Size::Within(side) => side.to_string(),
        Size::Filling(w, h) => format!("{w}x{h}"),
    };
    let key = format!(
        "{kind}-{label}-{}",
        sha1_hex(format!("{}|{stamp}|{}", path.display(), meta.len()).as_bytes())
    );
    let cached = cache_dir.join(&key);
    if let Ok(data) = tokio::fs::read(&cached).await {
        return Some(data);
    }
    let copy = tokio::task::spawn_blocking(move || copy_of(&path, size))
        .await
        .ok()??;
    let _ = tokio::fs::create_dir_all(&cache_dir).await;
    let _ = tokio::fs::write(&cached, &copy).await;
    Some(copy)
}

fn copy_of(path: &Path, size: Size) -> Option<Vec<u8>> {
    match panorama::wide_view(path) {
        Some(view) => jpeg(view.into(), size),
        None => jpeg_of(std::fs::read(path).ok()?, size),
    }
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
    if is_jpeg && scale(&full, size) >= 1.0 {
        return Some(bytes);
    }
    jpeg(full, size)
}

/// How many times smaller (under 1) the copy is.
fn scale(full: &DynamicImage, size: Size) -> f64 {
    let (w, h) = (f64::from(full.width()), f64::from(full.height()));
    match size {
        Size::Within(side) => f64::from(side) / w.max(h),
        Size::Filling(to_w, to_h) => (f64::from(to_w) / w).max(f64::from(to_h) / h),
    }
}

fn jpeg(full: DynamicImage, size: Size) -> Option<Vec<u8>> {
    let scale = scale(&full, size);
    let copy = if scale < 1.0 {
        let scaled = |side: u32| ((f64::from(side) * scale).round() as u32).max(1);
        // Every pixel counts in: skipping some makes leaves and edges jagged.
        full.resize_exact(
            scaled(full.width()),
            scaled(full.height()),
            image::imageops::FilterType::Triangle,
        )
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_picture_fills_the_window_and_is_never_blown_up() {
        let encoded = |format| {
            let mut out = std::io::Cursor::new(Vec::new());
            DynamicImage::new_rgb8(3440, 1440)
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
        assert!(copy.starts_with(b"\xff\xd8\xff"));
    }
}
