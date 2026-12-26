<script lang="ts">
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Icon from "../components/Icon.svelte";
  import ImportLaunchersModal from "./ImportLaunchersModal.svelte";
  import PasteCodeModal from "./instance/PasteCodeModal.svelte";
  import InstanceBrowser from "./instance/InstanceBrowser.svelte";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import { ui } from "../stores/ui.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { commands, errorMessage, type Instance } from "../api";
  import { t } from "../i18n/index.svelte";
  import { confirmPack } from "../packCheck";

  type Sort = "recent" | "name" | "version" | "created";
  let query = $state("");
  let sort = $state<Sort>("recent");
  let group = $state<string | null>(null);
  let favoritesOnly = $state(false);

  const groups = $derived(
    [...new Set(app.instances.map((i) => i.group).filter((g): g is string => !!g))].sort(),
  );
  const fold = (s: string) => s.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

  const list = $derived.by(() => {
    const q = fold(query.trim());
    const filtered = app.instances.filter(
      (i) =>
        (!favoritesOnly || i.favorite) &&
        (!group || i.group === group) &&
        (!q ||
          fold(`${i.name} ${i.gameVersion} ${i.loader} ${i.group ?? ""} ${i.tags.join(" ")}`).includes(q)),
    );
    const by: Record<Sort, (a: Instance, b: Instance) => number> = {
      recent: (a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0) || a.name.localeCompare(b.name),
      name: (a, b) => a.name.localeCompare(b.name),
      version: (a, b) => b.gameVersion.localeCompare(a.gameVersion, undefined, { numeric: true }),
      created: (a, b) => b.createdAt - a.createdAt,
    };
    // Favourites stay on top whatever the sort order.
    return [...filtered].sort((a, b) => Number(b.favorite) - Number(a.favorite) || by[sort](a, b));
  });

  let launchersOpen = $state(false);
  let pasteOpen = $state(false);
  let importOpen = $state(false);
  /** Mod updates waiting in instances that aren't running. */
  const updatable = $derived(
    Object.entries(app.contentUpdates).reduce((n, [id, c]) => n + (app.running[id] ? 0 : c), 0),
  );

  // Right-click on a card: the common actions without opening the instance.
  let menu = $state<{ inst: Instance; x: number; y: number } | null>(null);
  function openMenu(e: MouseEvent, inst: Instance) {
    e.preventDefault();
    // Opened with the keyboard there is no pointer: put it under the control instead.
    const at = e.clientX || e.clientY ? null : (e.currentTarget as Element).getBoundingClientRect();
    // Keep the menu inside the window.
    menu = {
      inst,
      x: Math.min(at?.left ?? e.clientX, window.innerWidth - 232),
      y: Math.min(at?.bottom ?? e.clientY, window.innerHeight - 300),
    };
  }
  async function run(fn: () => Promise<unknown>, success?: string) {
    menu = null;
    try {
      await fn();
      if (success) toasts.success(success);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
  async function clone(inst: Instance) {
    menu = null;
    const name = await dialogs.prompt({
      title: t("instances.cloneTitle"),
      value: t("instances.cloneName", { name: inst.name }),
    });
    if (!name) return;
    await run(async () => {
      await commands.cloneInstance(inst.id, name);
      await app.refreshInstances();
    });
  }
  async function remove(inst: Instance) {
    menu = null;
    const ok = await dialogs.confirm({
      title: t("instances.deleteTitle", { name: inst.name }),
      text: t("instances.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    await run(async () => {
      await commands.deleteInstance(inst.id);
      await app.refreshInstances();
    });
  }

  async function importPack() {
    const file = await openDialog({
      multiple: false,
      filters: [{ name: "Modpack", extensions: ["mrpack", "zip"] }],
    });
    if (typeof file === "string" && (await confirmPack(file)))
      await commands.importPack(file).catch((e) => toasts.error(errorMessage(e)));
  }
</script>

{#snippet tools()}
  <div class="toolbar row wrap">
    <label class="search">
      <Icon name="search" size={16} />
      <input
        class="input"
        bind:value={query}
        data-page-search
        placeholder={t("instances.search")}
        aria-label={t("instances.search")}
      />
    </label>
    <select class="select sort" bind:value={sort} aria-label={t("mods.sort")}>
      <option value="recent">{t("instances.sortRecent")}</option>
      <option value="name">{t("instances.sortName")}</option>
      <option value="version">{t("instances.sortVersion")}</option>
      <option value="created">{t("instances.sortCreated")}</option>
    </select>
    <span class="grow"></span>
    <span class="small faint">{t("instances.count", { n: list.length })}</span>
  </div>
  {#if groups.length || app.instances.some((i) => i.favorite)}
    <div class="row wrap groups">
      <button
        class="chip"
        aria-pressed={group === null && !favoritesOnly}
        onclick={() => ((group = null), (favoritesOnly = false))}>{t("instances.allGroups")}</button
      >
      <button
        class="chip fav-chip"
        aria-pressed={favoritesOnly}
        onclick={() => (favoritesOnly = !favoritesOnly)}
        ><Icon name="star" size={14} />{t("instances.favorites")}</button
      >
      {#each groups as g (g)}
        <button class="chip" aria-pressed={group === g} onclick={() => (group = g)}>{g}</button>
      {/each}
    </div>
  {/if}
{/snippet}

<div class="page" class:panes={app.instances.length > 0}>
  <header class="page-header">
    <h1 class="grow">{t("instances.title")}</h1>
    {#if updatable}
      <button class="btn" onclick={() => (ui.updateAllOpen = true)}
        ><Icon name="arrowUp" size={16} />{t("updateAll.button", { n: updatable })}</button
      >
    {/if}
    <!-- Every way in under one button: other launchers, a pack file, a friend's code. -->
    <div class="menu-wrap">
      <button
        class="btn"
        aria-haspopup="menu"
        aria-expanded={importOpen}
        onclick={() => (importOpen = !importOpen)}
        ><Icon name="download" size={16} />{t("common.import")}</button
      >
      {#if importOpen}
        <div class="menu card raised" role="menu">
          <button role="menuitem" onclick={() => ((importOpen = false), (pasteOpen = true))}
            ><Icon name="link" size={16} />{t("instances.paste")}</button
          >
          <button role="menuitem" onclick={() => ((importOpen = false), importPack())}
            ><Icon name="upload" size={16} />{t("instances.import")}</button
          >
          <button role="menuitem" onclick={() => ((importOpen = false), (launchersOpen = true))}
            ><Icon name="download" size={16} />{t("importLaunchers.button")}</button
          >
        </div>
      {/if}
    </div>
    <button class="btn primary" onclick={() => (ui.newInstanceOpen = true)}
      ><Icon name="plus" size={16} />{t("instances.new")}</button
    >
  </header>

  {#if !app.instances.length}
    <div class="empty card">
      <Icon name="grid" size={40} />
      <h3>{t("instances.empty")}</h3>
      <p class="muted">{t("instances.emptyHint")}</p>
      <button class="btn primary" onclick={() => (ui.newInstanceOpen = true)}
        ><Icon name="plus" size={16} />{t("instances.new")}</button
      >
    </div>
  {:else}
    <InstanceBrowser {list} {tools} onmenu={openMenu} />
  {/if}
</div>

<svelte:window
  onclick={(e) => {
    if (importOpen && !(e.target as Element).closest(".menu-wrap")) importOpen = false;
  }}
  onkeydown={(e) => e.key === "Escape" && (menu = null)}
  onblur={() => (menu = null)}
  onresize={() => (menu = null)}
/>
{#if menu}
  {@const inst = menu.inst}
  {@const isRunning = !!app.running[inst.id]}
  <div
    class="menu-back"
    role="presentation"
    onclick={() => (menu = null)}
    oncontextmenu={(e) => (e.preventDefault(), (menu = null))}
  ></div>
  <div class="menu card raised" role="menu" style:left="{menu.x}px" style:top="{menu.y}px">
    <div class="menu-title truncate">{inst.name}</div>
    <button
      role="menuitem"
      disabled={app.isBusy(inst.id) && !isRunning}
      onclick={() => run(() => (isRunning ? app.stop(inst.id) : app.launch(inst.id)))}
      ><Icon name={isRunning ? "stop" : "play"} size={16} />{t(
        isRunning ? "common.stop" : "common.play",
      )}</button
    >
    <button role="menuitem" onclick={() => ((menu = null), router.go("instance", { id: inst.id }))}
      ><Icon name="arrowRight" size={16} />{t("common.open")}</button
    >
    <button role="menuitem" onclick={() => run(() => commands.openFolder({ kind: "gameDir", id: inst.id }))}
      ><Icon name="folder" size={16} />{t("common.openFolder")}</button
    >
    <button role="menuitem" onclick={() => run(() => app.toggleFavorite(inst.id))}
      ><Icon name="star" size={16} />{t(
        inst.favorite ? "instances.unfavorite" : "instances.favorite",
      )}</button
    >
    <button role="menuitem" onclick={() => clone(inst)}
      ><Icon name="copy" size={16} />{t("instances.clone")}</button
    >
    <button
      role="menuitem"
      onclick={() => run(() => commands.createShortcut(inst.id), t("instances.shortcutCreated"))}
      ><Icon name="link" size={16} />{t("instances.shortcut")}</button
    >
    <hr class="divider" />
    <button role="menuitem" class="danger-text" onclick={() => remove(inst)}
      ><Icon name="trash" size={16} />{t("common.delete")}</button
    >
  </div>
{/if}

<ImportLaunchersModal bind:open={launchersOpen} />
<PasteCodeModal bind:open={pasteOpen} />

<style>
  .menu-back {
    position: fixed;
    inset: 0;
    z-index: 40;
  }
  .menu {
    position: fixed;
    z-index: 41;
    width: 14rem;
    padding: 0.35rem;
    background: var(--c-surface);
    display: flex;
    flex-direction: column;
    animation: fade-up var(--dur) var(--ease);
  }
  .menu-title {
    padding: 0.35rem 0.65rem 0.4rem;
    font-size: 0.78rem;
    font-weight: 650;
    color: var(--c-text-muted);
  }
  .menu button {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0.5rem 0.65rem;
    border: 0;
    border-radius: var(--r-sm);
    background: transparent;
    color: var(--c-text);
    font-size: 0.9rem;
    text-align: left;
    cursor: pointer;
  }
  .menu button:hover:not(:disabled),
  .menu button:focus-visible {
    background: var(--c-hover);
  }
  .menu button:disabled {
    opacity: 0.5;
    cursor: default;
  }
  .menu .danger-text {
    color: var(--c-danger);
  }
  .toolbar {
    margin-bottom: var(--sp-3);
  }
  .search {
    position: relative;
    display: flex;
    align-items: center;
    width: min(22rem, 100%);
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
    margin-bottom: var(--sp-3);
  }
  .fav-chip[aria-pressed="true"] {
    color: var(--c-warning);
  }
  .fav-chip[aria-pressed="true"] :global(svg) {
    fill: currentColor;
  }
  .fav-chip {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  .menu-wrap {
    position: relative;
  }
  .menu {
    position: absolute;
    right: 0;
    top: calc(100% + 0.3rem);
    z-index: 10;
    min-width: 14rem;
    padding: 0.35rem;
    background: var(--c-surface);
    display: flex;
    flex-direction: column;
    animation: fade-up var(--dur) var(--ease);
  }
  .menu button {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0.5rem 0.65rem;
    border: 0;
    border-radius: var(--r-sm);
    background: transparent;
    text-align: left;
    cursor: pointer;
  }
  .menu button:hover {
    background: var(--c-hover);
  }
</style>
