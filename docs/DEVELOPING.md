# Adding things to Aerion

Short recipes for the changes made most often: the exact files to touch, and the check that tells
you when a step was forgotten. For the overall layout see `CONTRIBUTING.md` (Architecture) and
`docs/FILES.md`; for what exists already, `docs/FEATURES.md`.

## Before you push

```sh
. scripts/env.sh
cargo fmt --all --check && cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
pnpm check && pnpm lint && pnpm test
scripts/build-mod.sh            # builds the mod for every game version, copies the jars
(cd server && cargo fmt --check && cargo clippy --all-targets -- -D warnings && cargo test)
```

`docs/FEATURES.md` gets a row (or an updated row) for every feature that changes.

## A HUD module (in the game's HUD tab)

Every module is described once, in `mod/common/src/main/java/pl/aerion/mod/hud/Modules.java`: id,
group, on/off and place until the launcher writes a hud.json, and its options. The menu's groups,
the key list, the defaults and the options page all read from there.

**Mod**

1. `hud/Modules.java`: one `hud("id", "group", on, x, y, options…)` line in its group
   (`x`/`y` are per-mille of the free space; options use `Option.toggle/select/number/colour/format`).
   More than about eight options: split them with `parts(part(null, …), part("look", …))`, the
   heading being `aerion.part.<name>`. One that only means something with another set gets
   `.when("other")`, `.when("other", "value")` or `.unless(…)`, and stands after it.
2. `hud/HudModules.java`: its drawing, `MODULES.put("id", …)`. Text modules extend `Lines`; bigger
   ones get a file of their own (see `Armor`, `Minimap`).
3. `Lang.java`: `aerion.module.<id>`, `aerion.desc.<id>`, `key.aerion.module.<id>` and an
   `aerion.opt.<id>.<option>` per option (English, Polish); German in
   `resources/assets/aerion/lang/de_de.json`.
4. Its icon: an SVG path in `scripts/build-mod-assets.py`, then run the script (writes `icons.png`
   and `icons.txt`).

**Launcher**

5. `crates/launcher-core/src/aerion_mod/hud.rs`: the same `("id", on, x, y)` in `MODULES`.
6. `src/lib/hud/modules.ts`: the id in `MODULE_IDS`, its options in `FIELDS` and its preview text.
7. `src/lib/i18n/{en,pl,de}.ts`: its name under `hudEditor.modules`, option labels under
   `hudEditor.options`.

**Checks that catch a forgotten step**

- `cargo test -p launcher-core same_modules_as_the_mod` and `pnpm test` (`modules.test.ts`) fail
  when the launcher's list and `Modules.java` differ.
- In the game: start the launcher with `AERION_DUMP_REGISTRY=/tmp/registry.json`, open a world,
  and read `problems` in that file: missing texts, a missing drawing, a missing icon. The same file
  holds every id, group, option and default, so two builds can be compared after a refactor.

## A game feature (in the game's Game tab)

1. `hud/Modules.java`: one `feature("id", "group", ON | OFF | "{enabled:false,extra:1}", options…)`
   line in its group.
2. Its code, usually in `features/` or a mixin. A mixin that should not load while the feature is
   off goes into `MixinGate.java` (it loads before the game, so it keeps its own list of features
   that are on by default; keep that in step with `Modules.java`).
3. A key, if it has one: `Features.keys()` (and `Features.key(id)`), text `key.aerion.<id>`.
4. `Lang.java`: `aerion.feature.<id>`, `aerion.desc.<id>`, option texts; German in `de_de.json`;
   an icon in `scripts/build-mod-assets.py`.
5. Launcher: a field in `HudFeatures` (`aerion_mod/hud.rs`), or the launcher drops the feature from
   hud.json when it saves. If the launcher shows it too: `src/lib/hud/FeaturePanel.svelte` and its
   texts under `hudEditor.features`. Run `cargo test -p launcher-core export_bindings -- --ignored`
   after changing `hud.rs`.

**Checks:** `cargo test -p launcher-core knows_every_feature_of_the_mod` fails when `HudFeatures`
has no field for a feature; the registry dump's `problems` lists missing texts and icons.

## A page of the in-game menu

1. A class `<Name>Tab implements MenuPage` in `mod/common/.../hud/`, copied from a small one
   (`GameTab`): it gets the menu as `m` and draws with its controls (`m.beginCard(…)`, `m.toggle(…)`, `m.option(…)`,
   `m.y += ROW`, `m.endCard()`). State the page keeps while the menu is open is a field of the
   class; state kept between openings is `static`.
2. A value in `MenuBase.Section`, and in `MenuBase` one of the page next to the others
   (`final <Name>Tab <name>Tab = new <Name>Tab((AerionMenu) this);`) and its line in `pages`
   (`Map.entry(Section.<NAME>, <name>Tab)`). Both the full window and the side panel then draw
   it.
