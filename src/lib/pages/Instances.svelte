<script lang="ts">
  // The Instances page: the chosen instance on a big card, all of them as a row of picture cards
  // under it. Looking around here doesn't change what the Start page plays.
  import Icon from "../components/Icon.svelte";
  import ImportMenu from "./instances/ImportMenu.svelte";
  import InstanceHero from "./instances/InstanceHero.svelte";
  import InstanceMenu, { menuAt, type OpenMenu } from "./instances/InstanceMenu.svelte";
  import InstanceShelf from "./instances/InstanceShelf.svelte";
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

  /** All cards in rows; the page scrolls then. */
  let spread = $state(false);
  let moves = $state({ back: false, on: false });
  let shelf = $state<InstanceShelf>();

  /** Mod updates waiting in instances that aren't running. */
  const updatable = $derived(
    Object.entries(app.contentUpdates).reduce((n, [id, c]) => n + (app.running[id] ? 0 : c), 0),
  );
</script>

<div class="page" class:panes={app.instances.length > 0}>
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
    <div class="body" class:spread>
      <InstanceHero {inst} onmenu={openMenu} />
      <InstanceTools bind:filter count={list.length}>
        {#if !spread && (moves.back || moves.on)}
          <button
            class="icon-btn sm"
            disabled={!moves.back}
            title={t("common.back")}
            aria-label={t("common.back")}
            onclick={() => shelf?.move(-1)}><Icon name="chevronLeft" size={18} /></button
          >
          <button
            class="icon-btn sm"
            disabled={!moves.on}
            title={t("common.next")}
            aria-label={t("common.next")}
            onclick={() => shelf?.move(1)}><Icon name="chevronRight" size={18} /></button
          >
        {/if}
        {#if spread || moves.back || moves.on}
          <button class="btn sm" aria-pressed={spread} onclick={() => (spread = !spread)}
            ><Icon name="grid" size={15} />{t(spread ? "instances.inRow" : "instances.showAll")}</button
          >
        {/if}
      </InstanceTools>
      <InstanceShelf
        bind:this={shelf}
        bind:moves
        {list}
        {spread}
        chosen={inst.id}
        onchoose={(id) => (chosen = id)}
        onmenu={openMenu}
      />
    </div>
  {/if}
</div>

<InstanceMenu bind:menu />

<style>
  /* The card takes what the row of instances leaves; in a low window it keeps a height it can be
     read at, and the page scrolls. */
  .body {
    display: grid;
    flex: 1;
    grid-template-rows: minmax(15rem, 1fr) auto auto;
    gap: var(--sp-3);
    min-height: 0;
    margin-inline: -3px;
    padding: 0 3px var(--sp-4);
    overflow: hidden auto;
    scrollbar-width: none;
  }
  .spread {
    grid-template-rows: clamp(15rem, 36vh, 24rem) auto auto;
    align-content: start;
  }
</style>
