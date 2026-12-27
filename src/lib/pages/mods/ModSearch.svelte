<script lang="ts">
  // Over the results: the search, the order and how many were found.
  import Icon from "../../components/Icon.svelte";
  import type { SortOrder } from "../../api";
  import { i18n, t } from "../../i18n/index.svelte";
  import type { Catalog } from "./catalog.svelte";

  let {
    catalog,
    filters = $bindable(),
  }: {
    catalog: Catalog;
    /** Whether the filters are open; undefined where they are always in sight. */
    filters: boolean | undefined;
  } = $props();

  const SORTS: [SortOrder, string][] = [
    ["relevance", "mods.sortRelevance"],
    ["downloads", "mods.sortDownloads"],
    ["updated", "mods.sortUpdated"],
    ["newest", "mods.sortNewest"],
  ];
  const kindName = $derived(t(`mods.kinds.${catalog.kind}`));
  // German nouns keep their capital letter.
  const hint = $derived(t("mods.search", { kind: i18n.locale === "de" ? kindName : kindName.toLowerCase() }));
</script>

<label class="search">
  <Icon name="search" size={18} />
  <input class="input" bind:value={catalog.query} data-page-search placeholder={hint} aria-label={hint} />
</label>
<div class="line">
  {#if filters !== undefined}
    <button class="btn sm" aria-pressed={filters} onclick={() => (filters = !filters)}
      ><Icon name="filter" size={14} />{t("mods.filters")}{#if catalog.categories.length}
        ({catalog.categories.length}){/if}</button
    >
  {/if}
  <select class="select quiet" bind:value={catalog.sort} aria-label={t("mods.sort")}>
    {#each SORTS as [value, label] (value)}<option {value}>{t(label)}</option>{/each}
  </select>
  {#if catalog.hits.length}<span class="count">{t("mods.results", { n: catalog.total })}</span>{/if}
</div>

<style>
  .search {
    position: relative;
    display: flex;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.9rem;
  }
  .search .input {
    height: 2.9rem;
    padding-left: 2.7rem;
    font-size: 1.02rem;
  }
  .line {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
  }
  .count {
    margin-left: auto;
    padding-right: var(--sp-3);
    font-size: 0.88rem;
    color: var(--c-text-muted);
  }
</style>