3. Its place: `navKey` (`MenuBase`), a sidebar row (`rows.add` in `MenuNav`), the cards' tabs and
   the live panel's Tools list (`MenuLayouts`), a place in `Place.ALL` (`PlaceTest` fails without
   it); `aerion.nav.<key>` and `aerion.hint.<key>` in
   `Lang.java` + `de_de.json`; an icon.

## A launcher setting

**An on/off or a value at the top of the settings** (`Settings` in
`crates/launcher-core/src/settings.rs`):

1. The field with its default in `settings.rs` (serde names are saved in settings.json: never rename
   one).
2. `cargo test -p launcher-core export_bindings -- --ignored` (regenerates `src/lib/bindings.ts`).
3. A row on its page in `src/lib/pages/settings/*Section.svelte`, e.g.
   `<SetSwitch icon=… label=… checked={s.key} {...dflt("key")} onchange={(v) => save({ key: v })} />`
   (`SetChoice` for a few values, `SetRow` for any other control), inside a `SetGroup`.
   `dflt` gives the reset-to-default button from the launcher's own defaults.
4. Texts in `src/lib/i18n/{en,pl,de}.ts` (TypeScript fails when `pl`/`de` miss a key of `en`).

**A look or menu choice** (`LayoutPrefs`, saved under `settings.layout`):

1. The field in `LayoutPrefs` (`settings.rs`) and bindings as above.
2. One line in `CHOICES` (or `FLAGS` for on/off) in `src/lib/stores/layout.svelte.ts`, plus a
   getter if pages read it by name.
3. `{@render choice("key", icon, label, hint, items)}` in `AppearanceSection.svelte`: value, saving and
   the reset button come from the key.
4. Texts in the i18n files.

The settings search finds a new row by itself (`SetRow` is marked `data-search-row`; mark anything else
that should be found, such as a button beside a heading). A new section: see `settings/sections.ts`.

## A launcher command (Rust called from the interface)

1. A function in `src-tauri/src/commands/<area>.rs` with `#[tauri::command]` and
   `#[specta::specta]`; the work itself belongs in `crates/launcher-core` (no Tauri there).
2. Its name in `collect_commands![…]` in `src-tauri/src/lib.rs`.
3. `cargo test -p aerion export_bindings -- --ignored`: `commands.<name>` and its types appear in
   `src/lib/bindings.ts`; call it from a store or page.
4. A new error code (`Error` in `crates/launcher-core/src/error.rs`) needs `errors.<code>` in the
   i18n files; `dictionaries.test.ts` fails without it.

## A launcher page

1. The page id in `Page` (`src/lib/stores/router.svelte.ts`) and its lazy import in the `pages`
   map in `src/App.svelte`.
2. `src/lib/pages/<Name>.svelte`.
3. If it belongs in the menu: a line in `NAV` (`src/lib/stores/layout.svelte.ts`) with its icon
   and `nav.<id>` text. Both menus (`Nav.svelte`, `NavClean.svelte`) read that list; what they share
   (current page, springs, the sliding highlight) is in `components/navShared.svelte.ts`.
4. Texts in the i18n files; new UI follows the theme's CSS variables (no fixed colours or radii).

## A Minecraft version

Each version is a Gradle project that builds one jar: `mod/v<version>` (Aerion) and
`mod/screens_v<version>` (Aerion Screens), with `minecraft_version` and `minecraft_range` in its
`gradle.properties`. All of them compile `mod/common`; 26.3 and 26.4 also compile
`mod/v26_shared` (and `mod/screens_v26_shared`): version code that is the same for both. A file
that differs between them lives in each version's folder; when a shared file needs a change for
one version only, move it back into both folders.

1. Copy the closest version's two folders, set `gradle.properties`, add both to
   `mod/settings.gradle`; for a 26.x version, add it to the `v26_shared` lists in
   `mod/build.gradle` if that code still fits.
2. Make it compile: the differences sit in `platform/*` (drawing, input, the game's screens) and
   `mixin/version/*`, listed in the version's `aerion.mixins.json`.
3. Launcher: the version in `GAME_VERSIONS` (`crates/launcher-core/src/aerion_mod.rs`) and its jar
   in `AERION_MOD_JARS` (`src-tauri/src/state.rs`). `scripts/build-mod.sh` and the mod release
   workflow pick the new folder up by themselves.
4. Test it in the game: a world, the menu (all tabs), the HUD editor.

## Mod texts

English and Polish live in `mod/common/.../Lang.java`, German in
`mod/common/src/main/resources/assets/aerion/lang/de_de.json`. `src/lib/i18n/modTexts.test.ts`
fails when a text lacks a language, German keeps a text the mod no longer has, or a language
changes the `{placeholders}`.

## Mod tests

`mod/common/src/test/java` holds JUnit tests of the mod's pure logic (the module list, hud.json
defaults and reading, texts), run without the game: `scripts/build-mod.sh` runs them as part of
the build, or alone with `gradle :v26_4:test` inside `mod/`. Anything that needs the running game
(drawing, mixins) is checked in the game instead; `AERION_DUMP_REGISTRY=<file>` writes what the
mod registered, with any missing text, drawing or icon under `problems`.
