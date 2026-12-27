<script lang="ts">
  // The page of one instance: its poster with Play at the top or at the side (Settings → Appearance),
  // the tabs and the chosen one, which scrolls by itself.
  import ProgressBar from "../components/ProgressBar.svelte";
  import CrashCard from "../components/CrashCard.svelte";
  import BisectCard from "../components/BisectCard.svelte";
  import LogView from "../components/LogView.svelte";
  import type { MenuItem } from "../components/MoreMenu.svelte";
  import InstancePoster from "./instance/InstancePoster.svelte";
  import InstanceTabs, { type Tab } from "./instance/InstanceTabs.svelte";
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
  import { followPlaces } from "../stores/places.svelte";
  import { layout } from "../stores/layout.svelte";
  import { router } from "../stores/router.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, errorMessage, type GameVersions } from "../api";
  import { t } from "../i18n/index.svelte";
  import { remPx } from "../rem";

  followPlaces();

  const id = router.params.id ?? "";
  let tab = $state<Tab>((router.params.tab as Tab) ?? "content");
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

  const more: MenuItem[] = [
    { icon: "upload", text: t("instance.upgrade.menu"), run: () => (upgradeOpen = true) },
    { icon: "pencil", text: t("instance.changeIcon"), run: editIcon },
    { icon: "copy", text: t("instances.clone"), run: clone },
    { icon: "upload", text: t("common.export"), run: () => (exportOpen = true) },
    {
      icon: "link",
      text: t("instances.shortcut"),
      run: () => act(() => commands.createShortcut(id), t("instances.shortcutCreated")),
    },
    { icon: "wrench", text: t("instances.verify"), run: () => act(() => commands.verifyInstance(id)) },
    { icon: "trash", text: t("common.delete"), run: remove, danger: true },
  ];

  /** Under so many rem of width there is no room beside the poster: it lies at the top. */
  const BESIDE = 60;
  let width = $state(0);
  const side = $derived(layout.choice("instanceLayout") === "side" && width >= BESIDE * remPx());
</script>

<div class="page detail">
  {#if !inst}
    <div class="empty">
      <p>{t("instance.notFound")}</p>
      <button class="btn" onclick={() => router.go("instances")}>{t("common.back")}</button>
    </div>
  {:else}
    <div class="cols" class:side bind:clientWidth={width}>
      <InstancePoster
        {inst}
        tall={side}
        newer={newerRelease}
        {more}
        onupgrade={() => (upgradeOpen = true)}
        onfolder={() => act(() => commands.openFolder({ kind: "gameDir", id }))}
      />
      <div class="main">
        <InstanceTabs bind:tab />
        <div class="news">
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
        </div>

        <section class="tab-body" class:own={tab === "content"}>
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
    /* The rows have use for all of a wide window. */
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    padding-bottom: 0;
  }
  .cols {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-height: 0;
  }
  .side {
    display: grid;
    grid-template-columns: clamp(17rem, 27%, 34rem) minmax(0, 1fr);
    gap: var(--sp-5);
    padding-bottom: var(--sp-4);
  }
  .main {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-height: 0;
  }
  /* What happens right now: the start, a crash, the search for a broken mod. */
  .news {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: var(--sp-3);
    max-height: 55%;
    overflow: auto;
  }
  .news:not(:has(*)) {
    display: none;
  }
  .launch {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: 0.4rem;
    padding: var(--sp-3) var(--sp-4);
  }
  .tab-body {
    flex: 1;
    min-height: 0;
    /* The scrollbar beside the content, not over it. */
    margin-right: calc(-1 * var(--sp-4));
    padding: 1px var(--sp-4) var(--sp-4) 1px;
    overflow: auto;
  }
  /* A tab with a scroll of its own. */
  .own {
    padding-bottom: 0;
    overflow: visible;
  }
  .logs {
    min-height: 18rem;
    height: 100%;
  }
</style>
