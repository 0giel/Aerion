<script lang="ts">
  // The results one under another, easy to read: a big icon, what it does and what kind it is. Only
  // the seen ones are on the page. A click shows a project beside them, the button installs it
  // without looking first. Arrow keys go through them. A very wide window has more columns.
  import Icon from "../../components/Icon.svelte";
  import VirtualList from "../../components/VirtualList.svelte";
  import { categoryName } from "../../categories";
  import { flagText } from "../../flaggedInstall";
  import { flagForProject } from "../../flaggedMods";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";
  import { providerImg, type ProjectSummary } from "../../api";
  import { formatNumber, formatRelative, t } from "../../i18n/index.svelte";
  import { keyOf, type Catalog } from "./catalog.svelte";
  import type { Installs } from "./installs.svelte";

  let {
    catalog,
    installs,
    chosen,
    onchoose,
    onopen,
  }: {
    catalog: Catalog;
    installs: Installs;
    /** The key of the one shown beside. */
    chosen: string | undefined;
    onchoose: (p: ProjectSummary) => void;
    /** Everything about it: a double click. */
    onopen: (p: ProjectSummary) => void;
  } = $props();

  /** The least width of a project beside another and the height of a row with its gap, in rem. */
  const [WIDE, TALL] = [44, 8.4];
  const KINDS_SHOWN = 4;
  /** Modrinth lists other loaders and server software among the categories. */
  const LOADERS =
    "babric bta-babric bukkit bungeecord datapack folia geyser java-agent legacy-fabric liteloader modloader nilloader ornithe paper purpur rift spigot sponge velocity waterfall".split(
      " ",
    );
  const kindsOf = (p: ProjectSummary) =>
    p.categories.filter((c) => !LOADERS.includes(c.toLowerCase())).slice(0, KINDS_SHOWN);
  let width = $state(0);
  let height = $state(0);
  let viewport = $state<HTMLDivElement>();
  const rem = $derived(width ? remPx() : 16);
  const cols = $derived(Math.max(1, Math.floor(width / (WIDE * rem))));
  const rows = $derived(
    Array.from({ length: Math.ceil(catalog.hits.length / cols) }, (_, i) =>
      catalog.hits.slice(i * cols, (i + 1) * cols),
    ),
  );

  // A big window shows more than one page of results: without this it could not be scrolled for more.
  $effect(() => {
    if (height && rows.length * TALL * rem < height + 2 * TALL * rem) catalog.more();
  });
  // Something else is looked for: from the top again.
  $effect(() => {
    void catalog.hits[0];
    viewport?.scrollTo({ top: 0 });
  });

  function keys(e: KeyboardEvent) {
    const step = { ArrowRight: 1, ArrowLeft: -1, ArrowDown: cols, ArrowUp: -cols }[e.key];
    if (!step || !viewport) return;
    e.preventDefault();
    const to = catalog.hits.findIndex((p) => keyOf(p) === chosen) + step;
    const next = catalog.hits[to];
    if (!next) return;
    onchoose(next);
    const top = Math.floor(to / cols) * TALL * rem;
    if (top < viewport.scrollTop) viewport.scrollTo({ top });
    const past = top + TALL * rem - viewport.clientHeight;
    if (past > viewport.scrollTop) viewport.scrollTo({ top: past });
  }
</script>

