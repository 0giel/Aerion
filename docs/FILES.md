# Project files

What lives where. Architecture and conventions: [../CONTRIBUTING.md](../CONTRIBUTING.md); how to add a module, feature, setting or page: [DEVELOPING.md](DEVELOPING.md).

## Top level

| Path | What it is |
|---|---|
| `crates/launcher-core/` | The engine, no Tauri dependency |
| `src-tauri/` | Thin desktop layer: commands, tasks, window |
| `src/` | The interface (Svelte 5) |
| `mod/` | The Aerion mod for Fabric (Java) |
| `server/` | The Aerion server (sign-in now; badges, friends, chat later): a crate of its own, see `server/README.md` |
| `scripts/` | Builds and releases |
| `docs/` | Documentation |
| `release/` | Output of `release.sh` (not committed) |
| `target/`, `node_modules/` | Build output and packages (not committed) |

## `crates/launcher-core/src`

| Path | What it does |
|---|---|
| `net/` | HTTP client, disk cache with ETag, resumable verified downloads; `together.rs`: files that only work together (a mod and its libraries) move into place once all have arrived |
| `mojang/` | Version manifest and JSON, rules, libraries, assets, arguments |
| `java/` | Finding and downloading Java, JVM presets, flag checks |
| `game/` | Install, launch, log parsing, crash analysis, log sharing; `linux_tools.rs`: GameMode, MangoHud and the stronger graphics card on Linux |
| `auth/` | Microsoft → Xbox → XSTS → Minecraft sign-in |
| `accounts.rs` | Accounts; tokens only in the OS keyring |
| `instances/` | Instances, launch planning, worlds and backups, screenshots, schematics |
| `places.rs` | The worlds and servers played last in every instance, and the view that stands for each (Start and Instances) |
| `loaders/` | Fabric, Quilt, Forge, NeoForge |
| `mods/` | Modrinth, CurseForge, resolver, health check, replacements |
| `modpacks/` | mrpack, CurseForge zip, native archive |
| `aerion_mod.rs`, `aerion_mod/hud.rs` | Installing the mod's jars; `theme.json` and `hud.json` |
| `skins.rs`, `outfits.rs` | The skin library and Mojang's calls for skins and capes; skins and capes saved together |
| `importers.rs` | Importing from other launchers |
| `perf.rs` | Measurements for the Performance page |
| `settings.rs`, `paths.rs`, `error.rs`, `engine.rs` | Settings, data folders, errors, shared setup |

## `src-tauri`

| Path | What it does |
|---|---|
| `src/commands/*.rs` | Commands the interface calls, by area |
| `src/tasks.rs` | Background tasks and their progress |
| `src/quit.rs` | Closing the launcher: asks while something runs, puts a downloaded update in place |
| `src/games.rs` | Running games: supervision, logs, crash analysis |
| `src/protocols.rs` | `img://` image proxy, `localimg://` (pictures of instances, worlds and servers) and `themeasset://` |
| `src/pictures.rs`, `src/panorama.rs` | Copies of those pictures at the size the page shows, kept in the image cache; a wide view made of three sides of a panorama |
| `src/themes.rs` | User theme files and their watcher |
| `src/content_watch.rs` | Background mod update checks |
| `src/platform.rs` | Per-system workarounds |
| `src/state.rs` | Shared state; embeds the mod's jars |
| `resources/aerion-ui-<mc>.jar` | Built mod, embedded in the launcher (commit it) |
| `tauri.conf.json` | Window, version, updater |

## `src`

