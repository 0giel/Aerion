<script lang="ts">
  // The Settings page: the jump list and its sections. Each section is its own component in
  // ./settings/ (General, Appearance, Java, Game, Mods, Data, Advanced, About).
  import KeybindEditor from "../components/KeybindEditor.svelte";
  import ThemeGalleryModal from "./ThemeGalleryModal.svelte";
  import GeneralSection from "./settings/GeneralSection.svelte";
  import AppearanceSection from "./settings/AppearanceSection.svelte";
  import JavaSection from "./settings/JavaSection.svelte";
  import GameSection from "./settings/GameSection.svelte";
  import ModsSection from "./settings/ModsSection.svelte";
  import DataSection from "./settings/DataSection.svelte";
  import AdvancedSection from "./settings/AdvancedSection.svelte";
  import AboutSection from "./settings/AboutSection.svelte";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import type { Settings } from "../api";
  import { t } from "../i18n/index.svelte";

  const s = $derived(app.settings as Settings);
  // Shared by Data (an import refills them) and Advanced (where they are typed).
  let proxy = $state(app.settings?.proxy ?? "");
  let clientId = $state(app.settings?.msaClientId ?? "");
  let galleryOpen = $state(false);
  let sharedKeysOpen = $state(false);

  const sections = ["general", "appearance", "java", "game", "mods", "data", "advanced", "about"] as const;

  // Sections scroll in below the sticky chip row, which wraps to two lines on narrow windows.
  let tocHeight = $state(0);

  // The section being read is marked in the list (the one crossing the upper part of the page).
  let pageEl = $state<HTMLElement>();
  let current = $state<string>("general");
  $effect(() => {
    if (!pageEl || !s) return;
    const io = new IntersectionObserver(
      (entries) => {
        for (const e of entries) if (e.isIntersecting) current = e.target.id.replace(/^set-/, "");
      },
      { root: pageEl, rootMargin: "-15% 0px -75% 0px" },
    );
    for (const el of pageEl.querySelectorAll(".body > section[id]")) io.observe(el);
    // The last section can't scroll up into that band, so at the bottom it is the one marked.
    const page = pageEl;
    const bottom = () => {
      if (page.scrollTop > 0 && page.scrollTop + page.clientHeight >= page.scrollHeight - 2)
        current = sections[sections.length - 1];
    };
    page.addEventListener("scroll", bottom, { passive: true });
    return () => {
      io.disconnect();
      page.removeEventListener("scroll", bottom);
    };
  });

  function scrollTo(id: string) {
    current = id;
    document.getElementById(`set-${id}`)?.scrollIntoView({ behavior: "smooth", block: "start" });
  }
  // Opened for one section (e.g. from the status bar's synced-folder warning).
  $effect(() => {
    const sec = router.params.section;
    if (pageEl && s && sec) requestAnimationFrame(() => scrollTo(sec));
  });
</script>

