# Features: what Aerion does, where it lives, what is verified

A map for anyone picking the project up: every feature, the code behind it, how far it has been
checked, and how it got here. File-level detail is in [`FILES.md`](FILES.md), the reasons behind
the design in [`DECISIONS.md`](DECISIONS.md), user-facing notes per release in
`src/lib/changelog.ts`, the running test log in [`STATUS.md`](STATUS.md).

Latest releases: launcher **1.4.4** (2026-12-08), Aerion mod **1.5.0** (2026-12-07), Aerion Screens
**1.2.0** on Modrinth (submitted for review 2026-11-18).

## 1. The three products

| Product | What it is | Built from | Shipped as |
|---|---|---|---|
| Aerion launcher | Tauri 2 app (Rust + Svelte 5) for Minecraft: Java Edition | `crates/launcher-core`, `src-tauri`, `src` | GitHub release `v<version>` (Linux .AppImage/.deb, Windows setup + AerionSetup.exe), self-updating via `latest.json` |
| Aerion mod ("Aerion UI", id `aerion`) | Fabric client mod: the launcher's theme in the game, HUD, client features | `mod/common`, `mod/v26_3`, `mod/v1_21_11` | Bundled in the launcher (`src-tauri/resources/aerion-ui-<mc>.jar`); updates without a launcher release through tag `mod-v<version>` and `data/mod-latest.json` |
| Aerion Screens (id `aerion_screens`) | Windows of the computer in the world, shared with players nearby; one jar for players and servers | `mod/screens`, `mod/screens_v26_3`, `mod/screens_v1_21_11` | Nested inside every Aerion mod jar (jar-in-jar); on its own in `release/screens/`, GitHub mod releases and https://modrinth.com/mod/aerion-screens |

Supported game versions for both mods: **26.3** and **1.21.11** (Fabric, no Fabric API needed).

## 2. Launcher

| Area | What the player gets | Code |
|---|---|---|
| Start | Floating-island scene in the theme's colours (per-instance biome: meadow, winter, desert, nether), player model, Play button with instance menu, recent and favourite instances | `src/lib/pages/Home.svelte`, `SkyIsland.svelte`, `SkinViewer` |
| Menu | Sidebar panel or a hotbar at the bottom (default for new settings, keys 1–9 and the wheel); first-start wizard picks theme and menu | `App.svelte`, `Onboarding.svelte` |
| Instances | Create (vanilla, Fabric, Quilt, Forge, NeoForge, "Fabric + Aerion", experimental Horizon; offered greyed out while its GitHub project is gone), clone, groups, icons, favourites, right-click actions, import from other launchers, `.mrpack`/CurseForge/own modpacks, **instance codes** (`aerionI1:` short text that rebuilds an instance; Export → Code, Instances → Import → Paste code) | `Instances.svelte`, `InstanceDetail.svelte`, `src/lib/instanceCode.ts`, `commands/instances.rs`, `commands/mods.rs` (`install_shared_content`) |
| Mods | Modrinth + CurseForge browser, quick install with dependencies, any version (pinned), updates in the background and "Update everything" (worlds backed up first), replacements for missing mods, pre-launch check (duplicates, missing deps, conflicts), performance pack in one click (Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling) | `pages/mods/`, `launcher-core/src/mods/` (`boost.rs` holds the pack) |
| Restart and come back | Mods changed while the game runs (any page): the instance's content tab shows "Restart and come back". The launcher leaves `<status>.restart` for the mod, which notes the world folder or server in `<status>.rejoin` and closes the game the normal way (world saved); the launcher waits (up to 60 s, else `launch.restartUnanswered`) and starts it again with Quick Play into that place. Fabric can't load or unload mods in a running game (checked 2026-12-07: other launchers either toggle their own built-in features or restart automatically, e.g. the Toggle Mods mod). Verified in the harness on 26.3: closed and back in the same world in ~13 s, the world saved, the disabled mod gone | `commands/launch.rs` (`restart_instance`, `mods_changed_while_running`), `games.rs` (`mod_jars` snapshot), `aerion_mod.rs` (`request_restart`, `take_rejoin`), `AerionClient.restartRequest`, `ContentTab.svelte` |
| Accounts | Microsoft sign-in (Mojang-approved app id), offline accounts in debug builds, tokens in the OS keyring | `launcher-core/src/auth`, `accounts.rs` |
| Skins | Library, capes, 3D viewer, **skin editor** (pencil, eraser, picker, fill, undo) | `Skins.svelte` |
| Friends | Names with faces, who is hosting, *Join* (e4mc addresses found in pasted messages) | `Friends.svelte`, `launcher-core/src/friends.rs` |
| Statistics, Screenshots | Play time per instance; a gallery of all instances' screenshots | `Stats.svelte`, `Screenshots.svelte` |
| Performance | Live CPU/RAM/GPU, after-game summary (FPS, memory peak, hints with fix buttons), **Tune automatically** (memory, render distance, speed-up mods), the Aerion mod's own cost per frame | `Performance.svelte`, `launcher-core/src/perf.rs`, `sessions.rs` |
| Console | Game log with crash analysis (points at the likely mod, can disable it) | `Console.svelte`, `launcher-core/src/game/crash.rs` |
| Settings | Appearance (themes, theme editor and **theme codes** `aerion1:`, video/GIF backgrounds, cards incl. "Blocks", menu position, lite mode), languages (en, pl, German beta), shared game options between instances, data export/import, Discord status, updates | `Settings.svelte`, `ThemeEditor.svelte`, `src/lib/theme/`, `src/lib/i18n/` |
| HUD in the launcher | Edit the in-game HUD layout and modules from the launcher | `HudEditor.svelte`, `aerion_mod/hud.rs` |
| Updates | Signed self-update; package-managed installs (AUR/winget drafts) turn it off with `/usr/lib/aerion/no-self-update` or `AERION_NO_SELF_UPDATE=1` | `commands/updates.rs`, `packaging/` |

