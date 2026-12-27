<script lang="ts">
  // The Mods page: filters on the left, what is found in the middle, and on the right the chosen one
  // with its pictures, what it does and a big Install. Looking for things is in mods/catalog.svelte.ts, installing them in
  // mods/installs.svelte.ts.
  import Icon from "../components/Icon.svelte";
  import InstallPlanModal from "./mods/InstallPlanModal.svelte";
  import ModFilters from "./mods/ModFilters.svelte";
  import ModPreview from "./mods/ModPreview.svelte";
  import ModRows from "./mods/ModRows.svelte";
  import ModSearch from "./mods/ModSearch.svelte";
  import ProjectView from "./mods/ProjectView.svelte";
  import { Catalog, keyOf } from "./mods/catalog.svelte";
  import { Installs } from "./mods/installs.svelte";
  import { router } from "../stores/router.svelte";
  import { remPx } from "../rem";
  import type { ContentKind, ProjectSummary } from "../api";
  import { t } from "../i18n/index.svelte";

  const KINDS: ContentKind[] = ["mod", "modpack", "resourcePack", "shader", "dataPack"];
  const catalog = new Catalog();
  const installs = new Installs(catalog);

  let chosen = $state<string>();
  /** The one shown beside: the first of the results until another is chosen. */
  const project = $derived(catalog.hits.find((p) => keyOf(p) === chosen) ?? catalog.hits[0]);
  /** Everything about a project (all pictures, versions, links) opens over the page. */
  let opened = $state.raw<ProjectSummary | null>(null);

  /** Under this many rem there is no room for three columns: the filters open in the preview's place. */
  const THREE = 76;
  let width = $state(0);
  const wide = $derived(!width || width >= THREE * remPx());
  let filters = $state(false);
  const plan = $derived(installs.planFor);
</script>

<div class="page enters">
  <header>
    <h1>{t("mods.title")}</h1>
    <div class="segmented" role="tablist">
      {#each KINDS as kind (kind)}
        <button role="tab" aria-selected={catalog.kind === kind} onclick={() => (catalog.kind = kind)}
          >{t(`mods.kinds.${kind}`)}</button
        >
      {/each}
    </div>
  </header>

  {#if catalog.needsKey}
    <div class="alert info">
      <Icon name="info" size={18} /><span class="grow">{t("mods.cfNoKey")}</span>
      <button class="btn sm" onclick={() => router.go("settings")}>{t("mods.openSettings")}</button>
      <button class="icon-btn sm" aria-label={t("common.close")} onclick={() => (catalog.needsKey = false)}
        ><Icon name="x" size={15} /></button
      >
    </div>
  {/if}
  {#if catalog.error}
    <div class="alert danger">
      <Icon name="alert" size={18} /><span class="grow">{catalog.error}</span>
      <button class="btn sm" onclick={() => catalog.search(!catalog.hits.length)}>{t("common.retry")}</button>
    </div>
  {/if}

  <div class="cols" class:wide bind:clientWidth={width}>
    {#if wide}<ModFilters {catalog} />{/if}
    <div class="found">
      <ModSearch {catalog} bind:filters={() => (wide ? undefined : filters), (open) => (filters = !!open)} />
      {#if project}
        <ModRows
          {catalog}
          {installs}
          chosen={keyOf(project)}
          onchoose={(p) => (chosen = keyOf(p))}
          onopen={(p) => (opened = p)}
        />
      {:else if catalog.loading}
        <div class="skeleton"></div>
      {:else if !catalog.error}
        <div class="empty">
          <Icon name="search" size={32} />
          <p>{t("mods.noResults")}</p>
        </div>
      {/if}
    </div>
    {#if !wide && filters}
      <ModFilters {catalog} />
    {:else if project}
      <ModPreview {project} {catalog} {installs} onopen={() => (opened = project)} />
    {/if}
  </div>
</div>

{#if plan && catalog.target}
  <InstallPlanModal
    summary={plan}
    instance={catalog.target}
    kind={catalog.kind}
    versionId={null}
    onclose={() => (installs.planFor = null)}
    ondone={() => {
      installs.add(keyOf(plan));
      installs.planFor = null;
    }}
  />
{/if}

{#if opened}
  <ProjectView
    summary={opened}
    target={catalog.kind === "modpack" ? null : catalog.target}
    kind={catalog.kind}
    installed={installs.has(opened)}
    onclose={() => (opened = null)}
    oninstalled={(key) => installs.add(key)}
  />
{/if}

<style>
  /* The results and the preview have use for all of a wide window. */
  .page {
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-4);
  }
  h1 {
    margin: 0;
  }
  .cols {
    --preview: clamp(17rem, 27vw, 42rem);
    display: grid;
    flex: 1;
    grid-template-columns: minmax(0, 1fr) var(--preview);
    grid-template-rows: minmax(0, 1fr);
    gap: var(--sp-4);
    min-height: 0;
  }
  .cols.wide {
    grid-template-columns: clamp(14rem, 14vw, 20rem) minmax(0, 1fr) var(--preview);
  }
  .found {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  .skeleton {
    flex: 1;
    border-radius: var(--r-lg);
  }
</style>
