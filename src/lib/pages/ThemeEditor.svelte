<script lang="ts">
  // The theme editor: the name and what to do with the theme on top, its colours as a paint box, and
  // below the rest of it in tabs beside a small launcher that wears it. The whole launcher wears it too
  // until the page is left. The theme itself is in ./theme/draft.svelte.ts.
  import { onDestroy, untrack } from "svelte";
  import Icon from "../components/Icon.svelte";
  import MoreMenu from "../components/MoreMenu.svelte";
  import TabBar from "../components/TabBar.svelte";
  import { t } from "../i18n/index.svelte";
  import { router } from "../stores/router.svelte";
  import { themes } from "../theme/engine.svelte";
  import type { Theme } from "../theme/schema";
  import ColorBars from "./theme/ColorBars.svelte";
  import { ThemeDraft } from "./theme/draft.svelte";
  import ThemeOptions, { PARTS, type Part } from "./theme/ThemeOptions.svelte";
  import ThemePreview from "./theme/ThemePreview.svelte";
  import { enter } from "../motion";

  const fresh = router.params.new === "1";
  const draft = new ThemeDraft(fresh);
  let part = $state<Part>("shape");
  const tabs = $derived(PARTS.map(([key, icon]) => ({ key, icon, label: t(`themeEditor.tabs.${key}`) })));

  $effect(() => {
    const theme = $state.snapshot(draft.theme) as Theme;
    const css = draft.css;
    // `setPreview` reads and writes the engine's state; only the draft should re-run this.
    untrack(() => themes.setPreview(theme, css));
  });
  onDestroy(() => themes.setPreview(null));

  const more = $derived([
    { icon: "link", text: t("themeEditor.copyCode"), run: () => draft.copyCode() },
    { icon: "upload", text: t("themeEditor.exportFile"), run: () => draft.exportFile() },
    ...(draft.isNew
      ? []
      : [{ icon: "trash", text: t("themeEditor.deleteTheme"), run: () => draft.remove(), danger: true }]),
  ]);
</script>

<div class="page editor">
  <header>
    <button
      class="icon-btn"
      onclick={() => router.back()}
      aria-label={t("common.back")}
      title={t("common.back")}><Icon name="arrowLeft" /></button
    >
    <label class="name" title={t("themeEditor.name")}>
      <input
        bind:value={draft.theme.name}
        maxlength="64"
        spellcheck="false"
        aria-label={t("themeEditor.name")}
      />
      <Icon name="pencil" size={17} />
    </label>
    {#if draft.isNew && !fresh}<span class="small muted base"
        >{t("themeEditor.basedOn", { name: draft.base.name })}</span
      >{/if}
    <div class="acts">
      <button class="btn" onclick={() => draft.reset()}
        ><Icon name="undo" size={16} />{t("themeEditor.reset")}</button
      >
      <MoreMenu items={more} down />
      <button class="btn primary" disabled={!draft.theme.name.trim()} onclick={() => draft.save()}
        ><Icon name="check" size={16} />{t("themeEditor.saveAs")}</button
      >
    </div>
  </header>
  <ColorBars bind:colors={draft.theme.colors} />
  <div class="rest">
    <div class="options">
      <TabBar {tabs} tab={part} onpick={(p) => (part = p)} />
      <div class="tab-scroll body" {@attach enter({ of: part, y: 8, first: false })}>
        <ThemeOptions {draft} {part} />
      </div>
    </div>
    <ThemePreview theme={draft.theme} />
  </div>
</div>

<style>
  .editor {
    display: grid;
    /* The colours and the rest share the window; a low one scrolls instead of squeezing them. */
    grid-template-rows: auto minmax(17rem, 1.1fr) minmax(19rem, 1fr);
    gap: var(--sp-3);
    overflow: hidden auto;
  }
  header {
    /* Its menu opens over the colours. */
    position: relative;
    z-index: 3;
    display: flex;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
    min-width: 0;
  }
  .name {
    display: flex;
    flex: 1;
    align-items: center;
    gap: 0.6rem;
    min-width: 0;
    color: var(--c-text-faint);
  }
  .name input {
    /* As wide as the name, so the pencil stands right after it. */
    field-sizing: content;
    min-width: 6rem;
    max-width: calc(100% - 2rem);
    padding: 0 0.3rem;
    border: 0;
    border-radius: var(--r-sm);
    background: none;
    color: var(--c-text);
    font-family: var(--font-display);
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
    text-overflow: ellipsis;
  }
  .name:hover input {
    background: var(--c-hover);
  }
  .base {
    flex: none;
  }
  .acts {
    display: flex;
    flex: none;
    align-items: center;
    gap: var(--sp-2);
  }
  .rest {
    display: grid;
    grid-template-columns: minmax(0, 1fr) clamp(18rem, 33%, 46rem);
    gap: var(--sp-5);
    min-height: 0;
  }
  .options {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  .body {
    /* The rows (SetGroup) go by the width that is left for them. */
    container: settings / inline-size;
  }
</style>
