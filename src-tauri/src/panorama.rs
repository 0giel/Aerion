//! A flat, wide view made of a panorama. The game keeps a panorama as six square pictures, one
//! for each side, and each sees 90°. Alone the front one is too close and too small for a window;
//! with a part of both its neighbours it is as wide as the game's own view.

use std::path::Path;

use image::imageops::interpolate_bilinear;
use image::{Rgb, RgbImage};

/// The side the player was looking at (`launcher_core::places` hands over this file).
const FRONT: &str = "panorama_0.png";
const RIGHT: &str = "panorama_1.png";
const LEFT: &str = "panorama_3.png";

/// How much of the world the view shows from left to right. Wider bends its edges too much.
const ANGLE: f32 = 120.0;
const PROPORTIONS: f32 = 16.0 / 9.0;

pub fn is_front(path: &Path) -> bool {
    path.file_name().is_some_and(|name| name == FRONT)
}

/// The view, when the path is a panorama's front side and the sides next to it are there too.
pub fn wide_view(path: &Path) -> Option<RgbImage> {
    if !is_front(path) {
        return None;
    }
    let side = |name: &str| Some(image::open(path.with_file_name(name)).ok()?.into_rgb8());
    let (left, front, right) = (side(LEFT)?, side(FRONT)?, side(RIGHT)?);
    let size = front.width();
    let square = |img: &RgbImage| size > 1 && img.dimensions() == (size, size);
    (square(&left) && square(&front) && square(&right)).then(|| join(&left, &front, &right))
}

/// Three squares of one size as one picture. The front side lies on a plane from -1 to 1; its
/// neighbours stand at right angles to it, and the lines of sight through them are carried on to
/// the same plane. The middle keeps the front's own pixels, one for one.
fn join(left: &RgbImage, front: &RgbImage, right: &RgbImage) -> RgbImage {
    let half = (ANGLE / 2.0).to_radians().tan();
    let size = front.width() as f32;
    let (w, h) = (size * half, size * half / PROPORTIONS);
    // From a place on a side (-1 to 1) to its pixel.
    let pixel = |at: f32| ((at + 1.0) / 2.0 * size - 0.5).clamp(0.0, size - 1.0);
    RgbImage::from_fn(w as u32, h as u32, |px, py| {
        let x = ((px as f32 + 0.5) * 2.0 - w) / size;
        let y = ((py as f32 + 0.5) * 2.0 - h) / size;
        let (side, across, down) = if x.abs() <= 1.0 {
            (front, x, y)
        } else {
            let side = if x > 0.0 { right } else { left };
            (side, -1.0 / x, y / x.abs())
        };
        interpolate_bilinear(side, pixel(across), pixel(down)).unwrap_or(Rgb([0; 3]))
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    /// A side in one colour, with a white line in its middle row.
    fn side(colour: [u8; 3]) -> RgbImage {
        RgbImage::from_fn(64, 64, |_, y| {
            Rgb(if (31..=32).contains(&y) {
                [255; 3]
            } else {
                colour
            })
        })
    }

    #[test]
    fn the_front_is_in_the_middle_and_the_horizon_goes_on() {
        let (red, green, blue) = ([200, 0, 0], [0, 200, 0], [0, 0, 200]);
        let view = join(&side(red), &side(green), &side(blue));
        let (w, h) = view.dimensions();
        assert_eq!((w, h), (110, 62));
        let row = |x, y| view.get_pixel(x, y).0;
        assert_eq!(
            [row(2, 5), row(w / 2, 5), row(w - 3, 5)],
            [red, green, blue]
        );
        for x in 0..w {
            assert!(row(x, h / 2)[0] > 200, "the line breaks at {x}");
        }
    }

    #[test]
    fn only_a_whole_panorama_makes_a_view() {
        let dir = tempfile::tempdir().unwrap();
        let front = dir.path().join(FRONT);
        for name in [FRONT, LEFT] {
            side([9; 3]).save(dir.path().join(name)).unwrap();
        }
        assert!(wide_view(&front).is_none());
        side([9; 3]).save(dir.path().join(RIGHT)).unwrap();
        assert!(wide_view(&front).is_some());
        assert!(wide_view(&dir.path().join(LEFT)).is_none());
    }
}
