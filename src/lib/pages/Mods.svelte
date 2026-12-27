<script lang="ts">
  // The Mods page: what is found as tiles, and beside them the chosen one with its pictures, what it
  // does and a big Install. Looking for things is in mods/catalog.svelte.ts, installing them in
  // mods/installs.svelte.ts.
  import Icon from "../components/Icon.svelte";
  import InstallPlanModal from "./mods/InstallPlanModal.svelte";
  import ModFilters from "./mods/ModFilters.svelte";
  import ModPreview from "./mods/ModPreview.svelte";
  import ModTiles from "./mods/ModTiles.svelte";
  import ProjectView from "./mods/ProjectView.svelte";
  import { Catalog, keyOf } from "./mods/catalog.svelte";
  import { Installs } from "./mods/installs.svelte";
  import { router } from "../stores/router.svelte";
  import type { ProjectSummary } from "../api";
  import { t } from "../i18n/index.svelte";

  const catalog = new Catalog();
  const installs = new Installs(catalog);

  let chosen = $state<string>();
  /** The one shown beside: the first of the results until another is chosen. */
  const project = $derived(catalog.hits.find((p) => keyOf(p) === chosen) ?? catalog.hits[0]);
  /** Everything about a project (all pictures, versions, links) opens over the page. */
  let opened = $state.raw<ProjectSummary | null>(null);
  const plan = $derived(installs.planFor);
</script>

<div class="page enters">
  <ModFilters {catalog} />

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

  <div class="cols">
    {#if project}
      <ModTiles
        {catalog}
        {installs}
        chosen={keyOf(project)}
        onchoose={(p) => (chosen = keyOf(p))}
        onopen={(p) => (opened = p)}
      />
      <ModPreview {project} {catalog} {installs} onopen={() => (opened = project)} />
    {:else if catalog.loading}
      <div class="skeleton"></div>
      <div class="skeleton"></div>
    {:else if !catalog.error}
      <div class="empty">
        <Icon name="search" size={32} />
        <p>{t("mods.noResults")}</p>
      </div>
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
  /* The tiles and the preview have use for all of a wide window. */
  .page {
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
  }
  .cols {
    display: grid;
    flex: 1;
    grid-template-columns: minmax(0, 1fr) clamp(18rem, 27vw, 42rem);
    grid-template-rows: minmax(0, 1fr);
    gap: var(--sp-4);
    min-height: 0;
  }
  .skeleton {
    border-radius: var(--r-lg);
  }
  .empty {
    grid-column: 1 / -1;
    align-self: center;
  }
</style>
