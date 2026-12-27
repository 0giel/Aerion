<script lang="ts">
  // Appearance: themes, menu look and place, pages, effects. One page of Settings; the preview beside
  // it is AppearancePreview.svelte.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import SetChoice from "./SetChoice.svelte";
  import Icon from "../../components/Icon.svelte";
  import {
    layout,
    NAV_LOOKS,
    NAV_MODES,
    NAV_SIDES,
    type ChoiceKey,
    BUTTON_SHAPES,
    NAV_ARRANGEMENTS,
  } from "../../stores/layout.svelte";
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

<!-- A look or menu choice from the layout store's table: its value, saving and reset come from the key. -->
{#snippet choice(key: ChoiceKey, icon: string, label: string, hint: string, items: string[][])}
  <SetChoice
    {icon}
    {label}
    {hint}
    {items}
    reset={dfltLayout(key)}
    value={layout.choice(key)}
    onpick={(v) => void layout.setChoice(key, v as never)}
  />
{/snippet}

<!-- The theme for one side of the system's light/dark mode. -->
{#snippet systemTheme(key: "themeLight" | "themeDark", icon: string, label: string)}
  <SetRow {icon} {label} controlId={key} reset={dflt(key)}>
    <select
      id={key}
      class="select"
      value={s[key]}
      onchange={(e) => save({ [key]: (e.target as HTMLSelectElement).value })}
    >
      {#each themes.all as th (th.id)}<option value={th.id}>{th.name}</option>{/each}
    </select>
  </SetRow>
{/snippet}

<SetPage id="appearance">
  <SetGroup title={t("settings.sub.theme")}>
    {#snippet acts()}
      <button data-search-row class="btn sm" onclick={() => router.go("themeEditor")}
        ><Icon name="palette" size={15} />{t("settings.editTheme")}</button
      >
      <button data-search-row class="btn sm" onclick={() => (galleryOpen = true)}
        ><Icon name="sparkles" size={15} />{t("gallery.open")}</button
      >
      <button data-search-row class="btn sm" onclick={() => router.go("themeEditor", { new: "1" })}
        ><Icon name="plus" size={15} />{t("settings.newTheme")}</button
      >
    {/snippet}
    <div class="themes">
      {#each themes.all as th (th.id)}
        <button
          data-search-row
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
    <SetSwitch
      icon="sun"
      label={t("settings.followSystem")}
      checked={s.themeFollowSystem}
      {...dflt("themeFollowSystem")}
      onchange={(v) => save({ themeFollowSystem: v })}
    />
    {#if s.themeFollowSystem}
      {@render systemTheme("themeLight", "sun", t("settings.lightTheme"))}
      {@render systemTheme("themeDark", "moon", t("settings.darkTheme"))}
    {/if}
    <SetRow icon="link" label={t("settings.sub.themeShare")} wide>
      <button class="btn sm" onclick={copyThemeCode}
        ><Icon name="copy" size={14} />{t("settings.copyThemeCode")}</button
      >
      <button class="btn sm" onclick={pasteTheme}
        ><Icon name="link" size={14} />{t("settings.pasteTheme")}</button
      >
      <button class="btn sm" onclick={importTheme}
        ><Icon name="upload" size={14} />{t("settings.importTheme")}</button
      >
      <button class="btn sm" onclick={() => commands.openFolder({ kind: "themes" })}
        ><Icon name="folder" size={14} />{t("settings.themesFolder")}</button
      >
    </SetRow>
  </SetGroup>

  <SetGroup title={t("settings.sub.menu")}>
    {#snippet acts()}
      <button data-search-row class="btn sm" onclick={() => (ui.customize = "nav")}
        ><Icon name="sliders" size={15} />{t("settings.customizeMenu")}</button
      >
      <button data-search-row class="btn sm" onclick={() => (ui.customize = "home")}
        ><Icon name="home" size={15} />{t("settings.customizeHome")}</button
      >
    {/snippet}
    {@render choice(
      "navLook",
      "palette",
      t("settings.ui.navLook"),
      "",
      ["theme", ...NAV_LOOKS].map((v) => [v, t(`settings.ui.looks.${v}`)]),
    )}
    {@render choice(
      "navSide",
      "panelLeft",
      t("settings.ui.navSide"),
      "",
      NAV_SIDES.map((v) => [v, t(`settings.ui.sides.${v}`)]),
    )}
    {@render choice(
      "navArrangement",
      "grid",
      t("settings.ui.navArrangement"),
      t("settings.ui.navArrangementHint"),
      NAV_ARRANGEMENTS.map((v) => [v, t(`settings.ui.navArrangements.${v}`)]),
    )}
    {@render choice(
      "navMode",
      "list",
      t("settings.ui.navMode"),
      "",
      ["theme", ...NAV_MODES].map((v) => [v, t(`settings.ui.modes.${v}`)]),
    )}
  </SetGroup>

  <SetGroup title={t("settings.sub.shapes")}>
    {@render choice(
      "cardStyle",
      "layers",
      t("settings.ui.cardStyle"),
      t("settings.ui.cardStyleHint"),
      ["soft", "block"].map((v) => [v, t(`settings.ui.cardStyles.${v}`)]),
    )}
    {@render choice(
      "buttonShape",
      "stop",
      t("settings.ui.buttonShape"),
      t("settings.ui.buttonShapeHint"),
      BUTTON_SHAPES.map((v) => [v, t(`settings.ui.buttonShapes.${v}`)]),
    )}
  </SetGroup>

  <SetGroup title={t("settings.sub.pages")}>
    {@render choice(
      "instanceLayout",
      "image",
      t("settings.ui.instanceLayout"),
      t("settings.ui.instanceLayoutHint"),
      ["top", "side"].map((v) => [v, t(`settings.ui.instanceLayouts.${v}`)]),
    )}
    {@render choice(
      "skinsLayout",
      "shirt",
      t("settings.ui.skinsLayout"),
      t("settings.ui.skinsLayoutHint"),
      ["below", "beside"].map((v) => [v, t(`settings.ui.skinsLayouts.${v}`)]),
    )}
  </SetGroup>

  <SetGroup title={t("settings.sub.sizeMotion")}>
    <SetChoice
      icon="monitor"
      label={t("settings.ui.scale")}
      hint={t("settings.ui.scaleHint")}
      items={[0, 90, 100, 110, 125, 150].map((v) => [
        String(v),
        v === 0 ? t("settings.ui.scaleAuto") : `${v}%`,
      ])}
      value={String(layout.uiScale)}
      onpick={(v) => void layout.setUiScale(Number(v))}
    />
    {@render choice(
      "effects",
      "sparkles",
      t("settings.ui.springy"),
      t("settings.ui.springyHint"),
      ["theme", "on", "off"].map((v) => [v, t(`settings.ui.effects.${v}`)]),
    )}
    <SetSwitch
      icon="image"
      label={t("settings.ui.parallax")}
      hint={t("settings.ui.parallaxHint")}
      checked={layout.bgParallax}
      onchange={(v) => void layout.setBgParallax(v)}
    />
    <SetSwitch
      icon="eye"
      label={t("settings.followCursor")}
      hint={t("settings.followCursorHint")}
      checked={s.followCursor}
      {...dflt("followCursor")}
      onchange={(v) => save({ followCursor: v })}
    />
    <SetSwitch
      icon="monitor"
      label={t("settings.ui.systemTitleBar")}
      hint={t("settings.ui.systemTitleBarHint")}
      checked={layout.systemTitleBar}
      onchange={(v) => void layout.setSystemTitleBar(v)}
    />
  </SetGroup>

  <SetGroup title={t("settings.sub.experimental")} hint={t("widgets.settingsHint")}>
    <SetSwitch
      icon="grid"
      label={t("widgets.enable")}
      checked={s.experimentalWidgets}
      {...dflt("experimentalWidgets")}
      onchange={(v) => save({ experimentalWidgets: v })}
    />
    {#if s.experimentalWidgets}
      <SetSwitch
        icon="home"
        label={t("widgets.homeDashboard")}
        hint={t("widgets.homeDashboardHint")}
        checked={s.homeDashboard}
        {...dflt("homeDashboard")}
        onchange={(v) => save({ homeDashboard: v })}
      />
      <SetRow icon="plus" label={t("widgets.newPage")}>
        <button class="btn sm" onclick={newPage}><Icon name="plus" size={15} />{t("widgets.newPage")}</button>
      </SetRow>
    {/if}
  </SetGroup>
</SetPage>

<style>
  .themes {
    grid-column: 1 / -1;
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(8rem, 1fr));
    gap: var(--sp-2);
  }
  .theme {
    display: flex;
    flex-direction: column;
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
