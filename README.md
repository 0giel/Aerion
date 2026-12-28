<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/logo-light-text.png">
    <img src="docs/brand/logo-dark-text.png" alt="Aerion" width="420">
  </picture>
</p>

# Aerion

**Aerion** is a fast and **highly customizable** launcher for **Minecraft: Java Edition**
(Windows and Linux), with its own in-game mod: a full HUD you arrange with the mouse, dozens of
settings for every module, and your launcher theme inside Minecraft's menus.

**Highlights:** no data collection · a Start screen with a preview of your last world ·
24 HUD modules and elements, each with its own look · drag-and-resize HUD layout · theme editor
with live preview · Fabric, Quilt, Forge, NeoForge · Modrinth mods and modpacks · performance mods
in one click · one-click crash fixes · automatic updates.

> **Unofficial product.** Aerion is not approved by or associated with Mojang or Microsoft.
> "Minecraft" is a trademark of Mojang Synergies AB.

**[Join the Discord / Dołącz do Discorda](https://discord.gg/AuqDh2Hkgu)** · [Releases](https://github.com/0giel/Aerion/releases/latest) · [Issues](https://github.com/0giel/Aerion/issues)

![Start](site/assets/shots/home-amber-en.webp)

## Quick start

1. **Download.** Windows: [`AerionSetup.exe`](https://github.com/0giel/Aerion/releases/latest/download/AerionSetup.exe)
   (fetches the newest version, checks its signature and starts the launcher). Linux, in a terminal:

   ```sh
   curl -fsSL https://0giel.github.io/Aerion/install.sh | sh
   ```

   Other files (`.AppImage`, `.deb`, the classic Windows installer) are on the
   [Releases](https://github.com/0giel/Aerion/releases/latest) page.
2. **Sign in** with the Microsoft account that owns Minecraft: Java Edition.
3. **Create an instance** with *Fabric + Aerion*, press **Play**, then **Right Shift** in the game to
   arrange your HUD (its **Modules** button opens every setting).

## What's new

- **The whole launcher, drawn anew (1.23, mod 1.30.0):** Start with a preview of your last world,
  instances as covers like in a library of games, and clearer pages for mods, skins, friends,
  statistics and settings. The corner of Start shows which friends are online. Minecraft 26.4.1.
- **More FPS and ready HUD layouts (1.22, mod 1.29.0):** three more speed-up mods in the one-click
  pack (chests, particles, leaves), an after-game summary that spots a frame limit, and HUD layouts
  for PvP, survival, building and recording.
- **Islands menu and a new title screen (1.21, mod 1.28.0):** the game menu as separate panels that
  keep clear of the module being set up, settings in parts, and cards of your last worlds and
  servers on the title screen. The earlier layouts can still be picked.
- **Friends, redone (1.20.1, mod 1.27.0):** one list with the chat beside it, friends only once
  they accept, and Shift+Tab for your friends in the game.
- **Friends' chat (test) and new instance pages (1.20, mod 1.26.0):** an optional chat through the
  Aerion server, in the launcher and in the game; redesigned instance pages with their own banners.
  Both are off until you switch them on.
- **Records, your computer, Linux extras (1.19, mod 1.25.0):** a Records card in statistics, a
  computer info card, GameMode/MangoHud switches on Linux; a HUD editor tour in the game.
- **Search fix (1.18.1, mod 1.24.1):** settings search shows single options again; the game menu
  rebuilt inside for faster new features.
- **Settings search, button shape, menu layout (1.18, mod 1.24.0):** search and reset in settings; button
  shape and menu layout apart from the look; fire preview and sounds by kind in the game.
- **Settings in pages (1.17, mod 1.23.0):** the launcher's settings in grouped pages; Aerion settings
  from a cog on the title screen; the game menu and module lists in smaller groups.
- **First setup in the game (1.16.1, mod 1.22.1):** theme, style, a HUD set and volume when the game
  starts for the first time; the HUD follows the menu style; the Tools tab in groups.
- **Share HUD profiles, favourites (1.16, mod 1.22.0):** copy a profile as a code or file, a key
  per profile; star or hide modules in the menu list; menu size and animation; Alt shows distances
  in the HUD layout.
- **Horse stats (1.15.1, mod 1.21.0):** a horse's, donkey's or llama's inventory shows its speed,
  jump, health and a score; a HUD module shows the same while you ride.
- **Cloud in the game, Right Shift layout back (1.15, mod 1.20.0):** a Cloud tab in the in-game menu
  with your worlds, their Drive copies and space; Right Shift opens the HUD layout with *Modules*
  again; Settings → Game lists every instance's shared game settings.
- **XP bottles to mend (1.14.2, mod 1.19.0):** Armor status shows how many bottles o' enchanting it
  takes to mend your Mending armor to full.
- **Smoother pages on Linux (1.14.1):** pages no longer stall for a moment the first time they open
  (Settings went from ~0.35 s to ~0.1 s), and the Settings section list jumps to the right place.
- **Cloud page (1.14):** world backups on Google Drive in one place, with the space they take, every
  world of an instance at once (new ones too) and a quick way to keep only the newest copies.
- **No more random freezes on NVIDIA (1.13.2):** the launcher window on Linux with an NVIDIA card
  no longer stops responding after a few minutes of use.
- **Easier first steps (1.13.1):** the first start offers Minecraft with the Aerion mod, a mod for
  an instance without Fabric asks to switch it, Home has an "HUD in game" button, and the bottom
  menu shows names under its icons.
- **Theme codes in the game (1.13, mod 1.18):** copy the theme you use as a short code and paste a
  friend's right in the game's Aerion menu, with a look at its colours before adding it. The menu
  can let the world keep going in singleplayer and remembers its last page as long as you choose.
- **Keys that follow you (1.12.1):** turning on the shared game settings in an instance asks
  whether to keep its key bindings or take the shared ones, and a launcher window that stops
  responding reloads itself.
- **Schematics, data packs into worlds and tray actions (1.12, mod 1.17):** a Schematics tab in
  each instance and in the game's Aerion menu (Tools) keeps your Litematica files in one place: add
  them by dropping them on the window. Data packs go into the worlds you pick. The tray icon plays
  your last instance, stops the game or shows its logs. Ctrl+F searches the page, Ctrl+, opens
  Settings.
- **An easier mod menu (mod 1.16):** Right Shift opens the whole menu, also from the title screen
  (the new *Aerion* button). A short guide on first start shows the keys. Quick search suggests what
  you changed last, and the new Tools tab gathers skins, keys, profiles, mods, sounds and waypoints.
- **Copy history and a player preview (1.11):** pick any older copy of a world on Drive and bring
  it back, over the world or beside it as a new one, in the launcher or in the game's world list.
  Worlds show whether their copy is up to date. The skin window in the game shows your player, with
  an elytra to see your cape on it.
- **World backups on your Google Drive (1.10):** click the cloud next to a world, in the launcher or
  in the game's world list, and a copy goes to your own Google Drive when you leave the game. Get it
  back on any computer, or download a world from another instance in one click, in the game too.
  It's built in: no extra mods or programs. The launcher only sees the files it made
  ([privacy policy](https://0giel.github.io/Aerion/privacy.html)).
- **Windows in the world (1.3):** hang any window of your computer in the game and click and type
  into it. Share it, and Aerion players near you see it and hear its sound, in a world opened with
  *Host a world* or on a server with the
  [Aerion Screens](https://github.com/0giel/Aerion/releases/latest) mod. You choose who may watch.
  Friends on another launcher can get Aerion Screens on its own: one Fabric mod for players and
  servers.
- **Also in 1.3:** instance codes (one short text rebuilds a whole instance), *Tune automatically*
  on the Performance page, a skin editor, theme codes, streamer mode (F7), a quick wheel, shulker
  box previews and a map that remembers explored terrain.
- **The hotbar menu (1.2):** the launcher's menu can sit at the bottom, like the game's hotbar.
- **A new look (1.1):** your player stands on a floating island on the Start screen, in the
  colours of your theme. Performance mods in one click for any Fabric or Quilt instance.
- Earlier: HUD profiles, an in-game map with waypoints, a key editor, friends with a *Join* button,
  a screenshot gallery, an after-game performance summary and badges.

![A friend's shared window, seen in the game](docs/screenshots/windows.gif)

![Friends in the game](site/assets/shots/ingame-en.webp)

## The Aerion mod

Create an instance with **Fabric + Aerion**, or switch the mod on in any Fabric instance. It works
on **Minecraft 26.4.1, 26.4, 26.3 and 1.21.11**, needs no Fabric API and never touches your mods folder.

![The HUD in a world](site/assets/shots/hud-en.webp)

### Arrange your HUD

Press **Right Shift** in the game, or the **Aerion** button in the menu.

- Drag a module anywhere. It snaps to the screen and other modules, with guides.
- Pull a square on any corner to resize it, or nudge it with the arrow keys.
- Undo a change or reset the layout.
- The world stays as you see it in play, so you can judge the layout against the real picture.

![Arranging the HUD](site/assets/shots/editor-en.webp)

### Modules

FPS, CPS, coordinates, direction, speed, ping, clock, session time, world day, light level, memory,
armor, armor warning, totem counter, item counter, potion effects with their icons, death position,
keystrokes, minimap, resource pack and active toggles. The game's own **boss bar, scoreboard and chat**
can be moved, resized or hidden too.

![The mod's menu, setting up a module](site/assets/shots/menu-en.webp)

### Make every module your own

Each module has its own options, a key to turn it on or off, and its own look, or the look they all
share:

- text color, background and its opacity, border and its thickness, corners, padding, alignment,
- smooth text or Minecraft's font,
- a full color picker with color codes, and **chroma**, a color that keeps moving, with its own
  speed and a wave across letters.

![When a module shows up](site/assets/shots/behavior-en.webp)

### Game features

Each is switched on separately, and none needs a box on your screen.

- **Hitboxes** in your colors, with another color when a target is in hit range
- **Sound editor:** a volume for every sound in the game, with search and a list of what you just heard
- **Overlays:** lower or fade the fire, remove the pumpkin view, totem animation, vignette and
  other effects, add a screen tint and red edges at low health
- **Crosshair:** your own shape, size and colors
- **Block outline:** color, thickness, fill
- **Waypoints** with a name, color and distance, also on the minimap
- **Light numbers** on the floor around you
- **Hurt cam** strength, **zoom**, **freelook**, **fullbright**, **perspective** and **FOV** keys,
  toggle sprint and sneak
- **Chat:** times, counted repeats, history after disconnecting, opacity
- **Time and weather** that only you see, and the **color of hits**
- **Screen background:** remove the tint and blur behind the inventory and menus

The minimap shows terrain only, and there is no player radar or anything that shows players or mobs
through walls. Some servers forbid extras like freelook, fullbright, hitbox colors or removed
overlays, so check a server's rules first. Those features are off by default.

### Your theme, in the game

Minecraft's buttons, sliders and menu backgrounds follow your launcher theme, sharp at every scale,
with the theme's particles and the Aerion logo. Change the theme or any HUD setting in the launcher
and a **running game updates within a second**. Each part can be switched off.

![Minecraft's title screen with the Aerion mod](site/assets/shots/title-en.webp)

The launcher can edit the HUD as well:

![HUD page in the launcher](docs/screenshots/hudpage.webp)

## The launcher

- **Microsoft account sign-in** for players who own the game, with silent token refresh.
- **Instances:** separate game folders per version and mod setup, each with its own icon,
  favourites and groups. Import from other launchers, put a game folder on another drive, or choose
  a world to enter right after start.
- **Vanilla and mod loaders:** Fabric, Quilt, Forge and NeoForge, installed automatically with the
  right Java from Mojang. Move an instance to a newer Minecraft version with its mods updated.
- **Mods, resource packs, shaders and modpacks** from Modrinth (and CurseForge with your own API key).
- **Mod manager:** a check before launch for duplicates, missing dependencies and conflicts, update
  checks in the background, any older version on demand, replacement suggestions.
- **Worlds, servers and screenshots:** world backups (also on your Google Drive), a server list with
  live status, a gallery.
- **Crash help:** Aerion explains the crash, points at the mod behind it and can **disable it and
  relaunch in one click**. **Share log** uploads a report to mclo.gs for your Discord, with sign-in
  tokens and your computer's user name removed first.
- **Skins:** a local library with a 3D preview; wear a skin, choose a cape, or keep both as an outfit.
- **Performance page:** how the last game ran in plain words, a button that tunes it, and live FPS,
  processor, memory and graphics card.
- **Statistics**, **automatic updates** with a short "What's new", Polish and English.
- **Experimental:** build your home screen and your own pages from widgets.

![Instances](site/assets/shots/instances-en.webp)

![Mod browser](site/assets/shots/mods-en.webp)

![Friends](site/assets/shots/friends-en.webp)

![Skins](docs/screenshots/skins.webp)

![Statistics](docs/screenshots/stats.webp)

## Make the launcher yours

- **7 built-in themes**, a **theme gallery** and a **theme editor** with instant preview: colors,
  corners, density, sidebar or top navigation, UI scale, fonts, blur and shadows, animation speed.
- **Backgrounds:** solid color, gradient, **your own image or video**, particles.
- **Arrange the launcher:** reorder or hide sidebar items and home-screen blocks.
- **Custom CSS** and themes as plain JSON files, updated live.
- **Simple by default:** everyday options up front, JVM arguments and the like in "Advanced".

![Appearance settings with a live preview](docs/screenshots/settings.webp)

## Accounts, privacy and security

- **Aerion collects no information about you.** No telemetry, no analytics, no tracking, no Aerion
  account. Your statistics, settings and libraries stay on your computer. The launcher only talks to
  the services needed for what you do: Microsoft and Mojang (sign-in, game files),
  Fabric/Quilt/Forge/NeoForge (loaders), Modrinth or CurseForge (when you browse mods), Adoptium (Java
  when Mojang has none for your system), GitHub (updates of the launcher and the mod, theme gallery, badges) and mclo.gs (only when
  you share a log). Minecraft itself has its own telemetry, which Mojang controls.
- Sign-in uses Microsoft's official OAuth flow and the official Minecraft services. Aerion verifies
  game ownership and **does not offer any way to bypass licensing**; offline play is only available
  after a licensed account was added.
- Tokens are kept only in the operating system's credential store and are never sent anywhere except
  Microsoft and Mojang. The small **Aerion server** is used only by the optional friends' chat and
  badges, off until you turn it on ([what it stores](https://0giel.github.io/Aerion/privacy.html)).
- Updates are signed and verified before they are installed.
- All game files are downloaded from Mojang's servers at run time; no Minecraft assets are
  redistributed.

## Download

Get the latest version from [Releases](https://github.com/0giel/Aerion/releases/latest):
`AerionSetup.exe` (or the classic `Aerion_x.y.z_x64-setup.exe`) for Windows, the one-command
installer, `.AppImage` or `.deb` for Linux. Installed copies update themselves. The Windows installer isn't signed by Microsoft yet, so SmartScreen may warn you: choose
"More info", then "Run anyway".

### Code signing policy

An application for free code signing is being prepared; current Windows releases are not signed
with that certificate yet. How releases are built, what will be signed and who approves it:
[Code signing policy](https://0giel.github.io/Aerion/code-signing.html).

## Status

Actively developed by one person and open source under the GPL-3.0 ([latest release](https://github.com/0giel/Aerion/releases/latest)). Microsoft sign-in is approved
by Mojang. Bug reports and ideas are welcome in [issues](https://github.com/0giel/Aerion/issues).

## Building from source

### Before first use

1. **Microsoft sign-in** works out of the box in the released installers. A build from source needs
   its own Azure application approved by Mojang — [docs/AZURE_SETUP.md](docs/AZURE_SETUP.md) — and
   never another launcher's client ID. Without one, everything except signing in works.
2. **CurseForge** (optional) needs a personal API key from <https://console.curseforge.com>,
   entered in *Settings → Mods* (stored in the OS keyring) or as `CURSEFORGE_API_KEY`.
   Modrinth needs nothing.

### Build and run

Requirements: Rust ≥ 1.88 (`rustup`), Node.js ≥ 22 and pnpm; on Linux the WebKitGTK 4.1 stack:

```sh
sudo apt install libwebkit2gtk-4.1-dev libayatana-appindicator3-dev librsvg2-dev libxdo-dev libssl-dev
```

```sh
pnpm install
pnpm tauri dev      # development, hot reload
pnpm tauri build    # release build + installers (NSIS/MSI, deb/AppImage, dmg) in target/release/bundle
```

Without root on Linux, `scripts/linux-devroot.sh` unpacks the `-dev` packages into a private
prefix and `source scripts/env.sh` points the build at it (see [CONTRIBUTING.md](CONTRIBUTING.md)).

### Configuration

| Variable | Effect |
|----------|--------|
| `LAUNCHER_MSA_CLIENT_ID` | Azure client ID (run time, or build time for distributed builds) |
| `CURSEFORGE_API_KEY` | CurseForge key (otherwise entered in Settings) |
| `AERION_UA_AUTHOR`, `AERION_UA_CONTACT` | Build time: identity in the Modrinth `User-Agent` (`author/aerion/version (contact)`) |
| `AERION_HOME` | Put all launcher data in this folder (old name `LUNCHER_HOME` also accepted) |
| `LAUNCHER_DEV_OFFLINE=1` | Debug builds only: offline accounts without a Microsoft account |

Put them in a `.env` file (never commit it) or set them in the shell.

**Data folder**: Windows `%LOCALAPPDATA%\Aerion`, Linux `~/.local/share/aerion`, macOS
`~/Library/Application Support/Aerion`. **Portable mode**: create an empty file named `portable`
next to the executable — data then lives in `data/` beside it.

### Troubleshooting

- **Linux: blank window.** Aerion works around two known causes automatically: broken fontconfig
  caches (symlinks between cache versions, left by newer Flatpak runtimes) and the NVIDIA DMA-BUF
  renderer. The log says when a workaround is active. To repair the font cache for every app:
  `find ~/.cache/fontconfig -name '*.cache-*' -type l -delete && fc-cache`.
- **Linux + NVIDIA: game crashes in `libnvidia-glcore`.** Aerion sets
  `__GL_THREADED_OPTIMIZATIONS=0` for the game by default; an instance variable overrides it.
- **No sound in very old versions on PipeWire** (1.8.9–1.16.5 ship an old OpenAL); the game runs.
- **"Invalid app registration"** — the Azure app awaits Mojang's approval
  ([docs/AZURE_SETUP.md](docs/AZURE_SETUP.md)).
- Launcher logs: *Settings → Data & storage → Launcher logs*; game logs: *Console* or the
  instance's *Logs* tab.

### Documentation

- [docs/PLAN.md](docs/PLAN.md) — research, architecture, milestones
- [docs/STATUS.md](docs/STATUS.md) — what is verified, running log
- [docs/DECISIONS.md](docs/DECISIONS.md) — design decisions
- [docs/THEMING.md](docs/THEMING.md) — theme format and tokens
- [docs/AZURE_SETUP.md](docs/AZURE_SETUP.md) — Microsoft sign-in setup
- [CONTRIBUTING.md](CONTRIBUTING.md) — commands and conventions for contributors

### Development

| Task | Command |
|------|---------|
| Rust tests / lint | `cargo test --workspace` · `cargo clippy --workspace --all-targets -- -D warnings` · `cargo fmt --all --check` |
| Frontend checks | `pnpm check` · `pnpm lint` · `pnpm test` |
| Regenerate IPC types | `cargo test -p aerion -- --ignored export_bindings` |
| Vanilla smoke test | `cargo run -p launcher-core --example smoke -- 26.3` |

Commits follow [Conventional Commits](https://www.conventionalcommits.org). CI runs on Windows,
Linux and macOS.

Third-party terms: Modrinth API (unique User-Agent), CurseForge 3rd-Party API Terms (no caching,
personal keys, no identity concealment through proxies), Mojang's EULA and brand guidelines.

Aerion is developed with help from AI coding tools. Every change is reviewed and tested in game
before it ships.

## License

[GNU General Public License v3.0](LICENSE). Dependencies keep their own licences. Minecraft is a
trademark of Mojang Synergies AB; Aerion contains none of its code or assets.
