//! Linux helpers the game can start under, each a switch in Settings → Game:
//! - GameMode (`gamemoderun`): Feral's daemon sets the processor and graphics card to full speed
//!   while the game runs;
//! - MangoHud (`mangohud --dlsym`): an overlay with FPS, frame times and load (`--dlsym` because
//!   Java loads OpenGL itself);
//! - the stronger graphics card on computers with two (laptops: the game would start on the
//!   built-in one), through NVIDIA's PRIME offload variables or `DRI_PRIME`.
//!
//! [`detect`] says what this computer has; [`plan`] turns the switches into the command prefix
//! and the environment, leaving out what is missing or already in the player's own wrapper.

use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

/// The player's switches (all off until turned on).
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase", default)]
pub struct LinuxLaunch {
    pub gamemode: bool,
    pub mangohud: bool,
    /// Start on the second, stronger graphics card when there is one.
    pub dedicated_gpu: bool,
}

/// Which kind of second graphics card there is: NVIDIA needs its own offload variables.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "lowercase")]
pub enum SecondGpu {
    Nvidia,
    Other,
}

/// What this computer has, for Settings (which switches can work) and for the launch.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct LinuxTools {
    pub gamemode: Option<PathBuf>,
    pub mangohud: Option<PathBuf>,
    pub second_gpu: Option<SecondGpu>,
}

/// Where distributions put these programs, besides `PATH` (Debian and Ubuntu put
/// `gamemoderun` in /usr/games, which a launcher started from the desktop may not have).
const EXTRA_DIRS: [&str; 3] = ["/usr/games", "/usr/local/bin", "/usr/bin"];

/// The program's full path from `PATH` or the usual folders.
pub fn find_program(name: &str) -> Option<PathBuf> {
    let path = std::env::var_os("PATH").unwrap_or_default();
    std::env::split_paths(&path)
        .chain(EXTRA_DIRS.iter().map(PathBuf::from))
        .map(|dir| dir.join(name))
        .find(|p| p.is_file())
}

/// What this computer has (nothing on other systems).
pub fn detect() -> LinuxTools {
    if !cfg!(target_os = "linux") {
        return LinuxTools::default();
    }
    LinuxTools {
        gamemode: find_program("gamemoderun"),
        mangohud: find_program("mangohud"),
        second_gpu: second_gpu(Path::new("/sys/class/drm")),
    }
}

const INTEL: &str = "0x8086";
const AMD: &str = "0x1002";
const NVIDIA: &str = "0x10de";

/// A stronger card beside the one the screen starts on: the screen's card (`boot_vga` 1) is
/// Intel or AMD and another card is NVIDIA or AMD. A desktop whose only card is NVIDIA, or
/// whose screen already runs on the NVIDIA card, has nothing to switch to.
fn second_gpu(drm: &Path) -> Option<SecondGpu> {
    let mut boot = None;
    let mut others = Vec::new();
    for entry in std::fs::read_dir(drm).ok()?.flatten() {
        let name = entry.file_name().to_string_lossy().into_owned();
        // card0, card1…; not the outputs (card0-HDMI-A-1).
        if !name.starts_with("card") || !name[4..].bytes().all(|b| b.is_ascii_digit()) {
            continue;
        }
        let read = |f: &str| std::fs::read_to_string(entry.path().join("device").join(f));
        let Ok(vendor) = read("vendor") else { continue };
        let vendor = vendor.trim().to_owned();
        if read("boot_vga").is_ok_and(|b| b.trim() == "1") {
            boot = Some(vendor);
        } else {
            others.push(vendor);
        }
    }
    let boot = boot?;
    if boot != INTEL && boot != AMD {
        return None;
    }
    if others.iter().any(|v| v == NVIDIA) {
        Some(SecondGpu::Nvidia)
    } else if others.iter().any(|v| v == AMD) {
        Some(SecondGpu::Other)
    } else {
        None
    }
}

