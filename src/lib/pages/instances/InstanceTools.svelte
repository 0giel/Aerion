<script lang="ts">
  // Over the list of instances: search, order, how many there are, favourites and groups.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import { groupsOf, SORTS, type Filter } from "./order";

  let { filter = $bindable(), count }: { filter: Filter; count: number } = $props();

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
  <div class="line">
    <select class="select sort" bind:value={filter.sort} aria-label={t("mods.sort")}>
      {#each SORTS as s (s)}<option value={s}>{t(LABELS[s])}</option>{/each}
    </select>
    <span class="count">{t("instances.count", { n: count })}</span>
  </div>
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
    display: grid;
    gap: var(--sp-2);
    margin-bottom: var(--sp-3);
  }
  .search {
    position: relative;
    display: flex;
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
  .line {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2);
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
  .count {
    font-size: 0.85rem;
    color: var(--c-text-faint);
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
</style>
