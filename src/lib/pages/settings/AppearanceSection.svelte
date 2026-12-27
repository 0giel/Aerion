<script lang="ts">
  // Appearance: themes, menu look and place, pages, effects. One page of Settings.
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import {
    layout,
    NAV_LOOKS,
    NAV_MODES,
    NAV_SIDES,
    type ChoiceKey,
    BUTTON_SHAPES,
    NAV_ARRANGEMENTS,
  } from "../../stores/layout.svelte";
  import LayoutPreview from "./LayoutPreview.svelte";
  import { dashboards } from "../../stores/dashboards.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { commands, errorMessage, type Settings } from "../../api";
  import { encodeTheme } from "../../theme/shareCode";
  import { addCodeTheme, readThemeCode, themeCodeErrorKey } from "../../theme/fromCode";
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import ResetButton from "./ResetButton.svelte";
  import { dflt, dfltLayout } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);

  /** A theme someone sent as a code: after a look at its name, added and applied. */
  async function pasteTheme() {
    const text = await dialogs.prompt({
      title: t("settings.pasteTheme"),
      text: t("settings.pasteThemeLabel"),
      placeholder: "aerion1:…",
      confirmLabel: t("common.next"),
    });
    if (!text) return;
    try {
      const code = await readThemeCode(text);
      if (code.same) {
        await addCodeTheme(code);
        toasts.info(t("settings.themeAlreadyHave", { name: code.same.name }));
        return;
      }
      const yes = await dialogs.confirm({
        title: t("settings.addThemeTitle", { name: code.name }),
        text: t("settings.addThemeText"),
        confirmLabel: t("settings.pasteThemeAdd"),
      });
      if (!yes) return;
      toasts.success(t("settings.pastedTheme", { name: await addCodeTheme(code) }));
    } catch (e) {
      const key = themeCodeErrorKey(e);
      toasts.error(key ? t(key) : errorMessage(e));
    }
  }

  /** The theme in use as a code for a chat (colours and fonts; no CSS, no background file). */
  async function copyThemeCode() {
    try {
      await navigator.clipboard.writeText(
        await encodeTheme(themes.active as unknown as Record<string, unknown>),
      );
      toasts.success(t("themeEditor.codeCopied"));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function importTheme() {
    const f = await openDialog({ multiple: false, filters: [{ name: "Theme", extensions: ["json"] }] });
    if (typeof f !== "string") return;
    try {
      const theme = await commands.importTheme(f);
      await themes.loadUser();
      await save({ theme: theme.id, themeFollowSystem: false });
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function newPage() {
    const name = await dialogs.prompt({ title: t("widgets.newPage"), placeholder: t("widgets.pageName") });
    if (!name?.trim()) return;
    const id = await dashboards.create(name.trim());
    router.go("dashboard", { id });
  }

  // eslint-disable-next-line no-useless-assignment -- bindable props: the Settings page reads them
  let { galleryOpen = $bindable() }: { galleryOpen: boolean } = $props();
</script>

{#snippet seg(
  label: string,
  hint: string,
  items: string[][],
  current: string,
  pick: (v: string) => void,
  key?: ChoiceKey,
)}
  <div class="opt" data-search-row>
    <div class="opt-text">
      <span class="opt-name">{label}</span>
      {#if hint}<span class="hint">{hint}</span>{/if}
    </div>
    {#if key}<ResetButton {...dfltLayout(key)} />{/if}
    <div class="segmented wrap" role="group" aria-label={label}>
      {#each items as [v, name] (v)}
        <button type="button" aria-pressed={current === v} onclick={() => pick(v)}>{name}</button>
      {/each}
    </div>
  </div>
{/snippet}

<!-- A look or menu choice from the layout store's table: its value, saving and reset come from the key. -->
{#snippet choice(key: ChoiceKey, label: string, hint: string, items: string[][])}
  {@render seg(label, hint, items, layout.choice(key), (v) => void layout.setChoice(key, v as never), key)}
{/snippet}

<section id="set-appearance" class="card col gap-3">
  <h2>{t("settings.sections.appearance")}</h2>
  <h3 class="set-sub">{t("settings.sub.theme")}</h3>
  <div class="row wrap gap-2">
    <button class="btn sm primary" onclick={() => router.go("themeEditor")}
      ><Icon name="palette" size={15} />{t("settings.editTheme")}</button
    >
    <button class="btn sm" onclick={() => (galleryOpen = true)}
      ><Icon name="sparkles" size={15} />{t("gallery.open")}</button
    >
    <button class="btn sm" onclick={() => router.go("themeEditor", { new: "1" })}
      ><Icon name="plus" size={15} />{t("settings.newTheme")}</button
    >
  </div>
  <div class="themes">
    {#each themes.all as th (th.id)}
      <button
        class="theme"
        title={themes.isBuiltin(th.id) ? `${th.name} · ${t("themeEditor.builtIn")}` : th.name}
        aria-pressed={!s.themeFollowSystem && s.theme === th.id}
        onclick={() => save({ theme: th.id, themeFollowSystem: false })}
      >
        <span
          class="swatch"
          style:background={th.background.type === "gradient" && th.background.gradient
            ? th.background.gradient
            : th.colors.bg}
        >
          <span class="panel" style:background={th.colors.surface} style:border-color={th.colors.border}>
            <span class="line" style:background={th.colors.text}></span>
            <span class="line short" style:background={th.colors.textMuted}></span>
            <span class="pill" style:background={th.colors.accent}></span>
          </span>
        </span>
        <span class="tname truncate">{th.name}</span>
      </button>
    {/each}
  </div>
  <Switch
    label={t("settings.followSystem")}
    checked={s.themeFollowSystem}
    {...dflt("themeFollowSystem")}
    onchange={(v) => save({ themeFollowSystem: v })}
  />
  {#if s.themeFollowSystem}
    <div class="grid2">
      <div class="field">
        <div class="label-row">
          <label for="tl"><Icon name="sun" size={14} /> {t("settings.lightTheme")}</label>
          <ResetButton {...dflt("themeLight")} />
        </div>
        <select
          id="tl"
          class="select"
          value={s.themeLight}
          onchange={(e) => save({ themeLight: (e.target as HTMLSelectElement).value })}
        >
          {#each themes.all as th (th.id)}<option value={th.id}>{th.name}</option>{/each}
        </select>
      </div>
      <div class="field">
        <div class="label-row">
          <label for="td"><Icon name="moon" size={14} /> {t("settings.darkTheme")}</label>
          <ResetButton {...dflt("themeDark")} />
        </div>
        <select
          id="td"
          class="select"
          value={s.themeDark}
          onchange={(e) => save({ themeDark: (e.target as HTMLSelectElement).value })}
        >
          {#each themes.all as th (th.id)}<option value={th.id}>{th.name}</option>{/each}
        </select>
      </div>
    </div>
  {/if}
  <details class="share">
    <summary class="small muted"><Icon name="link" size={14} />{t("settings.sub.themeShare")}</summary>
    <div class="row wrap gap-2">
      <button data-search-row class="btn sm ghost" onclick={copyThemeCode}
        ><Icon name="copy" size={14} />{t("settings.copyThemeCode")}</button
      >
      <button data-search-row class="btn sm ghost" onclick={pasteTheme}
        ><Icon name="link" size={14} />{t("settings.pasteTheme")}</button
      >
      <button data-search-row class="btn sm ghost" onclick={importTheme}
        ><Icon name="upload" size={14} />{t("settings.importTheme")}</button
      >
      <button data-search-row class="btn sm ghost" onclick={() => commands.openFolder({ kind: "themes" })}
        ><Icon name="folder" size={14} />{t("settings.themesFolder")}</button
      >
    </div>
  </details>

  <h3 class="set-sub">{t("settings.sub.menu")}</h3>
  <div class="menu-box">
    <div class="col gap-2 prev-col">
      <LayoutPreview />
      <div class="row wrap gap-2">
        <button class="btn sm" onclick={() => (ui.customize = "nav")}
          ><Icon name="sliders" size={15} />{t("settings.customizeMenu")}</button
        >
        <button class="btn sm" onclick={() => (ui.customize = "home")}
          ><Icon name="home" size={15} />{t("settings.customizeHome")}</button
        >
      </div>
    </div>
    <div class="col gap-3 menu-opts">
      {@render choice(
        "navLook",
        t("settings.ui.navLook"),
        "",
        ["theme", ...NAV_LOOKS].map((v) => [v, t(`settings.ui.looks.${v}`)]),
      )}
      {@render choice(
        "navArrangement",
        t("settings.ui.navArrangement"),
        t("settings.ui.navArrangementHint"),
        NAV_ARRANGEMENTS.map((v) => [v, t(`settings.ui.navArrangements.${v}`)]),
      )}
      {@render choice(
        "navSide",
        t("settings.ui.navSide"),
        "",
        NAV_SIDES.map((v) => [v, t(`settings.ui.sides.${v}`)]),
      )}
      {@render choice(
        "navMode",
        t("settings.ui.navMode"),
        "",
        ["theme", ...NAV_MODES].map((v) => [v, t(`settings.ui.modes.${v}`)]),
      )}
    </div>
  </div>

  <h3 class="set-sub">{t("settings.sub.shapes")}</h3>
  {@render choice(
    "cardStyle",
    t("settings.ui.cardStyle"),
    t("settings.ui.cardStyleHint"),
    ["soft", "block"].map((v) => [v, t(`settings.ui.cardStyles.${v}`)]),
  )}
  {@render choice(
    "buttonShape",
    t("settings.ui.buttonShape"),
    t("settings.ui.buttonShapeHint"),
    BUTTON_SHAPES.map((v) => [v, t(`settings.ui.buttonShapes.${v}`)]),
  )}

  <h3 class="set-sub">{t("settings.sub.pages")}</h3>
  {@render choice(
    "instanceLayout",
    t("settings.ui.instanceLayout"),
    t("settings.ui.instanceLayoutHint"),
    ["top", "side"].map((v) => [v, t(`settings.ui.instanceLayouts.${v}`)]),
  )}
  {@render choice(
    "skinsLayout",
    t("settings.ui.skinsLayout"),
    t("settings.ui.skinsLayoutHint"),
    ["below", "beside"].map((v) => [v, t(`settings.ui.skinsLayouts.${v}`)]),
  )}

  <h3 class="set-sub">{t("settings.sub.sizeMotion")}</h3>
  {@render seg(
    t("settings.ui.scale"),
    t("settings.ui.scaleHint"),
    [0, 90, 100, 110, 125, 150].map((v) => [String(v), v === 0 ? t("settings.ui.scaleAuto") : `${v}%`]),
    String(layout.uiScale),
    (v) => void layout.setUiScale(Number(v)),
  )}
  {@render choice(
    "effects",
    t("settings.ui.springy"),
    t("settings.ui.springyHint"),
    ["theme", "on", "off"].map((v) => [v, t(`settings.ui.effects.${v}`)]),
  )}
  <Switch
    label={t("settings.ui.parallax")}
    hint={t("settings.ui.parallaxHint")}
    checked={layout.bgParallax}
    onchange={(v) => void layout.setBgParallax(v)}
  />
  <Switch
    label={t("settings.followCursor")}
    hint={t("settings.followCursorHint")}
    checked={s.followCursor}
    {...dflt("followCursor")}
    onchange={(v) => save({ followCursor: v })}
  />
  <h3 class="set-sub">{t("settings.sub.window")}</h3>
  <Switch
    label={t("settings.ui.systemTitleBar")}
    hint={t("settings.ui.systemTitleBarHint")}
    checked={layout.systemTitleBar}
    onchange={(v) => void layout.setSystemTitleBar(v)}
  />
  <h3 class="set-sub">{t("settings.sub.experimental")}</h3>
  <div class="col layout-text">
    <span class="label">{t("widgets.settingsTitle")}</span>
    <span class="small muted">{t("widgets.settingsHint")}</span>
  </div>
  <Switch
    label={t("widgets.enable")}
    checked={s.experimentalWidgets}
    {...dflt("experimentalWidgets")}
    onchange={(v) => save({ experimentalWidgets: v })}
  />
  {#if s.experimentalWidgets}
    <Switch
      label={t("widgets.homeDashboard")}
      hint={t("widgets.homeDashboardHint")}
      checked={s.homeDashboard}
      {...dflt("homeDashboard")}
      onchange={(v) => save({ homeDashboard: v })}
    />
    <div class="row wrap gap-2">
      <button class="btn sm" onclick={newPage}><Icon name="plus" size={15} />{t("widgets.newPage")}</button>
    </div>
  {/if}
</section>

<style>
  .grid2 {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
  }
  .share summary {
    display: inline-flex;
    align-items: center;
    gap: 0.4rem;
    cursor: pointer;
  }
  .share[open] summary {
    margin-bottom: var(--sp-2);
  }
  /* A choice in one line: its name and hint on the left, the buttons on the right. */
  .opt {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2) var(--sp-4);
  }
  .opt-text {
    display: flex;
    flex: 1 1 12rem;
    flex-direction: column;
    gap: 0.15rem;
  }
  .opt-name {
    color: var(--c-text);
  }
  .opt .segmented {
    flex: 0 1 auto;
  }
  /* Menu: the drawing of the window beside its choices; under them when the page is narrow. */
  .menu-box {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-4);
    align-items: flex-start;
  }
  .prev-col {
    flex: none;
    width: 13rem;
  }
  .prev-col .btn {
    flex: 1;
    justify-content: center;
  }
  .menu-opts {
    flex: 1 1 22rem;
    min-width: 0;
  }
  /* Beside the drawing the column is narrow: each choice has its name above its buttons. */
  .menu-opts .opt {
    display: grid;
    grid-template-columns: 1fr auto;
    align-items: center;
    justify-items: start;
    gap: 0.4rem;
  }
  .menu-opts .opt .segmented {
    grid-column: 1 / -1;
  }
  .layout-text {
    gap: 0.15rem;
  }
  .themes {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(7.5rem, 1fr));
    gap: var(--sp-2);
  }
  .theme {
    display: flex;
    flex-direction: column;
    gap: 0.45rem;
    padding: 0.3rem;
    border: 1px solid var(--c-border);
    border-radius: var(--r-lg);
    gap: 0.3rem;
    background: var(--c-surface-2);
    cursor: pointer;
    text-align: left;
    transition: border-color var(--dur) var(--ease);
  }
  .theme[aria-pressed="true"] {
    border-color: var(--c-accent);
    box-shadow: 0 0 0 2px var(--c-accent-soft);
  }
  .swatch {
    display: grid;
    place-items: center;
    height: 3.4rem;
    border-radius: calc(var(--r-lg) - 0.3rem);
    background-size: cover;
  }
  .panel {
    width: 70%;
    padding: 0.45rem;
    border-radius: 0.45rem;
    border: 1px solid;
    display: flex;
    flex-direction: column;
    gap: 0.3rem;
  }
  .line {
    height: 0.3rem;
    border-radius: 1rem;
    width: 80%;
  }
  .line.short {
    width: 55%;
  }
  .pill {
    height: 0.5rem;
    width: 40%;
    border-radius: 1rem;
  }
  .tname {
    padding: 0 0.3rem 0.15rem;
    font-weight: 560;
    font-size: 0.82rem;
  }
</style>
