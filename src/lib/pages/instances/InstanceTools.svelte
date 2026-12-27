<script lang="ts">
  // Beside the page's title: search, order, all of them in rows or not, favourites and
  // groups.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import { groupsOf, SORTS, type Filter } from "./order";

  let {
    filter = $bindable(),
    rows = $bindable(),
    count,
  }: { filter: Filter; /** The covers stand in rows. */ rows: boolean; count: number } = $props();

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
  <button class="chip rows" aria-pressed={rows} title={t("instances.showAll")} onclick={() => (rows = !rows)}
    ><Icon name="grid" size={14} />{t("instances.grid")}</button
  >
  <span class="count">{t("instances.count", { n: count })}</span>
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
</div>

<style>
  .tools {
    display: flex;
    flex: 1 1 30rem;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  .search {
    position: relative;
    display: flex;
    flex: 0 1 20rem;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.7rem;
  }
  .search .input {
    width: 100%;
    padding-left: 2.2rem;
  }
  /* No room beside the title and the page's buttons: a line of their own under them. */
  @media (max-width: 1320px) {
    .tools {
      order: 1;
      flex-basis: 100%;
    }
  }
  /* Quiet: words with an arrow, not another field. */
  .sort {
    width: auto;
    height: auto;
    min-height: 0;
    padding-block: 0.25rem;
    padding-left: 0.4rem;
    border-color: transparent;
    background-color: transparent;
    box-shadow: none;
    font-size: 0.85rem;
    color: var(--c-text-muted);
  }
  .groups {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  .count {
    font-size: 0.85rem;
    color: var(--c-text-faint);
  }
  .rows,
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
</style>