<div class="page settings" bind:this={pageEl}>
  <div class="frame">
    <header class="page-header"><h1>{t("settings.title")}</h1></header>
    <nav class="toc row wrap" bind:clientHeight={tocHeight}>
      {#each sections as sec (sec)}<button
          class="chip"
          aria-pressed={current === sec}
          onclick={() => scrollTo(sec)}>{t(`settings.sections.${sec}`)}</button
        >{/each}
    </nav>

    {#if s}
      <div class="col gap-4 body" style:--toc-h="{tocHeight}px">
        <GeneralSection />
        <AppearanceSection bind:galleryOpen />
        <JavaSection />
        <GameSection bind:sharedKeysOpen />
        <ModsSection />
        <DataSection bind:proxy bind:clientId />
        <AdvancedSection bind:proxy bind:clientId />
        <AboutSection />
      </div>
    {/if}
  </div>
</div>

<ThemeGalleryModal bind:open={galleryOpen} />
<KeybindEditor bind:open={sharedKeysOpen} instanceId={null} title={t("keybinds.sharedTitle")} />

<style>
  .toc {
    position: sticky;
    top: calc(-1 * var(--sp-5));
    z-index: 3;
    margin-bottom: var(--sp-3);
    /* A bar of its own, as wide as the cards below it. */
    max-width: 52rem;
    padding: var(--sp-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-lg);
    background: var(--c-surface);
  }
  /* The jump bar in each menu look. It stays over the page as it scrolls, so glass may blur
     here: one bar, not dozens of cards. */
  :global(:root[data-look="clean"]) .toc {
    border-color: transparent;
    background: color-mix(in srgb, var(--c-text) 4%, var(--c-bg));
    border-radius: 14px;
  }
  :global(:root[data-look="glass"]) .toc {
    border-color: rgb(255 255 255 / 0.14);
    border-radius: 16px;
    background:
      linear-gradient(155deg, rgb(255 255 255 / 0.1), rgb(255 255 255 / 0.02) 50%),
      color-mix(in srgb, var(--c-surface) 45%, transparent);
    -webkit-backdrop-filter: blur(16px) saturate(160%);
    backdrop-filter: blur(16px) saturate(160%);
    box-shadow:
      inset 0 1px 0 rgb(255 255 255 / 0.14),
      0 10px 28px rgb(0 0 0 / 0.25);
  }
  :global(:root[data-lite="on"][data-look="glass"]) .toc {
    -webkit-backdrop-filter: none;
    backdrop-filter: none;
    background: var(--c-surface);
  }
  :global(:root[data-look="neon"]) .toc {
    border-color: color-mix(in srgb, var(--c-accent) 22%, transparent);
    background: color-mix(in srgb, var(--c-bg) 80%, var(--c-surface));
  }
  :global(:root[data-look="float"]) .toc {
    border-color: transparent;
    border-radius: 14px;
    box-shadow: 0 6px 20px rgb(0 0 0 / calc(var(--shadow-a) * 1.1));
  }
  .body {
    max-width: 52rem;
    padding-bottom: 3rem;
  }
  /* Before the wide layout's rule, which must win over it. */
  .body > :global(section) {
    scroll-margin-top: calc(var(--toc-h) + var(--sp-2));
    /* Sections out of view are laid out and drawn only when they come near, so a first visit
       draws two or three of them, not all eight (it stalled for ~0.2 s). Each keeps its
       measured height afterwards. */
    content-visibility: auto;
    contain-intrinsic-size: auto 32rem;
  }
  /* The page measures its own width, whatever the menu takes. */
  .settings {
    container-type: inline-size;
  }
  .frame {
    max-width: 52rem;
    margin-inline: auto;
  }
  /* Wide: the sections as a list on the left that stays in place, the settings beside it,
     both centred. */
  @container (min-width: 64rem) {
    .frame {
      display: grid;
      grid-template-columns: 12rem minmax(0, 52rem);
      grid-template-rows: auto 1fr;
      column-gap: var(--sp-5);
      max-width: none;
      justify-content: center;
    }
    .page-header {
      grid-column: 2;
    }
    .toc {
      grid-column: 1;
      grid-row: 1 / span 2;
      align-self: start;
      top: 0;
      flex-direction: column;
      flex-wrap: nowrap;
      align-items: stretch;
      gap: 2px;
      margin: calc(var(--control-h) + var(--sp-4)) 0 0;
    }
    /* !important: the looks style every chip with more weight than a page's own rules get. */
    .frame .toc .chip {
      box-shadow: none !important;
      justify-content: flex-start;
      border-color: transparent !important;
      background: transparent !important;
      border-radius: var(--r-md);
      padding: 0.45rem 0.7rem;
      font-size: 0.9rem;
    }
    .frame .toc .chip:hover {
      background: var(--c-hover) !important;
    }
    .frame .toc .chip[aria-pressed="true"] {
      background: var(--c-accent-soft) !important;
      color: var(--c-accent) !important;
    }
    .body {
      grid-column: 2;
    }
    .body > :global(section) {
      scroll-margin-top: var(--sp-3);
    }
  }
</style>