/// The command prefix (before the player's own wrapper) and the environment for the switches
/// that are on and can work here. A program already in `own_wrapper` is not added twice.
pub fn plan(
    choice: &LinuxLaunch,
    tools: &LinuxTools,
    own_wrapper: &[String],
) -> (Vec<String>, Vec<(String, String)>) {
    let already = |name: &str| {
        own_wrapper
            .iter()
            .any(|w| Path::new(w).file_name().is_some_and(|f| f == name))
    };
    let mut prefix = Vec::new();
    if choice.gamemode
        && let Some(p) = &tools.gamemode
        && !already("gamemoderun")
    {
        prefix.push(p.display().to_string());
    }
    if choice.mangohud
        && let Some(p) = &tools.mangohud
        && !already("mangohud")
    {
        prefix.push(p.display().to_string());
        prefix.push("--dlsym".into());
    }
    let pair = |k: &str, v: &str| (k.to_owned(), v.to_owned());
    let env = match (choice.dedicated_gpu, tools.second_gpu) {
        (true, Some(SecondGpu::Nvidia)) => vec![
            pair("__NV_PRIME_RENDER_OFFLOAD", "1"),
            pair("__GLX_VENDOR_LIBRARY_NAME", "nvidia"),
            pair("__VK_LAYER_NV_optimus", "NVIDIA_only"),
        ],
        (true, Some(SecondGpu::Other)) => vec![pair("DRI_PRIME", "1")],
        _ => vec![],
    };
    prefix.extend(own_wrapper.iter().cloned());
    (prefix, env)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn card(root: &Path, name: &str, vendor: &str, boot: &str) {
        let dev = root.join(name).join("device");
        std::fs::create_dir_all(&dev).unwrap();
        std::fs::write(dev.join("vendor"), format!("{vendor}\n")).unwrap();
        std::fs::write(dev.join("boot_vga"), format!("{boot}\n")).unwrap();
    }

    #[test]
    fn finds_the_second_card_only_beside_a_built_in_one() {
        let dir = tempfile::tempdir().unwrap();
        // A laptop: Intel drives the screen, NVIDIA waits.
        card(dir.path(), "card0", INTEL, "1");
        card(dir.path(), "card1", NVIDIA, "0");
        std::fs::create_dir_all(dir.path().join("card0-eDP-1")).unwrap();
        assert_eq!(second_gpu(dir.path()), Some(SecondGpu::Nvidia));

        // A desktop with only an NVIDIA card: nothing to switch to.
        let desk = tempfile::tempdir().unwrap();
        card(desk.path(), "card1", NVIDIA, "1");
        assert_eq!(second_gpu(desk.path()), None);

        // An AMD laptop with a Radeon beside the built-in graphics.
        let amd = tempfile::tempdir().unwrap();
        card(amd.path(), "card0", AMD, "1");
        card(amd.path(), "card1", AMD, "0");
        assert_eq!(second_gpu(amd.path()), Some(SecondGpu::Other));
    }

    #[test]
    fn plans_only_what_is_on_and_found() {
        let tools = LinuxTools {
            gamemode: Some("/usr/games/gamemoderun".into()),
            mangohud: None,
            second_gpu: Some(SecondGpu::Nvidia),
        };
        let all = LinuxLaunch {
            gamemode: true,
            mangohud: true,
            dedicated_gpu: true,
        };
        let (prefix, env) = plan(&all, &tools, &["strace".into()]);
        assert_eq!(prefix, ["/usr/games/gamemoderun", "strace"]);
        assert!(env.contains(&("__NV_PRIME_RENDER_OFFLOAD".into(), "1".into())));

        // Nothing on: only the player's own wrapper, no variables.
        let (prefix, env) = plan(&LinuxLaunch::default(), &tools, &["strace".into()]);
        assert_eq!(prefix, ["strace"]);
        assert!(env.is_empty());

        // GameMode already typed in by hand is not added again.
        let (prefix, _) = plan(&all, &tools, &["gamemoderun".into()]);
        assert_eq!(prefix, ["gamemoderun"]);

        let amd = LinuxTools {
            second_gpu: Some(SecondGpu::Other),
            mangohud: Some("/usr/bin/mangohud".into()),
            ..LinuxTools::default()
        };
        let (prefix, env) = plan(&all, &amd, &[]);
        assert_eq!(prefix, ["/usr/bin/mangohud", "--dlsym"]);
        assert_eq!(env, [("DRI_PRIME".to_owned(), "1".to_owned())]);
    }
}
