<script lang="ts">
  // The top of the Mods page: what kind, the search and the instance it is for; under them the
  // categories, the order and the platform.
  import Icon from "../../components/Icon.svelte";
  import { categoryName } from "../../categories";
  import { app } from "../../stores/app.svelte";
  import type { ContentKind, ModSource, SortOrder } from "../../api";
  import { i18n, t } from "../../i18n/index.svelte";
  import type { Catalog } from "./catalog.svelte";

  let { catalog }: { catalog: Catalog } = $props();

  const KINDS: ContentKind[] = ["mod", "modpack", "resourcePack", "shader", "dataPack"];
  const SORTS: [SortOrder, string][] = [
    ["relevance", "mods.sortRelevance"],
    ["downloads", "mods.sortDownloads"],
    ["updated", "mods.sortUpdated"],
    ["newest", "mods.sortNewest"],
  ];
  const SOURCES: [ModSource, string][] = [
    ["modrinth", "mods.sourceModrinth"],
    ["curseforge", "mods.sourceCurseforge"],
    ["both", "mods.sourceBoth"],
  ];
  const kindName = $derived(t(`mods.kinds.${catalog.kind}`));
  // German nouns keep their capital letter.
  const hint = $derived(t("mods.search", { kind: i18n.locale === "de" ? kindName : kindName.toLowerCase() }));
  let open = $state(false);

  function pickSource(e: Event & { currentTarget: HTMLSelectElement }) {
    catalog.pickSource(e.currentTarget.value as ModSource);
    // Not taken without the key: the field says what is really searched.
    e.currentTarget.value = catalog.source;
  }
</script>

<header>
  <h1>{t("mods.title")}</h1>
  <div class="segmented" role="tablist">
    {#each KINDS as kind (kind)}
      <button role="tab" aria-selected={catalog.kind === kind} onclick={() => (catalog.kind = kind)}
        >{t(`mods.kinds.${kind}`)}</button
      >
    {/each}
  </div>
  <label class="search">
    <Icon name="search" size={16} />
    <input class="input" bind:value={catalog.query} data-page-search placeholder={hint} aria-label={hint} />
  </label>
  {#if catalog.kind !== "modpack"}
    <label class="target">
      <span>{t("mods.target")}</span>
      <select class="select" bind:value={catalog.targetId}>
        <option value="">{t("mods.noTarget")}</option>
        {#each app.instances as i (i.id)}<option value={i.id}
            >{i.name}{i.name.includes(i.gameVersion) ? "" : ` (${i.gameVersion})`}</option
          >{/each}
      </select>
    </label>
  {/if}
</header>

<div class="line">
  <!-- One row of categories until opened; the rest are a click away instead of off screen. -->
  <div class="cats" class:open>
    {#each catalog.allCategories.slice(0, 40) as c (c.id)}
      <button
        class="chip"
        aria-pressed={catalog.categories.includes(c.id)}
        onclick={() => catalog.toggleCategory(c.id)}>{categoryName(c.name)}</button
      >
    {/each}
  </div>
  <div class="end">
    {#if catalog.allCategories.length}
      <button class="btn sm ghost" aria-expanded={open} onclick={() => (open = !open)}
        >{t(open ? "mods.lessCategories" : "mods.moreCategories")}<Icon
          name={open ? "chevronUp" : "chevronDown"}
          size={14}
        /></button
      >
    {/if}
    <select class="select quiet" bind:value={catalog.sort} aria-label={t("mods.sort")}>
      {#each SORTS as [value, label] (value)}<option {value}>{t(label)}</option>{/each}
    </select>
    <select class="select quiet" value={catalog.source} onchange={pickSource} aria-label={t("mods.source")}>
      {#each SOURCES as [value, label] (value)}<option {value}>{t(label)}</option>{/each}
    </select>
  </div>
</div>

<style>
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  h1 {
    margin: 0;
  }
  .search {
    position: relative;
    display: flex;
    flex: 1 1 12rem;
    align-items: center;
    max-width: 30rem;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.75rem;
  }
  .search .input {
    padding-left: 2.3rem;
  }
  .target {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    margin-left: auto;
    font-size: 0.88rem;
    color: var(--c-text-muted);
    white-space: nowrap;
  }
  .target .select {
    width: auto;
    max-width: 15rem;
  }
  .line {
    display: flex;
    align-items: flex-start;
    gap: var(--sp-3);
  }
  .cats {
    display: flex;
    flex: 1;
    flex-wrap: wrap;
    gap: var(--sp-2);
    min-width: 0;
    max-height: 2rem;
    overflow: hidden;
  }
  .cats.open {
    max-height: none;
  }
  .end {
    display: flex;
    flex: none;
    align-items: center;
    gap: var(--sp-2);
  }
</style>
