<script lang="ts" module>
  // The page shown last, so Settings opens where it was left (kept while the launcher runs).
  let last = "general";
</script>

<script lang="ts">
  // The Settings page: a menu of pages in three groups (launcher, game, other); a click shows that
  // one page. Each page is its own component in ./settings/.
  import Icon from "../components/Icon.svelte";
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
  import { tick } from "svelte";
  import { loadDefaults } from "./settings/defaults.svelte";

  const s = $derived(app.settings as Settings);
  // Shared by Data (an import refills them) and Advanced (where they are typed).
  let proxy = $state(app.settings?.proxy ?? "");
  let clientId = $state(app.settings?.msaClientId ?? "");
  let galleryOpen = $state(false);
  let sharedKeysOpen = $state(false);

  const groups: { id: string; pages: [string, string][] }[] = [
    {
      id: "launcher",
      pages: [
        ["general", "settings"],
        ["appearance", "palette"],
        ["performance", "cpu"],
        ["updates", "refresh"],
      ],
    },
    {
      id: "game",
      pages: [
        ["java", "coffee"],
        ["game", "play"],
        ["ingame", "sliders"],
        ["mods", "package"],
      ],
    },
    {
      id: "other",
      pages: [
        ["data", "database"],
        ["advanced", "wrench"],
        ["about", "info"],
      ],
    },
  ];
  const ids = groups.flatMap((g) => g.pages.map(([id]) => id));

  let current = $state(last);
  let pageEl = $state<HTMLElement>();
  function show(id: string) {
    query = "";
    current = last = id;
    pageEl?.scrollTo({ top: 0 });
  }
  loadDefaults();

  // Search: every page at once, each cut down to the rows that match (with their controls, so a
  // setting can be changed right there). Polish letters may be typed or not ("jezyk" finds "Język").
  let query = $state("");
  let bodyEl = $state<HTMLElement>();
  let found = $state(1);
  const plain = (v: string) =>
    v
      .toLowerCase()
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/ł/g, "l");
  const words = (el: Element) =>
    plain(
      [
        el.textContent,
        ...[...el.querySelectorAll("[aria-label],[placeholder]")].map(
          (c) => `${c.getAttribute("aria-label") ?? ""} ${c.getAttribute("placeholder") ?? ""}`,
        ),
      ].join(" "),
    );
  /**
   * Whether a block of a page matches. A block holding several settings (each marked
   * `data-search-row`, e.g. the menu choices beside their preview) shows only the matching ones;
   * a folded block (`<details>`) opens when something inside it matches.
   */
  function matches(el: HTMLElement, q: string): boolean {
    const rows = [...el.querySelectorAll<HTMLElement>("[data-search-row]")];
    const head = el.querySelector(":scope > summary");
    let hit: boolean;
    if (!rows.length || (head && words(head).includes(q))) {
      for (const r of rows) r.style.display = "";
      hit = words(el).includes(q);
    } else {
      hit = false;
      for (const r of rows) {
        const h = words(r).includes(q);
        r.style.display = h ? "" : "none";
        hit ||= h;
      }
    }
    if (hit && el instanceof HTMLDetailsElement) el.open = true;
    return hit;
  }
  function filter(q: string) {
    if (!bodyEl) return;
    let total = 0;
    for (const card of bodyEl.querySelectorAll<HTMLElement>(":scope > *")) {
      const whole = plain(card.querySelector("h2")?.textContent ?? "").includes(q);
      let hits = 0;
      for (const el of card.children as HTMLCollectionOf<HTMLElement>) {
        if (el.tagName === "H2") continue;
        // The small headings only make sense with their whole page.
        const hit = el.tagName === "H3" ? whole : whole || matches(el, q);
        el.style.display = hit ? "" : "none";
        if (hit && el.tagName !== "H3") hits++;
      }
      card.style.display = hits ? "" : "none";
      total += hits;
    }
    found = total;
  }
  $effect(() => {
    const q = plain(query.trim());
    // Again after a change, since a row drawn anew comes back without being cut.
    void app.settings;
    if (q) void tick().then(() => filter(q));
  });
  // Opened for one page (e.g. from the status bar's synced-folder warning).
  $effect(() => {
    const sec = router.params.section;
    if (sec && ids.includes(sec)) show(sec);
  });
</script>

