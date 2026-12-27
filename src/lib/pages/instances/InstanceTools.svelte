<script lang="ts">
  // Over the instances' cards: search, order, favourites and groups, and how many there are.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import { groupsOf, SORTS, type Filter } from "./order";

  let {
    filter = $bindable(),
    count,
    children,
  }: {
    filter: Filter;
    count: number;
    /** What stands at the end of the row. */
    children: Snippet;
  } = $props();

  const groups = $derived(groupsOf(app.instances));
  const LABELS = {
    recent: "instances.sortRecent",
    name: "instances.sortName",
    version: "instances.sortVersion",
    created: "instances.sortCreated",
  } as const;
</script>

<div class="tools">
  <label class="search">
    <Icon name="search" size={16} />
    <input
      class="input"
      bind:value={filter.query}
      data-page-search
      placeholder={t("instances.search")}
      aria-label={t("instances.search")}
    />
  </label>
  <select class="select sort" bind:value={filter.sort} aria-label={t("mods.sort")}>
    {#each SORTS as s (s)}<option value={s}>{t(LABELS[s])}</option>{/each}
  </select>
  {#if groups.length || app.instances.some((i) => i.favorite)}
    <div class="groups">
      <button
        class="chip"
        aria-pressed={filter.group === null && !filter.favoritesOnly}
        onclick={() => ((filter.group = null), (filter.favoritesOnly = false))}
        >{t("instances.allGroups")}</button
      >
      <button
        class="chip fav"
        aria-pressed={filter.favoritesOnly}
        onclick={() => (filter.favoritesOnly = !filter.favoritesOnly)}
        ><Icon name="star" size={14} />{t("instances.favorites")}</button
      >
      {#each groups as g (g)}
        <button class="chip" aria-pressed={filter.group === g} onclick={() => (filter.group = g)}>{g}</button>
      {/each}
    </div>
  {/if}
  <span class="grow"></span>
  <span class="count">{t("instances.count", { n: count })}</span>
  {@render children()}
</div>

<style>
  .tools {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
  }
  .search {
    position: relative;
    display: flex;
    align-items: center;
    width: min(16rem, 100%);
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.7rem;
  }
  .search .input {
    padding-left: 2.2rem;
  }
  .sort {
    width: auto;
  }
  .groups {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  .fav {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  .fav[aria-pressed="true"] {
    color: var(--c-warning);
  }
  .fav[aria-pressed="true"] :global(svg) {
    fill: currentColor;
  }
  .count {
    font-size: 0.85rem;
    color: var(--c-text-muted);
  }
</style>
