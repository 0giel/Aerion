<script lang="ts" module>
  import type { SectionId } from "./settings/sections";

  // The page shown last, so Settings opens where it was left (kept while the launcher runs).
  let last: SectionId = "general";
</script>

<script lang="ts">
  // The Settings page: the sections with what is set in each on the left, the open one's settings
  // beside them, and for Appearance a live preview on the right. Each section is its own component
  // in ./settings/.
  import SectionList from "./settings/SectionList.svelte";
  import AppearancePreview from "./settings/AppearancePreview.svelte";
  import { filterSettings, plain } from "./settings/search";
  import { SECTIONS, isSection } from "./settings/sections";
  import KeybindEditor from "../components/KeybindEditor.svelte";
  import ThemeGalleryModal from "./ThemeGalleryModal.svelte";
  import GeneralSection from "./settings/GeneralSection.svelte";
  import AppearanceSection from "./settings/AppearanceSection.svelte";
  import PerformanceSection from "./settings/PerformanceSection.svelte";
  import UpdatesSection from "./settings/UpdatesSection.svelte";
  import JavaSection from "./settings/JavaSection.svelte";
  import GameSection from "./settings/GameSection.svelte";
  import InGameSection from "./settings/InGameSection.svelte";
  import ModsSection from "./settings/ModsSection.svelte";
  import DataSection from "./settings/DataSection.svelte";
  import AdvancedSection from "./settings/AdvancedSection.svelte";
  import AboutSection from "./settings/AboutSection.svelte";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import type { Settings } from "../api";
  import { t } from "../i18n/index.svelte";
  import { remPx } from "../rem";
  import { loadDefaults } from "./settings/defaults.svelte";

  const s = $derived(app.settings as Settings);
  // Shared by Data (an import refills them) and Advanced (where they are typed).
  let proxy = $state(app.settings?.proxy ?? "");
  let clientId = $state(app.settings?.msaClientId ?? "");
  let galleryOpen = $state(false);
  let sharedKeysOpen = $state(false);

  let current = $state(last);
  /** Room for the preview beside the settings; else it lies above them. */
  let width = $state(0);
  const roomy = $derived(width >= 62 * remPx());
  let bodyEl = $state<HTMLElement>();
  function show(id: SectionId) {
    query = "";
    current = last = id;
    bodyEl?.scrollTo({ top: 0 });
  }
  loadDefaults();

  let query = $state("");
  const searching = $derived(query.trim() !== "");
  /** How many settings the search left. */
  let found = $state(1);
  $effect(() => {
    const q = plain(query.trim());
    const body = bodyEl;
    if (!q || !body) return;
    const cut = () => (found = filterSettings(body, q));
    cut();
    // Again when rows come later (what the computer has) or are drawn anew after a change.
    const later = new MutationObserver(cut);
    later.observe(body, { childList: true, subtree: true });
    return () => later.disconnect();
  });
  // Opened for one section (e.g. from the status bar's synced-folder warning).
  $effect(() => {
    const sec = router.params.section;
    if (isSection(sec)) show(sec);
  });
</script>

<!-- While searching every section is drawn, cut down to what matches (settings/search.ts). -->
{#snippet section(id: SectionId)}
  {#if id === "general"}<GeneralSection />
  {:else if id === "appearance"}<AppearanceSection bind:galleryOpen />
  {:else if id === "performance"}<PerformanceSection />
  {:else if id === "updates"}<UpdatesSection />
  {:else if id === "java"}<JavaSection />
  {:else if id === "game"}<GameSection bind:sharedKeysOpen />
  {:else if id === "ingame"}<InGameSection />
  {:else if id === "mods"}<ModsSection />
  {:else if id === "data"}<DataSection bind:proxy bind:clientId />
  {:else if id === "advanced"}<AdvancedSection bind:proxy bind:clientId />
  {:else if id === "about"}<AboutSection />{/if}
{/snippet}

<div class="page settings">
  {#if s}
    <div class="cols" bind:clientWidth={width}>
      <SectionList current={searching ? null : current} bind:query onpick={show} />
      <div class="main">
        <h1>{t(searching ? "settings.title" : `settings.sections.${current}`)}</h1>
        <div class="tab-scroll body" class:searching bind:this={bodyEl}>
          {#if searching}
            {#each SECTIONS as [id] (id)}{@render section(id)}{/each}
            {#if !found}<p class="muted">{t("settings.searchNone")}</p>{/if}
          {:else}
            {#if current === "appearance" && !roomy}<AppearancePreview flat />{/if}
            {@render section(current)}
          {/if}
        </div>
      </div>
      {#if current === "appearance" && !searching && roomy}<AppearancePreview />{/if}
    </div>
  {/if}
</div>
<ThemeGalleryModal bind:open={galleryOpen} />
<KeybindEditor bind:open={sharedKeysOpen} instanceId={null} title={t("keybinds.sharedTitle")} />

<style>
  .settings {
    /* Three panes have use for more than most pages. */
    --page-w: 140rem;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    padding-bottom: 0;
  }
  .cols {
    display: flex;
    flex: 1;
    gap: var(--sp-5);
    min-height: 0;
  }
  .main {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
  }
  h1 {
    flex: none;
    margin: 0;
    font-family: var(--font-display);
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.12;
    letter-spacing: -0.04em;
  }
  .body {
    /* The rows (SetGroup) go by the width that is left for them. */
    container: settings / inline-size;
  }
  .searching {
    gap: var(--sp-5);
  }
</style>
