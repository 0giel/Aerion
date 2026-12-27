<script lang="ts">
  // The sections of Settings down the left side, each with what is set there now, and the search.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { LOCALES, formatDecimal, systemLocale, t } from "../../i18n/index.svelte";
  import type { Settings } from "../../api";
  import { SECTIONS, type SectionId } from "./sections";

  let {
    current,
    query = $bindable(),
    onpick,
  }: {
    /** The open section; null during a search. */
    current: SectionId | null;
    query: string;
    onpick: (id: SectionId) => void;
  } = $props();

  const s = $derived(app.settings as Settings);
  const SOURCES = { modrinth: "Modrinth", curseforge: "CurseForge" } as Record<string, string>;
  /** What is set now, in a few words. */
  const now: Record<SectionId, () => string> = {
    general: () => LOCALES.find((l) => l.id === (s.language ?? systemLocale()))?.name ?? "",
    appearance: () => `${themes.active.name} · ${t(`settings.ui.looks.${layout.look}`)}`,
    performance: () => t(s.liteMode ? "settings.now.lite" : "settings.now.full"),
    updates: () => t(s.checkUpdates ? "settings.now.checked" : "settings.now.unchecked"),
    java: () =>
      s.maxMemoryMb === null
        ? t("settings.now.memoryAuto")
        : `${formatDecimal(s.maxMemoryMb / 1024, s.maxMemoryMb % 1024 ? 1 : 0)} GB`,
    game: () => t(s.fullscreen ? "settings.now.fullscreen" : "settings.now.window"),
    ingame: () => t("settings.now.ingame"),
    mods: () => SOURCES[s.modSource] ?? "Modrinth + CurseForge",
    data: () => t("settings.now.data"),
    advanced: () => t("settings.now.advanced"),
    about: () => t("settings.version", { version: app.info?.version ?? "" }),
  };
</script>

<div class="side">
  <label class="search">
    <Icon name="search" size={16} />
    <input
      type="search"
      placeholder={t("settings.search")}
      aria-label={t("settings.search")}
      bind:value={query}
      onkeydown={(e) => {
        if (e.key === "Escape" && query) {
          e.stopPropagation();
          query = "";
        }
      }}
    />
  </label>
  <nav aria-label={t("settings.title")}>
    {#each SECTIONS as [id, icon] (id)}
      <button aria-current={current === id ? "page" : undefined} onclick={() => onpick(id)}>
        <Icon name={icon} size={20} />
        <span class="text">
          <span class="name truncate">{t(`settings.sections.${id}`)}</span>
          <span class="now truncate">{now[id]()}</span>
        </span>
      </button>
    {/each}
  </nav>
</div>

<style>
  .side {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: var(--sp-2);
    width: clamp(12rem, 19%, 19rem);
    min-height: 0;
    padding-bottom: var(--sp-4);
  }
  .search {
    display: flex;
    flex: none;
    align-items: center;
    gap: 0.6rem;
    height: 2.7rem;
    padding: 0 0.9rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    color: var(--c-text-faint);
  }
  .search:focus-within {
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  .search input {
    flex: 1;
    min-width: 0;
    border: 0;
    outline: 0;
    background: none;
    color: var(--c-text);
    font: inherit;
  }
  /* It knows its height: a low window leaves out what is set, not a section. */
  nav {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 2px;
    min-height: 0;
    overflow: hidden auto;
    container: sections / size;
    scrollbar-width: none;
  }
  button {
    display: flex;
    flex: 1 0 auto;
    align-items: center;
    gap: 0.9rem;
    min-width: 0;
    min-height: 2.2rem;
    max-height: 4.1rem;
    padding: 0 0.9rem;
    border: 0;
    border-radius: var(--r-lg);
    background: none;
    color: var(--c-text-muted);
    text-align: left;
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  button:hover {
    background: var(--c-hover);
  }
  button:focus-visible {
    outline-offset: -2px;
  }
  button > :global(.icon) {
    flex: none;
  }
  .text {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
  .name {
    font-weight: 640;
    color: var(--c-text);
  }
  .now {
    font-size: 0.82rem;
  }
  button[aria-current] {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
  }
  button[aria-current] > :global(.icon) {
    color: var(--c-accent);
  }
  @container sections (max-height: 33rem) {
    .now {
      display: none;
    }
  }
</style>
