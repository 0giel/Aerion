<script lang="ts">
  // The Instances page: all of them as covers on a shelf, and under it the chosen one with its
  // buttons and worlds. Looking around here doesn't change what the Start page plays.
  import Icon from "../components/Icon.svelte";
  import ImportMenu from "./instances/ImportMenu.svelte";
  import InstanceMenu, { menuAt, type OpenMenu } from "./instances/InstanceMenu.svelte";
  import InstanceCovers from "./instances/InstanceCovers.svelte";
  import InstanceDetails from "./instances/InstanceDetails.svelte";
  import { MANY } from "./instances/covers";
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

  // One row of covers, or smaller ones in rows. Many stand in rows unless the player said otherwise.
  const ROWS = "aerion.instances.rows";
  let said = $state(localStorage.getItem(ROWS));
  const rows = $derived(said === null ? app.instances.length > MANY : said === "1");
  function setRows(on: boolean) {
    said = on ? "1" : "0";
    localStorage.setItem(ROWS, said);
  }

  let menu = $state<OpenMenu | null>(null);
  const openMenu = (e: MouseEvent, of: Instance) => (menu = menuAt(e, of));

  /** Mod updates waiting in instances that aren't running. */
  const updatable = $derived(
    Object.entries(app.contentUpdates).reduce((n, [id, c]) => n + (app.running[id] ? 0 : c), 0),
  );
</script>

<div class="page enters" class:panes={app.instances.length > 0}>
  <header class="page-header">
    <h1>
      {t("instances.title")}
      {#if inst}<small title={t("instances.count", { n: list.length })}>{list.length}</small>{/if}
    </h1>
    {#if inst}<InstanceTools bind:filter bind:rows={() => rows, setRows} />{/if}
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
    <InstanceCovers {list} chosen={inst.id} {rows} onchoose={(id) => (chosen = id)} onmenu={openMenu} />
    <InstanceDetails {inst} onmenu={openMenu} />
  {/if}
</div>

<InstanceMenu bind:menu />

<style>
  h1 {
    margin-right: auto;
  }
  /* How many are shown. */
  small {
    font-family: var(--font);
    font-size: 1.05rem;
    font-weight: 600;
    letter-spacing: 0;
    color: var(--c-text-muted);
  }
</style>
