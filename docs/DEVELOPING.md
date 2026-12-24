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
```

`docs/FEATURES.md` gets a row (or an updated row) for every feature that changes.

## A HUD module (in the game's HUD tab)

Every module is described once, in `mod/common/src/main/java/pl/aerion/mod/hud/Modules.java`: id,
group, on/off and place until the launcher writes a hud.json, and its options. The menu's groups,
the key list, the defaults and the options page all read from there.

**Mod**

1. `hud/Modules.java`: one `hud("id", "group", on, x, y, options…)` line in its group
   (`x`/`y` are per-mille of the free space; options use `Option.toggle/select/number/colour/format`).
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

## A launcher setting

**An on/off or a value at the top of the settings** (`Settings` in
`crates/launcher-core/src/settings.rs`):

1. The field with its default in `settings.rs` (serde names are saved in settings.json: never rename
   one).
2. `cargo test -p launcher-core export_bindings -- --ignored` (regenerates `src/lib/bindings.ts`).
3. A row on its page in `src/lib/pages/settings/*Section.svelte`, e.g.
   `<Switch label=… checked={s.key} {...dflt("key")} onchange={(v) => save({ key: v })} />`.
   `dflt` gives the reset-to-default button from the launcher's own defaults.
4. Texts in `src/lib/i18n/{en,pl,de}.ts` (TypeScript fails when `pl`/`de` miss a key of `en`).

**A look or menu choice** (`LayoutPrefs`, saved under `settings.layout`):

1. The field in `LayoutPrefs` (`settings.rs`) and bindings as above.
2. One line in `CHOICES` (or `FLAGS` for on/off) in `src/lib/stores/layout.svelte.ts`, plus a
   getter if pages read it by name.
3. `{@render choice("key", label, hint, items)}` in `AppearanceSection.svelte`: value, saving and
   the reset button come from the key.
4. Texts in the i18n files.

The settings search finds a new row by itself. A block holding several settings marks each one
`data-search-row` so the search can show them one by one.

## A launcher page

1. The page id in `Page` (`src/lib/stores/router.svelte.ts`) and its lazy import in the `pages`
   map in `src/App.svelte`.
2. `src/lib/pages/<Name>.svelte`.
3. If it belongs in the menu: a line in `NAV` (`src/lib/stores/layout.svelte.ts`) with its icon
   and `nav.<id>` text. Both menus (`Nav.svelte`, `NavClean.svelte`) read that list; what they share
   (current page, springs, the sliding highlight) is in `components/navShared.svelte.ts`.
4. Texts in the i18n files; new UI follows the theme's CSS variables (no fixed colours or radii).
