<script lang="ts">
  // The results as tiles in rows, only the seen ones on the page. A click shows a project beside
  // them, the plus installs it without looking first. Arrow keys go through them.
  import Icon from "../../components/Icon.svelte";
  import VirtualList from "../../components/VirtualList.svelte";
  import { flagText } from "../../flaggedInstall";
  import { flagForProject } from "../../flaggedMods";
  import { remPx } from "../../rem";
  import { providerImg, type ProjectSummary } from "../../api";
  import { formatNumber, t } from "../../i18n/index.svelte";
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

  /** The least width of a tile and the height of a row with its gap, in rem. */
  const [WIDE, TALL] = [17.5, 5];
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

{#snippet tile(p: ProjectSummary)}
  {@const flag = flagForProject(p.slug, catalog.target?.gameVersion)}
  {@const has = installs.has(p)}
  <div class="mod" class:chosen={keyOf(p) === chosen}>
    <button
      class="show"
      aria-pressed={keyOf(p) === chosen}
      onclick={() => onchoose(p)}
      ondblclick={() => onopen(p)}
    >
      {#if p.iconUrl}<img src={providerImg(p.provider, p.iconUrl)} alt="" loading="lazy" />
      {:else}<span class="none"><Icon name="package" size={22} /></span>{/if}
      <span class="text">
        <span class="name truncate" title={p.title}>{p.title}</span>
        <span class="sub truncate">
          {#if flag}<span class="flag" title={flagText(flag)}
              ><Icon name="alert" size={12} />{t("flagged.badge")}</span
            >
          {:else if has}<span class="has"><Icon name="check" size={12} />{t("common.installed")}</span>
          {:else}<Icon name="download" size={12} />{formatNumber(p.downloads, true)}{/if}
          {#if catalog.source === "both"}· {p.provider === "modrinth" ? "Modrinth" : "CurseForge"}{/if}
        </span>
      </span>
    </button>
    {#if !has}
      {@const label = `${p.title}: ${installs.label()}`}
      <button
        class="icon-btn add"
        disabled={installs.isBusy(p)}
        title={label}
        aria-label={label}
        onclick={() => installs.install(p)}
        >{#if installs.isBusy(p)}<span class="spinner sm"></span>{:else}<Icon
            name="plus"
            size={17}
          />{/if}</button
      >
    {/if}
  </div>
{/snippet}

<!-- svelte-ignore a11y_no_static_element_interactions (the tiles inside have the focus) -->
<div class="tiles" bind:clientWidth={width} bind:clientHeight={height} onkeydown={keys}>
  {#if width}
    <VirtualList items={rows} rowHeight={TALL * rem} onend={() => catalog.more()} bind:viewport>
      {#snippet row(found: ProjectSummary[])}
        <div class="line" style:--cols={cols}>
          {#each found as p (keyOf(p))}{@render tile(p)}{/each}
        </div>
      {/snippet}
    </VirtualList>
  {/if}
</div>

<style>
  .tiles {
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
    /* The scrollbar beside the tiles, not over them. */
    padding-right: var(--sp-3);
  }
  .mod {
    display: flex;
    align-items: center;
    min-width: 0;
    padding-right: 0.6rem;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 74%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    transition: background var(--dur) var(--ease);
  }
  .mod:hover {
    background: var(--c-hover);
  }
  .mod.chosen {
    background: color-mix(in srgb, var(--c-accent) 16%, var(--c-surface));
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  .show {
    display: flex;
    flex: 1;
    align-items: center;
    gap: 0.75rem;
    min-width: 0;
    height: 100%;
    padding: 0 0.4rem 0 0.7rem;
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  img,
  .none {
    flex: none;
    width: 3rem;
    height: 3rem;
    border-radius: var(--r-md);
    background: var(--c-surface-3);
    object-fit: cover;
  }
  .none {
    display: grid;
    place-items: center;
    color: var(--c-text-faint);
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.4;
  }
  .name {
    font-weight: 620;
  }
  .sub {
    display: flex;
    align-items: center;
    gap: 0.3rem;
    font-size: 0.82rem;
    color: var(--c-text-muted);
  }
  .has,
  .flag {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  .has {
    font-weight: 600;
    color: var(--c-success);
  }
  .flag {
    font-weight: 600;
    color: var(--c-warning);
  }
  .add {
    flex: none;
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
    color: var(--c-accent);
  }
  .add:hover:not(:disabled) {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
</style>
