<script lang="ts">
  import Icon from "../components/Icon.svelte";
  import ProgressBar from "../components/ProgressBar.svelte";
  import CrashCard from "../components/CrashCard.svelte";
  import BisectCard from "../components/BisectCard.svelte";
  import LogView from "../components/LogView.svelte";
  import InstanceRail, { type Tab } from "./instance/InstanceRail.svelte";
  import ContentTab from "./instance/ContentTab.svelte";
  import SettingsTab from "./instance/SettingsTab.svelte";
  import ExportModal from "./instance/ExportModal.svelte";
  import WorldsTab from "./instance/WorldsTab.svelte";
  import ScreenshotsTab from "./instance/ScreenshotsTab.svelte";
  import SchematicsTab from "./instance/SchematicsTab.svelte";
  import ServersTab from "./instance/ServersTab.svelte";
  import UpgradeModal from "./instance/UpgradeModal.svelte";
  import Modal from "../components/Modal.svelte";
  import IconPicker from "../components/IconPicker.svelte";
  import { app } from "../stores/app.svelte";
  import { speeds } from "../stores/speeds.svelte";
  import { router } from "../stores/router.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, errorMessage, type GameVersions } from "../api";
  import { t } from "../i18n/index.svelte";

  const id = router.params.id ?? "";
  let tab = $state<Tab>((router.params.tab as Tab) ?? "content");
  let menuOpen = $state(false);
  let exportOpen = $state(false);
  let iconOpen = $state(false);
  let upgradeOpen = $state(false);
  let versions = $state.raw<GameVersions | null>(null);
  $effect(() => {
    commands
      .listGameVersions()
      .then((v) => (versions = v))
      .catch(() => {});
  });
  // A newer release than the instance's (manifest order: newest first).
  const newerRelease = $derived.by(() => {
    if (!versions || !inst) return null;
    const list = versions.versions;
    const cur = list.findIndex((v) => v.id === inst.gameVersion);
    const latest = list.findIndex((v) => v.id === versions!.latestRelease);
    return cur > latest && latest >= 0 ? versions.latestRelease : null;
  });
  let iconChoice = $state<string | null>(null);
  let iconFile = $state<string | null>(null);
  let iconBusy = $state(false);

  function editIcon() {
    menuOpen = false;
    iconChoice = inst?.icon ?? null;
    iconFile = null;
    iconOpen = true;
  }

  async function saveIcon() {
    iconBusy = true;
    // Keeping the current custom image needs no change.
    const unchanged = !iconFile && iconChoice === (inst?.icon ?? null);
    if (unchanged || (await app.setInstanceIcon(id, iconChoice, iconFile))) iconOpen = false;
    iconBusy = false;
  }

  const inst = $derived(app.instances.find((i) => i.id === id));
  const launchTask = $derived(
    app.tasks.find((x) => x.instanceId === id && x.kind === "launch" && x.status === "running"),
  );
  const crash = $derived(app.crashes[id]);
  const logs = $derived(app.logsFor(id));
  const levels = new Set(["info", "warn", "error", "raw", "debug"]);

  $effect(() => {
    void app.refreshInstances();
    void app.loadLogs(id);
  });

  async function act(fn: () => Promise<unknown>, success?: string) {
    menuOpen = false;
    try {
      await fn();
      if (success) toasts.success(success);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function clone() {
    if (!inst) return;
    const name = await dialogs.prompt({
      title: t("instances.cloneTitle"),
      value: t("instances.cloneName", { name: inst.name }),
    });
    if (!name) return;
    await act(async () => {
      const c = await commands.cloneInstance(id, name);
      await app.refreshInstances();
      router.go("instance", { id: c.id });
    });
  }

  async function remove() {
    if (!inst) return;
    menuOpen = false;
    const ok = await dialogs.confirm({
      title: t("instances.deleteTitle", { name: inst.name }),
      text: t("instances.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    await act(async () => {
      await commands.deleteInstance(id);
      await app.refreshInstances();
      router.go("instances");
    });
  }

  function progress(): number | null {
    const p = launchTask?.progress;
    if (!p) return null;
    if (p.totalBytes > 0) return p.doneBytes / p.totalBytes;
    return p.totalItems > 0 ? p.doneItems / p.totalItems : null;
  }
</script>

{#snippet more()}
  <div class="menu-wrap">
    <button
      class="icon-btn"
      aria-label={t("common.more")}
      aria-expanded={menuOpen}
      onclick={() => (menuOpen = !menuOpen)}><Icon name="more" /></button
    >
    {#if menuOpen}
      <div class="menu card raised" role="menu">
        <button role="menuitem" onclick={() => ((menuOpen = false), (upgradeOpen = true))}
          ><Icon name="upload" size={16} />{t("instance.upgrade.menu")}</button
        >
        <button role="menuitem" onclick={editIcon}
          ><Icon name="pencil" size={16} />{t("instance.changeIcon")}</button
        >
        <button role="menuitem" onclick={clone}><Icon name="copy" size={16} />{t("instances.clone")}</button>
        <button role="menuitem" onclick={() => ((menuOpen = false), (exportOpen = true))}
          ><Icon name="upload" size={16} />{t("common.export")}</button
        >
        <button
          role="menuitem"
          onclick={() => act(() => commands.createShortcut(id), t("instances.shortcutCreated"))}
          ><Icon name="link" size={16} />{t("instances.shortcut")}</button
        >
        <button role="menuitem" onclick={() => act(() => commands.verifyInstance(id))}
          ><Icon name="wrench" size={16} />{t("instances.verify")}</button
        >
        <hr class="divider" />
        <button role="menuitem" class="danger-text" onclick={remove}
          ><Icon name="trash" size={16} />{t("common.delete")}</button
        >
      </div>
    {/if}
  </div>
{/snippet}

<div class="page detail">
  {#if !inst}
    <div class="empty">
      <p>{t("instance.notFound")}</p>
      <button class="btn" onclick={() => router.go("instances")}>{t("common.back")}</button>
    </div>
  {:else}
    <div class="cols">
      <InstanceRail
        {inst}
        bind:tab
        newer={newerRelease}
        {more}
        onupgrade={() => (upgradeOpen = true)}
        onfolder={() => act(() => commands.openFolder({ kind: "gameDir", id }))}
      />
      <div class="main">
        {#if launchTask}
          <div class="launch card">
            <span class="small muted"
              >{t(`tasks.stages.${launchTask.progress.stage.replace(/^stage\./, "")}`, {
                detail: launchTask.progress.detail ?? "",
              })}{#if speeds.label(launchTask)}<span class="faint">
                  · {speeds.label(launchTask)}</span
                >{/if}</span
            >
            <ProgressBar value={progress()} />
          </div>
        {/if}
        {#if crash}<CrashCard {crash} instanceId={id} ondetails={() => (tab = "logs")} />{/if}
        <BisectCard instanceId={id} />

        <section class="tab-body">
          {#if tab === "content"}
            <ContentTab instance={inst} />
          {:else if tab === "worlds"}
            <WorldsTab instance={inst} />
          {:else if tab === "screenshots"}
            <ScreenshotsTab instance={inst} />
          {:else if tab === "schematics"}
            <SchematicsTab instance={inst} />
          {:else if tab === "servers"}
            <ServersTab instance={inst} />
          {:else if tab === "settings"}
            <SettingsTab instance={inst} onremove={remove} />
          {:else}
            <div class="logs">
              <LogView lines={logs} {levels} />
            </div>
          {/if}
        </section>
      </div>
    </div>
    <ExportModal bind:open={exportOpen} instance={inst} />
    <UpgradeModal bind:open={upgradeOpen} instance={inst} {versions} />
    <Modal bind:open={iconOpen} title={t("instance.changeIcon")} width="30rem">
      <IconPicker
        bind:icon={iconChoice}
        bind:file={iconFile}
        name={inst.name}
        loader={inst.loader}
        id={inst.id}
      />
      {#snippet footer()}
        <button class="btn ghost" onclick={() => (iconOpen = false)}>{t("common.cancel")}</button>
        <button class="btn primary" disabled={iconBusy} onclick={saveIcon}>{t("common.save")}</button>
      {/snippet}
    </Modal>
  {/if}
</div>

<style>
  .detail {
    container-type: inline-size;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    overflow: hidden;
    padding-bottom: 0;
  }
  .launch {
    display: flex;
    flex-direction: column;
    gap: 0.4rem;
    padding: var(--sp-3) var(--sp-4);
  }
  .menu-wrap {
    position: relative;
  }
  .menu {
    position: absolute;
    right: 0;
    top: calc(100% + 0.3rem);
    z-index: 10;
    min-width: 13rem;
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
  .menu .divider {
    margin: 0.3rem 0;
  }
  .tab-body {
    flex: 1;
    min-height: 0;
  }
  .logs {
    min-height: 18rem;
    height: 100%;
  }
  /* A column that stays, and beside it the chosen tab with a scroll of its own. */
  .cols {
    display: grid;
    flex: 1;
    grid-template-columns: var(--side-w) minmax(0, 1fr);
    gap: var(--sp-5);
    min-height: 0;
  }
  .cols > :global(*) {
    min-height: 0;
    padding-bottom: var(--sp-4);
    overflow: auto;
  }
  .main {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    /* The scrollbar beside the content, not over it. */
    margin-right: calc(-1 * var(--sp-4));
    padding-right: var(--sp-4);
  }
  .menu-wrap > .icon-btn {
    width: 1.9rem;
    height: 1.9rem;
  }
</style>