<div class="page settings" bind:this={pageEl}>
  <div class="frame">
    <header class="page-header"><h1>{t("settings.title")}</h1></header>
    <nav class="toc" aria-label={t("settings.title")}>
      <label class="search">
        <Icon name="search" size={15} />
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
      {#each groups as g (g.id)}
        <div class="group">
          <span class="group-name">{t(`settings.groups.${g.id}`)}</span>
          <div class="items">
            {#each g.pages as [id, icon] (id)}<button
                class="chip"
                aria-pressed={!query && current === id}
                onclick={() => show(id)}
                ><Icon name={icon} size={15} /><span>{t(`settings.sections.${id}`)}</span></button
              >{/each}
          </div>
        </div>
      {/each}
    </nav>
    {#if s}
      {#if query.trim()}
        <div class="col gap-4 body" bind:this={bodyEl}>
          <GeneralSection />
          <AppearanceSection bind:galleryOpen />
          <PerformanceSection />
          <UpdatesSection />
          <JavaSection />
          <GameSection bind:sharedKeysOpen />
          <InGameSection />
          <ModsSection />
          <DataSection bind:proxy bind:clientId />
          <AdvancedSection bind:proxy bind:clientId />
          <AboutSection />
        </div>
        {#if !found}<p class="muted">{t("settings.searchNone")}</p>{/if}
      {:else}
        <div class="col gap-4 body">
          {#if current === "general"}<GeneralSection />
          {:else if current === "appearance"}<AppearanceSection bind:galleryOpen />
          {:else if current === "performance"}<PerformanceSection />
          {:else if current === "updates"}<UpdatesSection />
          {:else if current === "java"}<JavaSection />
          {:else if current === "game"}<GameSection bind:sharedKeysOpen />
          {:else if current === "ingame"}<InGameSection />
          {:else if current === "mods"}<ModsSection />
          {:else if current === "data"}<DataSection bind:proxy bind:clientId />
          {:else if current === "advanced"}<AdvancedSection bind:proxy bind:clientId />
          {:else}<AboutSection />{/if}
        </div>
      {/if}
    {/if}
  </div>
</div>
<ThemeGalleryModal bind:open={galleryOpen} />
<KeybindEditor bind:open={sharedKeysOpen} instanceId={null} title={t("keybinds.sharedTitle")} />

<style>
  .search {
    display: flex;
    align-items: center;
    gap: 0.45rem;
    margin-bottom: var(--sp-2);
    padding: 0.4rem 0.6rem;
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
    color: var(--c-text-faint);
  }
  .search:focus-within {
    border-color: var(--c-accent);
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
  /* Narrow: the groups side by side, their pages as chips. */
  .toc .group {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
  }
  .toc .items {
    display: flex;
    flex-wrap: wrap;
    gap: 2px;
  }
  .toc {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
  }
  .group-name {
    min-width: 5rem;
    font-size: 0.68rem;
    font-weight: 650;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--c-text-faint, var(--c-text-muted));
  }
  .toc .chip {
    gap: 0.45rem;
  }
  /* A page's small headings ("Theme", "Style"…) and the space above each but the first. */
  .settings :global(.set-sub) {
    margin: var(--sp-3) 0 calc(-1 * var(--sp-1));
    padding-top: var(--sp-3);
    border-top: 1px solid var(--c-border);
    font-size: 0.7rem;
    font-weight: 650;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--c-text-muted);
  }
  .settings :global(.set-line) {
    width: 100%;
    margin: var(--sp-2) 0 0;
    border: 0;
    border-top: 1px solid var(--c-border);
  }
  /* A list beside its name, like a switch, instead of under it across the whole card. */
  .settings :global(.field.inline) {
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2) var(--sp-4);
  }
  /* A row's name takes the room, so its "put the default back" sits by the control. */
  .settings :global(.field.inline > label) {
    flex: 1;
  }
  .settings :global(.label-row) {
    display: flex;
    align-items: center;
    gap: 0.25rem;
    min-height: 1.6rem;
  }
  .settings :global(.field.inline .select) {
    width: min(18rem, 100%);
  }
  .settings :global(h2 + .set-sub) {
    margin-top: 0;
    padding-top: 0;
    border-top: 0;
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
      gap: var(--sp-3);
      margin: calc(var(--control-h) + var(--sp-4)) 0 0;
    }
    .toc .group {
      flex-direction: column;
      align-items: stretch;
      gap: 2px;
    }
    .toc .items {
      flex-direction: column;
    }
    .group-name {
      padding: 0 0.7rem 0.2rem;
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
  }

  /* "Sky" pages: the title where every page has it, the sections as the plain column an instance's
     page has, the settings over the rest of the page. */
  :global(:root[data-pages="sky"]) .frame,
  :global(:root[data-pages="sky"]) .body {
    max-width: none;
  }
  :global(:root[data-pages="sky"]) .settings :global(.set-sub),
  :global(:root[data-pages="sky"]) .group-name {
    font-size: 0.82rem;
    letter-spacing: 0;
    text-transform: none;
  }
  @container (min-width: 64rem) {
    :global(:root[data-pages="sky"]) .frame {
      display: grid;
      grid-template-columns: var(--side-w) minmax(0, 1fr);
      grid-template-rows: auto 1fr;
      justify-content: start;
    }
    :global(:root[data-pages="sky"]) .page-header {
      grid-column: 1 / -1;
      grid-row: 1;
    }
    :global(:root[data-pages="sky"]) .toc {
      grid-row: 2;
      max-height: calc(100vh - var(--titlebar-h) - var(--dock-h, 0px) - var(--sp-5));
      margin-top: 0;
      padding: 0 0 var(--sp-3);
      overflow: auto;
      border: 0 !important;
      background: none !important;
      box-shadow: none !important;
      scrollbar-width: none;
    }
    :global(:root[data-pages="sky"]) .body {
      grid-row: 2;
    }
    :global(:root[data-pages="sky"]) .toc .chip[aria-pressed="true"] {
      background: color-mix(in srgb, var(--c-text) 10%, transparent) !important;
      color: var(--c-text) !important;
    }
    :global(:root[data-pages="sky"]) .toc .chip[aria-pressed="true"] :global(.icon) {
      color: var(--c-accent);
    }
  }
</style>