{#snippet hit(p: ProjectSummary)}
  {@const flag = flagForProject(p.slug, catalog.target?.gameVersion)}
  {@const has = installs.has(p)}
  {@const label = `${p.title}: ${installs.label()}`}
  <div class="mod" class:chosen={keyOf(p) === chosen}>
    <button
      class="show"
      aria-label={p.title}
      aria-pressed={keyOf(p) === chosen}
      onclick={() => onchoose(p)}
      ondblclick={() => onopen(p)}
    ></button>
    {#if p.iconUrl}<img src={providerImg(p.provider, p.iconUrl)} alt="" loading="lazy" />
    {:else}<span class="none"><Icon name="package" size={34} /></span>{/if}
    <div class="text">
      <div class="title">
        <span class="name truncate">{p.title}</span>
        <span class="by truncate">{t("mods.byAuthor", { author: p.author })}</span>
      </div>
      <p>{p.description}</p>
      <div class="kinds">
        {#if flag}<span class="flag" title={flagText(flag)}
            ><Icon name="alert" size={13} />{t("flagged.badge")}</span
          >{/if}
        {#each kindsOf(p) as c (c)}<span>{categoryName(c)}</span>{/each}
        {#if catalog.source === "both"}<span>{p.provider === "modrinth" ? "Modrinth" : "CurseForge"}</span
          >{/if}
      </div>
    </div>
    <div class="end">
      <span class="fact"><Icon name="download" size={15} />{formatNumber(p.downloads, true)}</span>
      {#if p.updated}<span class="fact"><Icon name="clock" size={15} />{formatRelative(p.updated)}</span>{/if}
      {#if has}
        <span class="has"><Icon name="check" size={15} />{t("common.installed")}</span>
      {:else}
        <button
          class="btn sm add"
          disabled={installs.isBusy(p)}
          title={label}
          aria-label={label}
          onclick={() => installs.install(p)}
          >{#if installs.isBusy(p)}<span class="spinner sm"></span>{:else}<Icon
              name="plus"
              size={15}
            />{/if}{t("common.install")}</button
        >
      {/if}
    </div>
  </div>
{/snippet}

<!-- svelte-ignore a11y_no_static_element_interactions (the buttons inside have the focus) -->
<div
  class="rows"
  bind:clientWidth={width}
  bind:clientHeight={height}
  onkeydown={keys}
  {@attach enter({ of: catalog.kind, y: 8 })}
>
  {#if width}
    <VirtualList items={rows} rowHeight={TALL * rem} onend={() => catalog.more()} bind:viewport>
      {#snippet row(found: ProjectSummary[])}
        <div class="line" style:--cols={cols}>
          {#each found as p (keyOf(p))}{@render hit(p)}{/each}
        </div>
      {/snippet}
    </VirtualList>
  {/if}
</div>

<style>
  .rows {
    flex: 1;
    min-height: 0;
    mask-image: linear-gradient(#000 calc(100% - var(--sp-4)), transparent);
  }
  .line {
    display: grid;
    width: 100%;
    grid-template-columns: repeat(var(--cols), minmax(0, 1fr));
    gap: var(--sp-2);
    height: calc(100% - var(--sp-2));
    /* The scrollbar beside them, not over them. */
    padding-right: var(--sp-3);
  }
  .mod {
    position: relative;
    display: flex;
    align-items: center;
    gap: var(--sp-4);
    min-width: 0;
    padding: 0 var(--sp-4) 0 0.9rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    transition: background var(--dur) var(--ease);
  }
  .mod:hover {
    background: var(--c-surface-2);
  }
  .mod.chosen {
    background: color-mix(in srgb, var(--c-accent) 13%, var(--c-surface));
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  /* The whole row is the button; only the install button stands over it. */
  .show {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: inherit;
    background: none;
    cursor: pointer;
  }
  img,
  .none {
    flex: none;
    width: 6rem;
    height: 6rem;
    border-radius: var(--r-lg);
    background: var(--c-surface-3);
    object-fit: cover;
  }
  .none {
    display: grid;
    place-items: center;
    color: var(--c-text-faint);
  }
  img,
  .none,
  .text,
  .fact,
  .has {
    pointer-events: none;
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.35rem;
    min-width: 0;
  }
  .title {
    display: flex;
    align-items: baseline;
    gap: 0.6rem;
    min-width: 0;
  }
  .name {
    flex: 0 1 auto;
    font-size: 1.25rem;
    font-weight: 680;
    line-height: 1.3;
  }
  .by {
    flex: 1 1 0;
    font-size: 0.92rem;
    color: var(--c-text-muted);
  }
  p {
    display: -webkit-box;
    margin: 0;
    max-width: 80ch;
    line-height: 1.35;
    color: var(--c-text-muted);
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    overflow: hidden;
  }
  /* One line; what doesn't fit is out of sight as a whole, not cut mid-word. */
  .kinds {
    display: flex;
    flex-wrap: wrap;
    gap: 0.4rem;
    height: 1.55rem;
    overflow: hidden;
  }
  .kinds span {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    height: 1.55rem;
    padding: 0 0.6rem;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    font-size: 0.8rem;
    color: var(--c-text-muted);
    white-space: nowrap;
  }
  .kinds span::first-letter {
    text-transform: uppercase;
  }
  .kinds .flag {
    background: color-mix(in srgb, var(--c-warning) 16%, transparent);
    font-weight: 600;
    color: var(--c-warning);
  }
  .end {
    display: flex;
    flex: none;
    flex-direction: column;
    align-items: flex-end;
    gap: 0.35rem;
    font-size: 0.92rem;
    white-space: nowrap;
  }
  .fact,
  .has {
    display: inline-flex;
    align-items: center;
    gap: 0.4rem;
    color: var(--c-text-muted);
  }
  .has {
    height: 2rem;
    font-weight: 650;
    color: var(--c-success);
  }
  .add {
    position: relative;
    margin-top: 0.1rem;
  }
</style>