## 3. Aerion mod (in the game)

Reads `<root>/aerion-mod/theme.json` and `hud.json` (the launcher writes both; a running game picks
changes up within a second). Menus: **Right Shift** opens the HUD layout, its *Mods* button the
menu (sections, module tiles, a search over all settings at the top).
Menu layout (`features.menus.options.layout`: "live" by default, "tiles" the previous new layout, "cards" for players coming from other clients, "classic" the old one; a stored "new" from before means "live"):
- **Menu, live layout ("Na żywo", 2026-12-06):** in a world the menu is a panel at the screen's edge (`AerionMenu.liveWindow`, 220 units wide, full height) over the game and the HUD, with no blur or veil (`veil()` false). Head: logo, search ("search or just type": any typing goes to the search over everything; module and feature hits have their switch in the row), a widen button (four corners: the full window on the same tab, kept between openings; "Back to the panel" or Esc shrinks it again; asked by the owner 2026-12-07; the frame morphs between the panel and the window in 280 ms, the new view showing inside it: `morphFrom`/`targetRect`), close. Tabs HUD (count on) / Game (count on) / Look / More. HUD and Game list the modules and features in groups (`HUD_GROUPS`, `GAME_GROUPS`; anything new lands in the last group), one row each: icon, name, what it shows now (`Hud.valueText`: a text module's first line) or the feature's key, switch. A click on the row grows the panel by a settings column (`LIVE_INSP_W` 240 units, width eased in `liveW`; `liveInspector` + `inspector()`, without the preview scene): the list stays on the left with its own scroll, the settings with the name and switch on the right, scrolling on their own (owner, 2026-12-09). Clicking the open row again or Esc shrinks it back. Where the screen is too narrow for both, the settings open as a page over the panel (`livePageHead`; back arrow, name and switch). Until 2026-12-07 they opened inside the list, which the owner found cramped; 2026-12-07 to 2026-12-09 always as the page. Clicks are clipped per column (`Hit.clipTop/clipBottom`). HUD modules beside the panel can be dragged with it open (owner, 2026-12-09; option `menus.dragHud`, on by default): hovering marks the module, dragging moves it with the HUD editor's snapping and guide lines (`HudEditor.moveTo`/`placeAt`), a click without moving opens its settings; the panel doesn't change sides during a drag. The foot hint then says "Drag modules". Hovering a row marks the module on the HUD (outline and tag "Name · on/editing"); a switched-off one is drawn faintly where it would be (`Hud.drawGhost`). The HUD is drawn with `Hud.render(g, true, false)` (no stand-ins for the game's own elements). The panel moves to the other edge when the open module is under it (`liveSide`). Chips: HUD profile (opens Profiles), "Only on". Foot: one accent button "Edit HUD layout" and a hint. Look and More list sections (Game look, Shared look; Profiles, Sounds, Waypoints, Windows, Keys); since 2026-12-09 (owner: "niech te guziki dostaną własne menu") a click opens the section's own page in the grown panel beside the list (`liveSection`, `panelSection()`, `sectionBody()`; 270 units wide, Keys and Windows 330), clicking it again or Esc closes it; on screens too narrow for both it opens the full window as before (Esc or its corner button, corners pointing in, goes back). Long toggle labels take two lines in narrow columns, long slider labels are cut. Crosshair and hotkeys (`FULL_PAGE`) also open in the grown panel, in a 330-unit column (owner, 2026-12-09); before they always opened the full window. The full window of the live layout matches the panel (2026-12-07, owner: "bardziej spójne"): HUD modules and features show the panel's groups and rows (`liveSplit`, `liveList(..., inline=false)`) with the chosen one's settings on the right; typing searches everything as on the panel; the sidebar has no Start entry and ends in the accent "Edit HUD" button. Hotkeys and crosshair settings open as a full page. Outside a world (title screen) the tiles layout is used. Speed (2026-12-07): rounded shapes take their corners from one picture made at first use (`Draw.corners`, smoothed quarter circles, rings and ring insides up to 40 screen pixels), so a rounded box is 3 fills and 4 small images instead of about six fills per corner row; this also speeds up HUD module boxes. Search hits are worked out only when the text changes, row values at most 4 times a second, cut texts are kept (`CUT`). Measured with a temporary timer on 26.3: the menu's frame went from 10–14 ms to about 1.6 ms of CPU. Verified in game on 26.3 (2026-12-06): hover marks and ghosts, inline settings change the HUD live, switches, scrolling, flip to the left, type-to-search and opening a hit, Look tab to the full window and back, Esc to the HUD layout; not yet on 1.21.11.
- **Menu, cards layout ("Karty", 2026-12-09, not released yet):** for players used to other PvP clients (owner's request). One window (`AerionMenu.cardsWindow`, 600 units): logo and the sections as tabs along the top (Mods, Sounds, Waypoints, Windows, Keys, Game look, Shared look; only icons when the window is narrow, `cardsTabs`), the HUD profiles on the left under Mods (a click switches, the cog opens the Profiles page, "+ New profile", accent "Edit HUD"; `cardsSide`, whole rows only, the wheel scrolls it), chips All/HUD/Features and the search over the grid (`cardsChips`). Every module and feature is a card in name order (`cardIds`, Collator): icon, name, "Options" (opens the page with tabs and the back arrow), a small button for the HUD layout (modules) or the key tab (features with a key), and a green "Enabled" / red "Disabled" bar that switches it (`cardAt`; colours mixed into the control colour, dark text on light themes). The page body is shared with the other layouts (`pageBody`). Verified in game on 26.3 and 1.21.11 (dark and Light theme, narrow window, profiles, search, chips, options page, Esc back; tiles and live unchanged).
- **Menu, new layout:** module tiles show the module's icon (in the accent when on; live previews on sky and grass were used until 2026-12-07, when the owner asked for icons again; the inspector keeps its preview); a clicked tile opens its settings beside the list (`AerionMenu.split`/`inspector`), with sections that fold and show a summary when closed. Narrow windows and full pages (hotkeys, crosshair) keep the page with tabs.
- **HUD layout:** unchanged by the new layout (a module list, a card beside the module and a bottom dock were tried and dropped by the owner, 2026-12-03).
- **Menu opacity:** `features.menus.options.opacity` 50–100 (default 85): the window is a little see-through, lighter at the top, with a faint light line along its top edge (Game look → Aerion menu opacity).
- **Start page (new layout only):** first in the menu: a search box (the sidebar's search), HUD profile cards with a small map of their layout (click = use it, "+ New profile"), six quick switches (fullbright, hitboxes, zoom, streamer mode, fewer FPS in the background, chunk borders) and "Recently changed" (the last 8 modules/features changed, kept in `aerion-mod/recent.json`; `hud/Recent.java`).
- **Every feature without a restart** (`features.menus.options.loadAll`, Game look, off by default): `MixinGate` applies all feature mixins at start, so a feature switched on later works at once (normally the mixins of features off at start are left out, for other mods' sake, and need a restart). Verified on 26.3 2026-12-07.
- **Control panel** (`hud/ControlPanel.java`, `Features.menuKey`): holding the menu key (Right Shift) for 220 ms drops a panel from the top of the screen; a short press still opens the HUD layout. The game keeps running (no pause, no veil). Contents: search (click opens the menu's search), HUD profile chips (+ New), the player's switches (default fullbright, hitboxes, zoom, streamer, background FPS, chunk borders, freelook, screens; up to 12, features or HUD modules; right click = its settings), sliders for brightness (the fullbright level while fullbright is on), FOV and master volume (the game's own options), and buttons Edit panel / Edit HUD / All settings. It stays open after the key is let go; any key closes it (the change is kept, and a held key such as W goes on in the game). Edit panel: drag to reorder, minus removes, a scrolling tray adds. Kept in `aerion-mod/panel.json`. Off: `features.menus.options.panel = "0"` (Game look → "Hold the menu key: control panel"). Key repeat while held is ignored (`Features.menuKeyHeld`). Mouse buttons use `InputConstants.MOUSE_BUTTON_*` (26.3 numbers them 1/2/3, 1.21.11 0/1/2). Options are saved through `Features.saveOptions` (the player's own gamma, not fullbright's). Verified in game on 26.3 (2026-12-06): hold opens and it stays, any key closes (held W keeps walking), tap = HUD layout, toggles, sliders, right click, edit (remove/add/drag, saved); not yet on 1.21.11. The owner asked for "any key closes" instead of "letting go hides it".

| Area | What it does | Code |
|---|---|---|
| Theme in the game | Menus, buttons, inventories, tooltips, chat, hotbar, player list and furnace/brewing progress in the launcher's colours; title screen with aurora / panorama / your world, "Host a world" (LAN + e4mc), Look panel | `common/.../Theme.java`, `mixin/`, `features/WorldLook.java` |
| HUD | 30+ modules (FPS, CPS, coordinates, armor, potions, keystrokes, minimap, map with memory of explored terrain, reach, combo, stopwatch, …), looks (Minimal, Glass, Neon, Retro), anchors, auto-hide by situation with show time, HUD profiles | `hud/Hud.java`, `HudEditor.java`, `Profiles.java`, `Situations.java`, `MapMemory.java` |
| Features | Zoom, freelook, fullbright, hitboxes, sound editor, overlays, crosshair, block outline, light numbers, chunk borders, TNT timer, waypoints (also shared from chat with a `[+]`), streamer mode (F7; it also hides the position in the look of the world: texture turns, the shift of plants without collision and the cloud pattern come from a stand-in position keyed at random every start, `features/Disguise.java`, `BlockStateDisguiseMixin`, `CloudDisguiseMixin`; option "Hide where you are in the look of the world", on; against screenshot tools such as CoordsFinder (texture rotations) and grassfinder (grass offsets); verified on 26.3 with Sodium 2026-12-07), quick wheel (`; a slot holds an action, any game feature switched on and off (`f:id`), any HUD module shown and hidden (`m:id`) or a command (`cmd:text`, from the hotkeys or typed; sent with `CommandKeys.send`), picked from a searchable list in its settings, 2026-12-07), shulker box preview (hold Shift), quick moving in inventories (Shift + drag moves stacks, the wheel moves single items; off with Mouse Tweaks and in creative), food values (AppleSkin-like; saturation kept live on servers with Aerion Screens), enchantment glint colour, fewer particles, badges | `features/` |
| Restart from the game | When a feature needs a restart (its mixins were left out at start), the hint in the menu has a button "Restart and come back": the mod notes the world or server in `<status>.rejoin`, leaves `<status>.relaunch` and closes the game the normal way; the launcher sees `.relaunch` when the game ends (not after a crash) and starts it again with Quick Play into that place. Only when the launcher passed `-Daerion.relaunch=1` (other launchers: no button). Verified on 26.3 2026-12-08 (1.7 animations switched on, back in the same world at the same spot) | `AerionClient.restartAndReturn`/`canRelaunch`, `AerionMenu.restartHint`, `aerion_mod.rs` (`take_relaunch`), `games.rs` |
| Screenshot helper | "Saved screenshot as …" gets [Copy] [Folder] [Delete] (Delete asks for a second click within 4 s); option "copy every new screenshot". Copy puts the picture on the system clipboard: PowerShell on Windows, wl-copy (Wayland) or xclip (X11) on Linux, nothing on macOS. The buttons only act on a `.png` in this game's screenshots folder written in the last 30 s, so a server's look-alike message can't reach other files. Feature `screenshots`, on | `features/Screenshots.java`, `ChatTweaks`, `ScreenClickMixin` |
| Held item | Size of the item in the main and the other hand (30–150 %) and its place (sideways, up/down, forward/back), first person only. Feature `heldItem`, off | `features/HeldItem.java`, version `HeldItemMixin` |
| 1.7 animations | Sword blocking (a raised shield in the other hand is hidden and the sword takes the old block pose), no dip of the item after a hit (`getItemSwapScale` wrapped), camera down at once when sneaking. Looks only. Feature `oldAnimations`, off | `features/HeldItem.java`, version `HeldItemMixin`/`HandSwapMixin`, `CameraSneakMixin` |
| No restart for the 2026-12-09 features | The mixins of item physics, name tags, the Tab list, pop-ups, motion blur, particles and the particle editor always apply (not in `MixinGate.SERVES`, owner's request 2026-12-09): switched on in a running game, they work at once; while off each costs one settings check | `MixinGate.java` |
| Title and action bar | HUD game elements like the boss bar: the big title with its subtitle (`title`, box 260×68 around the middle) and the text above the hotbar (`actionbar`, 200×12) are moved, scaled or hidden (`options.hide`); off = the game's place. Hooks on `extractTitle`/`extractOverlayMessage` (26.3) and `renderTitle`/`renderOverlayMessage` (1.21.11) | `Hud.java` (`GameElement`, `gameBox`), version `HudMixin`/`GuiMixin` |
| Item physics | Dropped items lie flat on the ground (blocks stand on it), each with its own fixed turn; in the air they tumble (`options.spin`, %). The renderer's pose is reset right before `submitMultipleFromCount` and placed again; `onGround` is carried on the render state. Looks only. Feature `itemPhysics`, off | `features/ItemPhysics.java`, `ItemEntityRendererMixin`, `ItemEntityRenderStateMixin` |
| Name tags | Names above players and mobs: size 50–200 % (grows upwards), the dark box's opacity, a text shadow. Feature `nameTags`, off | `features/NameTags.java`, version `NameTagLookMixin` (26.3 `SubmitNodeCollection`; 1.21.11 `NameTagFeatureRenderer.Storage` + `NameTagShadowMixin`) |
| Player list (Tab) | Ping as a coloured number in ms instead of bars (the column is 12 wider); the server's header and footer can be hidden. Feature `tabList`, off | `features/TabList.java`, version `TabListMixin` |
| Hide pop-ups | Advancement, recipe and tutorial pop-ups hidden (each a switch, on); "now playing" and system messages can be hidden too (off). Feature `toasts`, off | `features/Toasts.java`, `ToastManagerMixin` |
| Clear glass | Glass and (option) the 16 stained glasses without streaks: the 1-pixel frame stays (option), the inside is empty, stained glass one even colour (its average). The game's textures changed into the effects pack (`aerion-effects-pack`, reloaded when the menus close). Feature `clearGlass`, off | `features/ClearGlass.java`, `features/Effects.java` |
| Hit sparks | Part of "Glint and particles" (`effects`): crit and sharpness sparks on every hit of a living thing (`options.crits`, `options.sharpness`) | `features/Effects.java`, `MultiPlayerGameModeMixin` |
| Particle editor | Every particle type with a slider 0–500 % (0 hides it, step 10, near 100 snaps to the game's amount), stored as `options.<particle id>` of feature `particles` (off). Groups: all, seen in the last minute, changed; a search over ids and names (the mod's own names for ~50 common ones). Fractions are kept per type, so 50 % is every other one. Bits of broken and hit blocks have no particle type: `aerion:block_break` (`ClientLevel.addDestroyBlockEffect`) and `aerion:block_hit` (26.3 `addBreakingParticles`, the sound stays; 1.21.11 `addBreakingBlockEffect`). Replaced the 1–5× hit spark multiplier (owner, 2026-12-09) | `features/ParticleEditor.java`, `ParticleEngineMixin` (`createParticle`), version `BlockParticlesMixin`, `AerionMenu.particlesBody` |
| Feature names (2026-12-09) | Names follow the terms players know from other clients (Lunar/Feather lists): e.g. Keystrokes, Armor status, Potion effects, Memory usage, Playtime, Day counter, Pack display, Reach display, Light level overlay, Time & weather changer, Saturation & food, TNT countdown, Chat macros, Auto reconnect, Background FPS limit. Polish names short and plain (Stan zbroi, Czas gry, Makra czatu…). The HUD module "Player list" became "Online players" so it no longer clashes with the Tab list feature. Ids in hud.json unchanged | `Lang.java`, `de_de.json`, launcher `i18n/en.ts`/`pl.ts` |
| Reset arrow on sliders (2026-12-09) | Every slider in the mod has a small "undo" arrow after its number (owner: "dodaj guzik powrotu do domyślnych przy każdym slajderze"): faint and inactive at the default, a click puts the default back. Defaults: options' `def`, module place/size from `HudConfig.DEFAULTS` (`defaultOf`), chat 50/100 %, sounds and particles 100 %, control panel fullbright 1500 %, brightness 50 %, FOV 70, volume 100 %, menu look blur 6 / dim 55. Verified on 26.3: held item, particle editor, control panel FOV | `AerionMenu.resetButton`/`slider`, `ControlPanel.slider`, `MenuStylePage.slider` |
| Motion blur | The world's picture mixed with the last mixed one (the game's post effects, a persistent target), strength 1–5 (`motion_blur_<n>.json`, mix 0.35–0.8); applied at the end of `renderLevel`, so the HUD stays sharp. Feature `motionBlur`, off | `features/MotionBlur.java`, `MotionBlurMixin`, `aerionpack/assets/aerion/post_effect/`, version `shaders/post/motion_blur.fsh` |
| Inventory search | A box above chests and the inventory (not creative): matches by name or item id (accents ignored, ł = l) light up, the rest is dimmed. Click it or Ctrl+F; Enter/Esc end typing, Delete or Ctrl+A clears; option to keep the text between screens. Version mixins turn keys into actions (26.3 numbers keys differently from 1.21.11) and on 26.3 switch the game's text input on (`Game.textInput`), else no characters arrive. Feature `invSearch`, on | `features/InvSearch.java`, version `InvSearchMixin` |
| Item tooltips | Durability as numbers (hidden when F3+H shows it already), a filled map's picture, a book's first lines and page count. Feature `tooltips`, on | `features/Tooltips.java`, `ItemStackMixin`, version `MapTooltip`/`TooltipComponentMixin` |
| Languages | English, Polish (in `Lang.java`), German (`assets/aerion/lang/de_de.json`, English where a text is missing) | `Lang.java` |
| Chat macros (until 2026-12-09 "Hotkeys") | Up to 20 commands or chat messages on keys or mouse buttons (side buttons too): sent at once or put into the chat to finish; one press = one message (held keys don't repeat), colour codes stripped, 256 characters max. Feature tile "Chat macros" / "Makra czatu" in Game features (its switch lives in commands.json, not hud.json); `<root>/aerion-mod/commands.json` (both game versions); caught in `KeyMapping.set`; variables {x} {y} {z} {player}; a hotkey can be limited to one server | `features/CommandKeys.java`, `mixin/KeyMappingCommandsMixin.java` |
| Keys | All in the game's controls and the launcher's key editor (names `key.aerion.*`) | `features/Features.java` |
| Cost meter | Time the mod spends per frame, by part; shown on the launcher's Performance page | `Cost.java`, status file `costMs`/`costParts` |
| Desktop windows (until 2026-12-09 "Windows in the world") | Comes from Aerion Screens (section 4). Aerion plugs in its settings (`hud.json` feature `mirrors`), its themed picker and typing page, and its cost meter | `mirror/ScreensBridge.java`, `MirrorsPage.java`, `TypePage.java`, menu section "Okna" in `AerionMenu.java` |

## 4. Aerion Screens

**What players get:** press **J** for the window picker; a chosen window hangs in front of you
(curved or flat). Look at it to click and scroll; **U** gives the window the keyboard (every key,
shortcuts and accented letters go straight to it; Esc or a click returns to the game); drag its bar or hold
**Y** to move; − and + resize; pin it to yourself; **K** arranges all around you, **R** hides them.
*Share* sends the picture (JPEG) and the sound to players nearby who have Aerion Screens; the
owner chooses who may watch (everyone or nicks). Others' windows can be switched off.

**Where it runs:** a world opened to LAN (the host relays by itself) or a server with the same jar.
Server settings: `config/aerion-screens.properties` (range 48, fps 5, kbps 6000, maxPanels 3,
maxFrameKb 500). Client settings on its own: `config/aerion-screens-client.json`; with Aerion they
live in `hud.json`. Saved windows: `aerion-mirrors.json` in the game folder (per world/server key).

| Part | Code |
|---|---|
| Messages (`Proto.VERSION = 1`, keep it: 1.3.0 players and servers speak it; new kinds are ignored by older players, e.g. `FOOD` = the player's saturation, sent by servers with `saturation=true`, read through `Screens.saturation`, API 2) | `screens/.../net/Proto.java`, `ScreenPayload.java`, `mixin/DiscardedPayloadMixin.java` |
| Relay (server and hosted worlds): limits, range, sound only to players within 26 blocks, nick lists | `screens/.../screens/Relay.java`, `Config.java`, `mixin/` |
| Windows and panels | `screens/.../client/Mirrors.java` |
| Window sources | `X11Source` (Linux X11/XWayland: clicks and the wheel as sent X events; GTK programs such as Firefox and GNOME's ignore those, so for them the wheel becomes arrow keys; typing hands the window the X keyboard focus and watches Esc in the keymap; single keys go through XTest), `Win32Source` (Windows: window messages), `PortalSource` + `assets/aerion_screens/portal-capture.py` (Wayland, view only, through xdg-desktop-portal; force on X11 with `AERION_PORTAL=1`) |
| Sound | `WindowAudio` (Linux: PipeWire `pw-record` of the window's program; Windows: `WinLoopback`, WASAPI process loopback), IMA ADPCM (`Adpcm`), playback panned and fading over 24 blocks with a 0.2 s store (`RemoteAudio`) |
| Sharing | `ScreenShare` |
| Hooks for other mods | `Screens` (API 1: settings, menus, cost), `ScreensClient` (keys, tick, `active()`, `openPicker()`) |
| Own menus (game look, both versions) | `client/ui/` (`PickerScreen`, `SettingsScreen`, `AllowScreen`, `TypeScreen`) |
| Texts without Fabric API | `client/Lang.java` + `mixin/LanguageMixin.java` (the game reads mods' language files only with Fabric API) |
| Per version | `screens_v*/.../Platform.java`, `RenderMixin`, `CrosshairMixin` |

**Compatibility rules (don't break):** one copy of the code at runtime. Aerion carries Screens
nested; a copy in `mods/` wins (even an older one), so Aerion checks `Screens.API` and never
hard-depends. Screens `breaks` Aerion < 1.2.0, which had the same classes built in (Fabric then
shows a clear message instead of a crash). Key names, `aerion-mirrors.json` and the protocol stay
as they are.

## 5. Releasing

- **Launcher:** bump versions (package.json, tauri.conf.json, Cargo.toml), add a `changelog.ts`
  entry, all checks green, push `main`, tag `v<version>`; `release.yml` builds a draft (check both
  platforms, the client-ID steps, one draft, `latest.json`, AerionSetup.exe), attach
  `release/screens/*.jar`, set the bilingual body, publish.
- **Mod only:** raise `version=` in `mod/gradle.properties`, push, tag `mod-v<version>`;
  `release-mod.yml` signs and publishes and commits `data/mod-latest.json` to `main` (pull before
  verifying with `AERION_VERIFY_JARS=<jars> cargo test -p launcher-core published_manifest -- --ignored`).
  Attach `release/screens/*.jar`.
- **Modrinth (Aerion Screens):** project `XFYfzVcR`, one version per game version
  (`1.2.0+26.3`, `1.2.0+1.21.11`), environment "client, optional on server", disclosures: AI-generated
  content and external system interactions. Uploaded by hand through the API for now.
- **Site:** `site/` deploys from `main` (Pages) on every push.

## 6. Verified, and not yet

Checked on Linux in a private test setup (Xvfb, local servers, two clients): everything in
sections 3 and 4, both game versions, Aerion ↔ standalone Screens both ways, both installed
together, 1.3.0 mod ↔ new Screens, dedicated servers 26.3 and 1.21.11 with only the Screens jar,
the Wayland path with a stand-in PipeWire stream.

Not verified yet:
- anything about windows on real Windows (capture, clicks, icons, WASAPI sound);
- the real Wayland dialog (the owner's GNOME on X11 has the portal too; try with `AERION_PORTAL=1`);
- clicks into GTK programs (Firefox, GNOME apps): they ignore sent pointer events and the game holds the real pointer, so clicks there may not work; the wheel there moves like the arrow keys (scrolls once the caret reaches the edge in text editors);
- typing on Windows: keys still go as window messages one by one (no keyboard hand-over yet);
- the Realms news icon hidden with the Realms button (the icon needs a Realms login to show at all);
- the Tab list theming in multiplayer;
- quick moving with Mouse Tweaks installed (it switches itself off then) and in modded containers.
- the mod features of 2026-12-08 (released in launcher 1.5.0 + mod 1.6.0): verified on 26.3 (screenshot buttons and the clipboard with xclip, delete, inventory search in chests and the inventory, map/book/durability tooltips, held item size and place, sword blocking, no dip, restart and come back) and partly on 1.21.11 (screenshot buttons, search, durability and book tooltips, held item size). Not seen yet: instant sneak (both versions); sword blocking and the map picture on 1.21.11 (holding the use button does nothing in the 1.21.11 test world even with the previous mod, so shields and maps can't be used there); clipboard copy on Windows and Wayland; the restart button on 1.21.11 and on a server.
- the mod features of 2026-12-09 (title/action bar, item physics, name tags, Tab ping, hidden pop-ups, clear glass, hit sparks, motion blur, particle editor; not released yet): verified on 26.3 and 1.21.11 in singleplayer (the Tab list on 1.21.11 with a list objective, as the game shows no list alone). Not yet: the Tab list and name tags on a real server, motion blur at a high frame rate (the test setup draws 7–10 FPS), resource packs that change glass.

## 7. Change history in short

| Version | Main changes |
|---|---|
| 0.1–0.3 | Engine, instances, loaders, mod browser, themes; the Aerion mod with HUD and client features |
| 1.0.x | Microsoft sign-in, new mod menu, title screen, friends, gallery, performance summary, HUD profiles, map, Windows installer (AerionSetup), themed inventories, lite mode |
| 1.1.x | "Sky island" redesign, new logo, performance pack in one click, per-instance island |
| 1.2.0 | Hotbar menu (default), look step on first start, Blocks cards, minimap/map upgrade, new modules, AppleSkin-like food |
| 1.3.0 | Instance codes, Tune automatically, mod cost meter, skin editor, theme codes, German (beta); in the mod: windows in the world with sharing and sound, streamer mode, quick wheel, shulker preview, map memory, waypoints from chat, Look panel, settings search, glint colour |
| mod 1.2.0 | Aerion Screens as its own mod (jar-in-jar in Aerion, standalone on Modrinth, game-look menus), Wayland windows (view only), relay fixes (far windows, sound range), smoother others' sound, nick warning on offline servers |
| 1.4.0 (mod 1.3.0) | Mod: feature tiles wrap long names, quick moving, German, live saturation on servers (Aerion Screens API 2, 1.3.0), commands on keys, fewer allocations while drawing (mixin `@ModifyArg`, glyph table) |
| 1.4.1 (mod 1.3.2) | Security review: Aerion archives and settings files no longer bring a wrapper, environment, Java/game arguments, another game folder or auto-join (code could run on the next launch); game/loader versions checked before they name folders; modpack files with programs in overrides are shown and asked about; shared logs hide chat and the server address; instance exports leave waypoints, map memory, saved windows out; window sharing is never saved and stops when the window closes (another window of the same program can't take its place); others' window pictures capped at Full HD; a second Log4Shell guard (`-Dlog4j2.formatMsgNoLookups=true`); waypoint "[+]" names capped |
| 1.4.2 (mod 1.4.0) | Mod: Fewer FPS in the background (FramerateLimitTracker cap when the window is not active: 30, minimized 5; not while typing into a window in the world); Hotkeys: {x} {y} {z} and {player}/{gracz} (crosshair player), "Only on <server>" per hotkey, F3 combinations no longer reported as clashes; quick moving also steps aside for Item Scroller, Inventory Profiles Next and Mouse Wheelie |
| 1.4.3 (mod 1.5.0) | Mod: Reconnect (button on the disconnect screen, optional countdown, at most 3 tries by itself; `features/Reconnect.java`, `mixin/DisconnectedScreenMixin.java`); chat marks the player's name and chosen words (gold bar, optional sound) and hides messages with chosen words (`ChatTweaks`, version `ChatComponentMixin`); new menu layout (live previews, settings beside the list, start page); control panel on a held Right Shift; live menu layout ("Na żywo": a panel at the edge over the live HUD, default) |
| 1.4.4 | Horizon's GitHub project disappeared (404 since about 2026-11-25): starting says so (`HorizonFailure::Gone`, `errors.horizon.gone`) and the new-instance dialog greys Horizon out while `horizon_available` sees the 404; it comes back by itself if the release list returns at the same address |

Full per-release notes: `src/lib/changelog.ts` (shown in the launcher's "What's new").

## 8. The master plan (2026-11-19) against the code

The owner's development plan ("Aerion Master Plan Rozwoju") was written from the public docs, not
the code. Where each part stands, checked 2026-11-21:

| Plan section | State | Notes |
|---|---|---|
| 2. Inventory | Done | This file, `FILES.md`, `DECISIONS.md`, `STATUS.md`. Not yet: a list of user data files and their formats. |
| 3.2 Error model | Done | `ErrorInfo.code` from Rust, mapped to `errors.<code>` in the UI; no error-text parsing in Svelte. |
| 3.3 Cancellation | Mostly done | Downloads: cancellation token, `.part` resume, hash check, mirror fallback, all tested (`net/download.rs`). Not checked: a cancelled install leaving a half-made instance. |
| 3.5 Launching | Done | Arguments are arrays, never shell strings; logs in a bounded ring buffer; token masked. |
| 4.1–4.2 IPC, capabilities | Done | Minimal capabilities (`capabilities/default.json`); no shell or file-system plugin; devtools only in debug builds. |
| 4.3 CSP | Done | Strict; `style-src 'unsafe-inline'` stays (Svelte styles). |
| 4.4 Own protocols | Done | `localimg`, `themeasset` accept only checked names; Windows drive letters blocked in instance ids (2026-11-21). |
| 4.5 Image proxy | Done 2026-11-21 | Public addresses only after DNS (names and redirects to the local network refused), 5 redirects, size counted while reading. |
| 5. Auth, tokens | Done | PKCE/device code; tokens only in the OS keyring; masked in logs. |
| 6. Updater | Done | Tauri updater (minisign signature, newer versions only); mod jars signed and verified; key never in the repo. Not done: key rotation plan, rollback. |
| 7. Archives, modpacks | Done 2026-11-21 | `safe_join` everywhere (zip-slip tested); 64 MiB per in-memory entry, 200 000 files and 16 GiB per extraction. |
| 8. Fabric client | Partly | Two versions tested in game; Windows and Wayland dialog not (section 6). |
| 9. Svelte, UX | Partly | Virtualised console, themes, lite mode; no full keyboard/a11y audit. |
| 10. Performance | Partly | `scripts/perf-linux.sh`, in-game cost meter, release-to-release comparison (`claude-harness/perf`). No long-run or 100-instance tests. |
| 11. Config, migrations | Partly | Atomic writes (synced to disk), damaged files kept as `.broken` (settings, HUD, accounts), new fields get defaults. No `schemaVersion` yet: needed only before the first breaking format change. |
| 12–14. Plugins, Studio, Hub | Not planned now | Studio exists in part (theme and HUD editors, theme codes, gallery). Plugins and a Hub need a server and moderation; Fabric plugins can't be sandboxed. |
| 15. CI | Done | fmt, clippy, tests, svelte-check, ESLint/Prettier, vitest; release workflows check the client ID and signatures. Not yet: `cargo audit`/`cargo deny`. |