| Path | What it does |
|---|---|
| `App.svelte`, `app.css` | Shell and shared styles |
| `pages.css` | What all pages share: width and margins (`--page-w`), the title, headers, the list-beside-a-panel page, sheets |
| `lib/bindings.ts` | Generated from Rust; don't edit by hand |
| `lib/api.ts` | Type aliases and small helpers over the bindings |
| `lib/changelog.ts` | "What's new" entries |
| `lib/i18n/` | `en.ts`, `pl.ts`, `de.ts` |
| `lib/theme/` | Theme engine, in-game theme export |
| `lib/stores/` | Global state, router, toasts, dashboards |
| `lib/components/` | Shared components |
| `lib/pages/` | Pages; `instance/` and `mods/` hold their parts |
| `lib/pages/Home.svelte` | The Start page: only picks one of its looks |
| `lib/pages/home/ViewStart.svelte`, `NamesStart.svelte`, `IslandStart.svelte` | The three looks; their other parts (`WorldFrame`, `Backdrop`, `GoButton`, `InstanceCards`, `TargetName`, …) are beside them |
| `lib/pages/home/FriendsCorner.svelte` | Friends in the corner of Start: faces, who hosts a world, Join |
| `lib/stores/people.svelte.ts` | Friends as every page shows them: the local list merged with the chat's, faces, who hosts right now |
| `lib/pages/home/start.svelte.ts`, `targets.ts` | What Start can start (places, instances), what is chosen and its picture |
| `lib/stores/places.svelte.ts`, `lib/places.ts` | The places played last, kept for every page that shows them; which picture an instance or a place gets |
| `lib/stores/windowFill.svelte.ts` | How big a picture that fills the window has to be, for the copy the launcher makes of it |
| `lib/components/PictureCard.svelte`, `CardShelf.svelte`, `FadePicture.svelte` | The picture card with Play on it; a row of cards that goes on past its edge (wheel, arrows); a picture that fades over to the next one |
| `lib/pages/Instances.svelte` | The Instances page: what is chosen; its parts are in `instances/` |
| `lib/pages/instances/InstanceTools.svelte`, `InstanceCovers.svelte`, `Cover.svelte`, `covers.ts` | Search, order, grid and groups beside the title; the shelf of covers; one cover; their size and what is written on them |
| `lib/pages/instances/InstanceDetails.svelte`, `InstanceActions.svelte` | The chosen instance under the covers: name, numbers; its buttons |
| `lib/pages/instances/rename.ts` | Asking for an instance's new name (the menu and the pencil beside the name) |
| `lib/pages/instances/LatelyPlaces.svelte`, `lately.ts` | Its last worlds and servers, started with a click; what is read about it |
| `lib/pages/Mods.svelte`, `lib/pages/mods/` | The Mods page: `ModFilters`, `ModSearch`, `ModRows`, `ModPreview`; what is looked for in `catalog.svelte.ts`, installing in `installs.svelte.ts`, descriptions already fetched in `details.ts`; `ProjectView` is everything about one project, over the page: `ProjectPoster`, `ProjectFacts`, `ProjectGallery`, `ProjectVersions` |
| `lib/pages/Skins.svelte`, `lib/pages/skins/` | The Skins page: `Poster`, `OutfitList`, `SkinList`, `CapePicker`; data and actions in `wardrobe.svelte.ts`, a skin's colour and recognising it in `look.ts`, the size of the poster's name in `nameSize.ts` |
| `lib/pages/Friends.svelte`, `lib/pages/friends/` | The Friends page: `FriendStage` with one `Standing` per person (who and where: `stage.ts`), `FriendTiles`, `JoinNow`, `FriendActions`, and beside the stage `ChatTalk` or `NoTalk`; what is said about a person in `about.ts`, the list on this computer in `local.ts`, the chat's side in `ties.ts` |
| `lib/components/Figure.svelte` | A player like on a game's cover, on Start and on the Friends page's stage |
| `lib/drift.ts` | A background that drifts against the mouse (`drift`) |
| `lib/stores/painting.svelte.ts` | Whether a moving background is too much for this computer |
| `lib/gaze.ts` | Where the player model looks when it follows the cursor: how far the head and the shoulders turn |
| `lib/motion.ts` | How things come in (`enter`), go (`leave`, `fadeAway`) and move in a list: one place for the speed and the order. Menus come in with the class `opens`, pages with `page-in` (both in `app.css`) |
| `lib/toBody.ts` | `use:toBody`: puts a window or a menu over everything, and lets it fade away when it closes |
| `lib/components/chosenButton.svelte.ts` | Where the chosen button is, for a highlight that slides (`Nav`, `NavClean`, `TabBar`) |
| `lib/components/MoreMenu.svelte` | The one "…" menu: a list of items, or anything drawn with its `item` |
| `lib/pages/instances/InstanceMenu.svelte`, `ImportMenu.svelte`, `order.ts` | The right-click / "⋯" menu, the Import menu, order, groups and search |
| `lib/pages/InstanceDetail.svelte`, `lib/pages/instance/` | The page of one instance: `InstancePoster` (picture, name, Play), `InstanceTabs`, and a file for each tab. The Content tab: `ContentTab`, its rows `ContentRow`, `Notice`, `ModIssues`; data and actions in `content.svelte.ts` . Worlds: `WorldsTab`, `WorldRow`, `CopyList`; data and actions in `worlds.svelte.ts`. Every row is a `RowCard`; the frame of a tab (`.tab-top`, `.tab-scroll`, `.row-grid`) is in `pages.css` |
| `lib/components/LogPanel.svelte` | A game's lines with a search and levels: the Console page and the Logs tab |
| `lib/components/BigName.svelte`, `lib/nameSize.ts` | A name in the biggest letters that fit (the posters of Skins and of an instance) |
| `lib/components/PageHost.svelte` | Loads the open page; says so and offers a retry when it breaks |
| `lib/quitQuestion.ts` | "Close the launcher?" while something still runs |
| `lib/aerionMod.ts` | Which game versions the Aerion mod runs on, as the UI says it |
| `lib/pages/HudEditor.svelte` | HUD and game features page: its tabs, and how wide the game's screen, the list and the settings are |
| `lib/hud/hud.svelte.ts` | What the HUD page edits: `hud.json` loaded, changed, undone and saved, profiles and ready layouts |
| `lib/hud/GameScreen.svelte`, `drag.ts`, `place.ts`, `look.ts`, `ModuleSample.svelte`, `sampleMap.ts` | The game's screen on the HUD page: dragging and snapping, columns, how a module looks there |
| `lib/hud/QuickBar.svelte`, `PlaceGrid.svelte`, `ModuleList.svelte`, `ModuleSettings.svelte`, `LookPanel.svelte`, `Profiles.svelte` | The parts around it: the bar under it, the list, one module's settings, the shared look, the profiles |
| `lib/hud/FeatureList.svelte`, `FeatureRow.svelte`, `features.ts` | The Features tab and the groups of the game features |
| `lib/hud/fields/` | One setting as a row: switch, number, choice, colour, and a part that folds |
| `lib/hud/modules.ts`, `looks.ts`, `StyleFields.svelte` | HUD module data (groups, fields, samples, presets), ready looks and the style editor |
| `lib/pages/Settings.svelte` | Settings page: the list of sections, the open one, the search results and the live preview |
| `lib/pages/settings/` | One file per Settings section (General, Appearance, Java, Game, Mods, Data, Advanced, About) and `save.ts`; `ComputerCard.svelte` is the "Your computer" card under About, `LinuxLaunch.svelte` the Linux extras under Game. Shared parts: `sections.ts` (the list), `SectionList` (left side, with what is set now), `SetPage` / `SetGroup` / `SetRow` / `SetSwitch` / `SetChoice` (a section, a group, one setting and its two usual kinds), `search.ts`, `AppearancePreview` + `LayoutPreview` (the live preview) |
| `lib/pages/ThemeEditor.svelte`, `lib/pages/theme/` | The theme editor: `draft.svelte.ts` (the theme being edited: save, undo, export, code, delete), `ColorBars` (the colours), `ThemeOptions` (the tabs under them), `ThemePreview` (the small launcher); the picker is `lib/components/ColorPicker.svelte`, its sums `lib/theme/color.ts` |
| `lib/pages/Stats.svelte`, `lib/pages/stats/` | Statistics: `rankings.ts` (what the podium can rank: a new ranking is one entry there), `Podium`, `RankList` (from the fourth place), `PlayChart` and its `Columns`, `Records`, `Numbers`; `Badges` is hidden for now |
| `lib/pages/Accounts.svelte`, `lib/pages/accounts/` | The Accounts page: `AccountPlace` (one account as its player), `AddPlace` (one more account), `signing.svelte.ts` (signing in with Microsoft, in the browser or with a code), `BadgePick`, `ServerData` (delete my data), `ClientId` (builds without Aerion's application ID) |
| `lib/pages/Performance.svelte`, `lib/pages/perf/` | The Performance page: `live.svelte.ts` (measures every second), `verdict.ts` (what is said about a game), `fixes.svelte.ts` (what the launcher can do about a hint, described once), `rows.ts` and `Advice` (the rows of advice), `Diagnosis` with `GameBars`, `LiveGame` (the gauge), `Computer`, `GameNumbers`, `format.ts` |
| `lib/pages/Cloud.svelte`, `lib/pages/cloud/` | The Cloud page: `worlds.svelte.ts` (which worlds, what can be done), `WorldList`, `DriveCard` (account, room, options), `WorldStage` with `TimeLine` (`timeline.ts`: where the dots stand), `Connect` (before there is a connection), `words.ts` (the look of a state); one copy back or deleted: `lib/cloudCopy.ts` |
| `lib/pages/Screenshots.svelte`, `lib/pages/shots/` | Screenshots: `actions.ts` (copy, save, delete, as the instance's picture), `ShotCard`, `ShotViewer` (both also in an instance's tab), `PickBar` (for the marked ones) |
| `lib/dashboard/` | Experimental widgets |

## `mod`

| Path | What it does |
|---|---|
| `common/.../hud/Hud.java` | HUD engine: shared types, helpers, placing and drawing modules |
| `common/.../hud/Modules.java` | Every HUD module and game feature described once: id, group, defaults, options (the menu, keys and defaults read it) |
| `common/.../hud/RegistryDump.java` | With `AERION_DUMP_REGISTRY=<file>`: writes the registry and what a module/feature is missing (texts, drawing, icon) |
| `common/.../hud/HudModules.java` | The drawing of each HUD module; the text modules (FPS, ping, coordinates…) |
| `common/.../hud/Armor.java`, `Effects.java`, `Counter.java`, `Cooldowns.java`, `Keystrokes.java`, `BlockInfo.java`, `FpsGraph.java`, `PlayerList.java`, `Minimap.java` | The bigger HUD modules, one per file |
| `common/.../hud/HudSets.java`, `SetsCard.java` | The ready HUD layouts (PvP, Survival…), described once; their tiles on the profiles page |
| `common/.../hud/HudEditor.java` | Layout screen (Right Shift) |
| `common/.../hud/EditorTour.java` | The four-step tour the first time the layout screen opens |
| `common/.../hud/AerionMenu.java` | Mods menu: opening, input, the window. Under it, each extending the one before: `MenuData` (sizes, options), `MenuBase` (state, helpers), `MenuControls` (rows, switches, sliders, tiles), `MenuNav` (start page, sidebar, search), `MenuLayouts` (cards and live layouts), `MenuIslands` (the islands layout) |
| `common/.../title/TitleMenu.java` | Title screen layouts: finds the game's buttons, moves them, adds what was played last |
| `common/.../title/CardsLayout.java`, `CenterLayout.java` | The two layouts: where everything stands |
| `common/.../title/TitleParts.java` | How the cards, "Continue" and the buttons with icons are drawn |
| `common/.../title/LastSeen.java`, `CardPictures.java` | Pictures of worlds and servers taken at the pause menu, and made into cards; `Shrink.java` makes big pictures small, `Jpeg.java` saves them |
| `common/.../title/RecentPlay.java` | Worlds and servers played last, and going back to one |
| `common/.../title/TitleHead.java` | Where the logo and splash go when not in the middle |
| `common/.../hud/MenuColors.java` | The Aerion menu's colours in the picked look, also for what is drawn outside the menu |
| `common/.../hud/Option.java` | One setting of a module or feature: its kind, the part it is in and the settings it depends on |
| `common/.../hud/FeaturePreview.java` | The pictures above some game features' settings |
| `common/.../hud/IslandSide.java` | Which edge of the screen the islands layout stands at, and the change between them |
| `common/.../hud/Place.java` | The places of the islands layout's menu: which sections each one holds as tabs |
| `common/.../hud/*Tab.java` | One page of the mods menu each (`SoundsTab`, `KeysTab`, `ModuleTab` = one module's settings…), drawing with the menu's controls through `m` |
| `common/.../hud/HudConfig.java` | `hud.json` and defaults (keep in step with `aerion_mod/hud.rs`) |
| `common/.../hud/Minimap.java`, `Compass.java`, `Cps.java` | Parts of modules |
| `common/.../features/` | Zoom, freelook, hitboxes, sounds, overlays, crosshair, light numbers, block outline, chat, time and weather, hit colour, screen background, waypoints |
| `common/.../Draw.java`, `Txt.java`, `Icons.java`, `Colors.java`, `Chroma.java` | Drawing, smooth text, icons, colours |
| `common/.../Theme.java`, `Logo.java`, `Particles.java`, `Lang.java` | Theme, logo, particles, the mod's texts |
| `common/.../mixin/` | Hooks shared by all game versions |
| `common/.../mirror/ScreensBridge.java`, `MirrorsPage.java`, `TypePage.java` | Aerion's settings, menus and cost meter for Aerion Screens |
| `screens/.../net/Proto.java`, `screens/.../screens/Relay.java` | Aerion Screens: the messages of shared windows and the relay that passes them on (servers and hosted worlds) |
| `screens/.../screens/client/` | Aerion Screens in the game: windows (`Mirrors`, `X11Source`, `Win32Source`, `PortalSource`), sharing and sound, its own menus (`ui/`), keys and settings (`config/aerion-screens-client.json`) |
| `screens/.../client/WorldKey.java`, `WorldFile.java`, `JsonFile.java` | Which world the player is in; a file with a list for each world; safe writing of small files |
| `screens_v26_4/`, `screens_v26_3/`, `screens_v1_21_11/` | What differs per game version in Aerion Screens |
| `v26_4/`, `v26_3/`, `v1_21_11/` | What differs per version: `platform/` and `mixin/version/` |
| `v26_shared/`, `screens_v26_shared/` | Version code that is the same for 26.3 and 26.4, compiled into both |
| `common/src/test/` | Mod tests without the game (JUnit), run by the mod build |
| `common/src/main/resources/assets/aerion/` | Generated font and icon images, logo |

## `site` (the web page)

Plain files without a build step; `.github/workflows/pages.yml` publishes them from `main`.

| File | What it is |
|---|---|
| `index.html` | The page and its Polish texts (`data-i18n` keys), the icon sprite |
| `style.css` | Colours (five, the rest is mixed from them), header, buttons, footer; shared by every page |
| `home.css` | Everything only the home page has |
| `js/texts.en.js` | English texts by the same keys |
| `js/page.js` | Loaded first: language, tabs and the tour, pictures by language, `window.Aerion` for the other files |
| `js/downloads.js` | The newest release from GitHub, the button for the visitor's system |
| `js/hero.js` | The sky by day and by night |
| `js/hud-demo.js` | The HUD to try; which module shows in which situation is `data-in` in `index.html` |
| `js/themes.js` | A theme repaints the page; the gallery and its codes |
| `js/worlds.js` | The example of the cloud next to a world |
| `assets/shots/<name>-<pl\|en>.webp` | Pictures of the launcher and the game, 1280×800 |

## `scripts`

| File | What it does |
|---|---|
| `env.sh` | Build environment on this machine |
| `release.sh` | Signed installers and `latest.json` in `release/v<version>/` |
| `export-dev.sh` | Portable developer builds for the owner's tests; never publish |
| `build-mod.sh` | Builds the mod and copies the jars to `src-tauri/resources/` |
| `build-mod-assets.py` | Regenerates the mod's font and icon images |
| `windows-cross.sh` | Windows build on Linux |
| `linux-devroot.sh`, `perf-linux.sh` | Rootless headers; performance measurement |

## `docs`

| File | What it covers |
|---|---|
| `PLAN.md` | Milestones and next steps |
| `STATUS.md` | What was checked, newest first |
| `DECISIONS.md` | Why things are the way they are |
| `AZURE_SETUP.md` | Azure app and sign-in errors |
| `MOJANG_REVIEW.md` | What to do depending on Mojang's answer |
| `THEMING.md` | Theme format |
| `PERFORMANCE.md` | Measurements |
| `FILES.md` | This file |

## Outside the repository

| Path | What it is |
|---|---|
| `~/.config/aerion-signing/updater.key` | Updater signing key; never share it, keep a backup |
| `~/.config/aerion-signing/msa-client-id` | Azure client ID for builds |
| `~/.local/share/aerion` | Data of the installed launcher |

Data folders at run time: `aerion-mod/hud.json`, `aerion-mod/theme.json`; per game folder:
`aerion-waypoints.json`, `aerion-toggles`, and key bindings in `options.txt`.
