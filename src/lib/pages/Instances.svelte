<script lang="ts">
  // The Instances page: every instance in a list on the left, the chosen one beside it. Built like
  // an instance's own page, so opening one feels like going one step further in. Looking around
  // here doesn't change what the Start page plays.
  import Icon from "../components/Icon.svelte";
  import ImportMenu from "./instances/ImportMenu.svelte";
  import InstanceList from "./instances/InstanceList.svelte";
  import InstanceMenu, { menuAt, type OpenMenu } from "./instances/InstanceMenu.svelte";
  import InstancePanel from "./instances/InstancePanel.svelte";
  import InstanceTools from "./instances/InstanceTools.svelte";
  import { arrange, type Filter } from "./instances/order";
  import { app } from "../stores/app.svelte";
  import { followPlaces, places } from "../stores/places.svelte";
  import { ui } from "../stores/ui.svelte";
  import type { Instance } from "../api";
  import { t } from "../i18n/index.svelte";

  followPlaces();

  let filter = $state<Filter>({ query: "", sort: "recent", group: null, favoritesOnly: false });
  const worldNames = (id: string) =>
    places
      .of(id)
      .map((p) => p.name)
      .join(" ");
  const list = $derived(arrange(app.instances, filter, worldNames));

  let chosen = $state<string | null>(app.lastInstance?.id ?? null);
  // A search may hide the chosen one: then the first that is left, or the same when none is.
  const inst = $derived(
    list.find((i) => i.id === chosen) ??
      list[0] ??
      app.instances.find((i) => i.id === chosen) ??
      app.instances[0],
  );

  let menu = $state<OpenMenu | null>(null);
  const openMenu = (e: MouseEvent, of: Instance) => (menu = menuAt(e, of));

  /** Mod updates waiting in instances that aren't running. */
  const updatable = $derived(
    Object.entries(app.contentUpdates).reduce((n, [id, c]) => n + (app.running[id] ? 0 : c), 0),
  );
</script>

<div class="page enters" class:panes={app.instances.length > 0}>
  <header class="page-header">
    <h1 class="grow">{t("instances.title")}</h1>
    {#if updatable}
      <button class="btn" onclick={() => (ui.updateAllOpen = true)}
        ><Icon name="arrowUp" size={16} />{t("updateAll.button", { n: updatable })}</button
      >
    {/if}
    <ImportMenu />
    <button class="btn primary" onclick={() => (ui.newInstanceOpen = true)}
      ><Icon name="plus" size={16} />{t("instances.new")}</button
    >
  </header>

  {#if !inst}
    <div class="empty card">
      <Icon name="grid" size={40} />
      <h3>{t("instances.empty")}</h3>
      <p class="muted">{t("instances.emptyHint")}</p>
      <button class="btn primary" onclick={() => (ui.newInstanceOpen = true)}
        ><Icon name="plus" size={16} />{t("instances.new")}</button
      >
    </div>
  {:else}
    <div class="cols">
      <div class="side">
        <InstanceTools bind:filter count={list.length} />
        <InstanceList {list} chosen={inst.id} onchoose={(id) => (chosen = id)} onmenu={openMenu} />
      </div>
      <div class="main"><InstancePanel {inst} onmenu={openMenu} /></div>
    </div>
  {/if}
</div>

<InstanceMenu bind:menu />

<style>
  /* Two panes have use for all of a wide window. */
  .panes {
    --page-w: 240rem;
    --side-w: clamp(17rem, 13vw, 26rem);
  }
  .cols {
    display: grid;
    flex: 1;
    grid-template-columns: var(--side-w) minmax(0, 1fr);
    gap: var(--sp-5);
    min-height: 0;
  }
  .side {
    display: flex;
    flex-direction: column;
    min-height: 0;
  }
  /* The scrollbar beside the panel, not over it. */
  .main {
    min-width: 0;
    min-height: 0;
    margin-right: calc(-1 * var(--sp-4));
    padding: 0 var(--sp-4) var(--sp-4) 0;
    overflow: auto;
  }
</style>
