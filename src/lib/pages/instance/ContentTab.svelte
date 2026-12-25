<script lang="ts">
  import { switchToFabric } from "../../loaderCheck";
  import { untrack } from "svelte";
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { flagForInstalled } from "../../flaggedMods";
  import { flagText } from "../../flaggedInstall";
  import Icon from "../../components/Icon.svelte";
  import VersionsModal from "./VersionsModal.svelte";
  import ReplacementsModal from "./ReplacementsModal.svelte";
  import DatapackWorldsModal from "./DatapackWorldsModal.svelte";
  import ProjectView from "../mods/ProjectView.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { app } from "../../stores/app.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { bisect } from "../../stores/bisect.svelte";
  import {
    commands,
    errorMessage,
    providerImg,
    type BoostItem,
    type ContentEntry,
    type ContentKind,
    type Instance,
    type ModIssue,
    type ProjectSummary,
    type Provider,
    type UpdateInfo,
  } from "../../api";
  import { formatBytes, t } from "../../i18n/index.svelte";

  let { instance }: { instance: Instance } = $props();

  // Horizon runs no Java: no mods or shaders from Modrinth/CurseForge, only packs.
  const horizon = untrack(() => instance.loader) === "horizon";
  const kinds: { kind: ContentKind; key: string; icon: string }[] = [
    { kind: "mod" as ContentKind, key: "instance.content.mods", icon: "package" },
    { kind: "resourcePack" as ContentKind, key: "instance.content.resourcePacks", icon: "image" },
    { kind: "shader" as ContentKind, key: "instance.content.shaders", icon: "sparkles" },
    { kind: "dataPack" as ContentKind, key: "instance.content.dataPacks", icon: "database" },
  ].filter((k) => !horizon || k.kind === "resourcePack" || k.kind === "dataPack");
  // Opened on one list when asked (e.g. data packs after installing one), else mods or packs.
  let kind = $state<ContentKind>(
    untrack(() => router.params.kind) === "dataPack"
      ? "dataPack"
      : ["vanilla", "horizon"].includes(untrack(() => instance.loader))
        ? "resourcePack"
        : "mod",
  );
  let entries = $state.raw<ContentEntry[]>([]);
  let filter = $state("");
  /** The "⋯" menu beside the update button: rarer tools (find the broken mod, undo, identify, folder). */
  let toolsOpen = $state(false);
  let toolsWrap: HTMLElement | undefined = $state();
  const canBisect = $derived(
    kind === "mod" &&
      !bisect.views[instance.id] &&
      entries.filter((e) => e.kind === "mod" && e.enabled).length > 1,
  );
  function tool(run: () => unknown) {
    toolsOpen = false;
    void run();
  }
  let loading = $state(true);
  let updates = $state.raw<UpdateInfo[] | null>(null);
  let checking = $state(false);
  /** Problems found in the mods folder (wrong loader, duplicates, missing dependencies…). */
  let issues = $state.raw<ModIssue[]>([]);
  let versionsFor = $state.raw<ContentEntry | null>(null);
  let versionsOpen = $state(false);
  let replacing = $state.raw<{
    title: string;
    provider: Provider | null;
    projectId: string | null;
  } | null>(null);
  let replacingOpen = $state(false);
  let depProject = $state.raw<ProjectSummary | null>(null);
  /** The data pack whose worlds are being picked. */
  let packWorlds = $state.raw<ContentEntry | null>(null);
  let packWorldsOpen = $state(false);

  /** The performance pack against this instance (`null` where it isn't offered). */
  let boost = $state.raw<BoostItem[] | null>(null);
  const boostMissing = $derived(boost?.filter((b) => !b.present) ?? []);
  const boostRunning = $derived(
    app.tasks.some((x) => x.instanceId === instance.id && x.kind === "boost" && x.status === "running"),
  );

  /** Mods were changed while the game runs: they need a restart, which can bring the player back. */
  let modsChanged = $state(false);
  let restarting = $state(false);
  const running = $derived(!!app.running[instance.id]);

  async function checkChanged() {
    modsChanged = running && (await commands.modsChangedWhileRunning(instance.id).catch(() => false));
  }

  $effect(() => {
    if (running) void checkChanged();
    else modsChanged = false;
  });

  async function restart() {
    restarting = true;
    try {
      await commands.restartInstance(instance.id);
      modsChanged = false;
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      restarting = false;
    }
  }

  async function load() {
    try {
      entries = await commands.listContent(instance.id);
      void checkChanged();
      boost = await commands.boostStatus(instance.id).catch(() => null);
      if (instance.loader !== "vanilla") issues = await commands.checkModHealth(instance.id);
      // Updates found in the background are shown without another check.
      if (updates === null) {
        const pending = await commands.pendingContentUpdates(instance.id);
        if (pending.length) updates = pending;
      }
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      loading = false;
    }
  }

  $effect(() => {
    void load();
  });
  // The search for a broken mod switched mods on or off.
  $effect(() => {
    if (bisect.changed) void untrack(load);
  });

  // Content changes when install/update tasks for this instance finish.
  $effect(() => {
    const done = app.tasks.filter(
      (x) =>
        x.instanceId === instance.id &&
        x.status === "done" &&
        (x.kind === "install" || x.kind === "update" || x.kind === "boost"),
    ).length;
    if (done) void load();
  });

  $effect(() => {
    ui.dropHandler = (paths) => {
      const jars = paths.filter((p) => p.toLowerCase().endsWith(".jar"));
      const zips = paths.filter((p) => p.toLowerCase().endsWith(".zip"));
      if (!jars.length && !(zips.length && kind !== "mod")) return false;
      void (async () => {
        try {
          if (jars.length) await commands.addContentFiles(instance.id, "mod", jars);
          if (zips.length && kind !== "mod") await commands.addContentFiles(instance.id, kind, zips);
          await load();
        } catch (e) {
          toasts.error(errorMessage(e));
        }
      })();
      return true;
    };
    return () => (ui.dropHandler = null);
  });

  const visible = $derived(
    entries.filter(
      (e) =>
        e.kind === kind &&
        (!filter || `${e.title} ${e.fileName}`.toLowerCase().includes(filter.toLowerCase())),
    ),
  );
  const count = (k: ContentKind) => entries.filter((e) => e.kind === k).length;
  const updateFor = (e: ContentEntry) => updates?.find((u) => u.kind === e.kind && u.fileName === e.fileName);

  async function toggle(e: ContentEntry) {
    try {
      await commands.setContentEnabled(instance.id, e.kind, e.fileName, !e.enabled);
      entries = entries.map((x) => (x === e ? { ...x, enabled: !x.enabled } : x));
      void checkChanged();
    } catch (err) {
      toasts.error(errorMessage(err));
    }
  }

  async function remove(e: ContentEntry) {
    if (
      !(await dialogs.confirm({
        title: t("instance.content.removeTitle", { name: e.title }),
        confirmLabel: t("common.remove"),
        danger: true,
      }))
    )
      return;
    try {
      await commands.removeContent(instance.id, e.kind, e.fileName);
      entries = entries.filter((x) => x !== e);
      void checkChanged();
    } catch (err) {
      toasts.error(errorMessage(err));
    }
  }

  async function addFiles() {
    const ext = kind === "mod" ? ["jar"] : ["zip"];
    const files = await openDialog({
      multiple: true,
      filters: [{ name: t(kinds.find((k) => k.kind === kind)?.key ?? ""), extensions: ext }],
    });
    if (!files) return;
    try {
      await commands.addContentFiles(instance.id, kind, Array.isArray(files) ? files : [files]);
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function checkUpdates() {
    checking = true;
    try {
      updates = await commands.checkContentUpdates(instance.id);
      if (!updates.length) toasts.success(t("instance.content.noUpdates"));
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      checking = false;
    }
  }

  async function updateAll() {
    if (!updates?.length) return;
    try {
      await commands.applyContentUpdates(instance.id, updates, false);
      updates = null;
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function updateOne(u: UpdateInfo) {
    try {
      await commands.applyContentUpdates(instance.id, [u], false);
      updates = updates?.filter((x) => x !== u) ?? null;
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  const entryFor = (file: string) => entries.find((e) => e.kind === "mod" && e.fileName === file);

  function issueText(i: ModIssue) {
    return t(`modHealth.kinds.${i.kind}`, {
      name: i.name,
      other: i.other ?? "",
      required: i.required ? ` (${i.required})` : "",
    });
  }

  async function disableFile(file: string) {
    try {
      await commands.setContentEnabled(instance.id, "mod", file, false);
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** A missing dependency is usually a Modrinth project with the same id; else search for it. */
  async function installDependency(id: string) {
    try {
      depProject = (await commands.getProject("modrinth", id)).summary;
    } catch {
      router.go("mods", { instance: instance.id, kind: "mod", q: id });
    }
  }

  function findReplacement(i: ModIssue) {
    const e = entryFor(i.file);
    replacing = { title: e?.title ?? i.name, provider: e?.provider ?? null, projectId: e?.projectId ?? null };
    replacingOpen = true;
  }

  async function undo() {
    try {
      if (await commands.undoContentUpdate(instance.id)) {
        toasts.success(t("instance.content.undone"));
        await load();
      }
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function identify() {
    try {
      const n = await commands.identifyContent(instance.id);
      toasts.success(t("instance.content.identified", { n }));
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
</script>

<svelte:window
  onclick={(e) => {
    if (toolsOpen && toolsWrap && !toolsWrap.contains(e.target as Node)) toolsOpen = false;
  }}
  onkeydown={(e) => {
    if (toolsOpen && e.key === "Escape") toolsOpen = false;
  }}
/>

<div class="content col gap-3">
  {#if horizon}<p class="small muted">{t("instance.content.horizonNote")}</p>{/if}
  <div class="row wrap between">
    <div class="segmented" role="tablist">
      {#each kinds as k (k.kind)}
        <button role="tab" aria-selected={kind === k.kind} onclick={() => (kind = k.kind)}>
          {t(k.key)} <span class="faint">{count(k.kind)}</span>
        </button>
      {/each}
    </div>
    <div class="row wrap">
      <!-- One update button: check, or update everything once something is found. -->
      {#if updates?.length && !bisect.views[instance.id]}
        <button class="btn sm primary" onclick={updateAll}
          ><Icon name="download" size={15} />{t("instance.content.updateAll", { n: updates.length })}</button
        >
      {:else if entries.length}
        <button class="btn sm" onclick={checkUpdates} disabled={checking}
          ><Icon name="refresh" size={15} />{checking
            ? t("instance.content.checking")
            : t("instance.content.checkUpdates")}</button
        >
      {/if}
      <div class="menu-wrap" bind:this={toolsWrap}>
        <button
          class="icon-btn sm"
          title={t("common.more")}
          aria-label={t("common.more")}
          aria-expanded={toolsOpen}
          onclick={() => (toolsOpen = !toolsOpen)}><Icon name="more" size={16} /></button
        >
        {#if toolsOpen}
          <div class="menu card raised" role="menu">
            {#if canBisect}
              <button
                role="menuitem"
                title={t("bisect.startHint")}
                disabled={!!app.running[instance.id]}
                onclick={() => tool(() => bisect.start(instance.id))}
                ><Icon name="bug" size={16} />{t("bisect.start")}</button
              >
            {/if}
            {#if !bisect.views[instance.id]}
              <button role="menuitem" onclick={() => tool(undo)}
                ><Icon name="undo" size={16} />{t("instance.content.undo")}</button
              >
            {/if}
            {#if entries.length}
              <button role="menuitem" onclick={() => tool(identify)}
                ><Icon name="search" size={16} />{t("instance.content.identify")}</button
              >
            {/if}
            <button
              role="menuitem"
              onclick={() =>
                tool(() => commands.openFolder({ kind: "content", id: instance.id, content: kind }))}
              ><Icon name="folder" size={16} />{t("common.openFolder")}</button
            >
          </div>
        {/if}
      </div>
    </div>
  </div>

  {#if modsChanged}
    <div class="boost card row" aria-live="polite">
      <span class="boost-icon"><Icon name="refresh" size={18} /></span>
      <div class="col grow" style="min-width:0">
        <strong class="small">{t("instance.content.restartTitle")}</strong>
        <span class="tiny muted">{t("instance.content.restartHint")}</span>
      </div>
      <button class="btn sm primary" disabled={restarting} onclick={restart}
        >{#if restarting}<span class="spinner sm"></span>{:else}<Icon name="play" size={15} />{/if}{t(
          "instance.content.restart",
        )}</button
      >
    </div>
  {/if}

  {#if kind === "mod" && instance.loader === "vanilla"}
    <div class="boost card row">
      <span class="boost-icon"><Icon name="alert" size={18} /></span>
      <div class="col grow" style="min-width:0">
        <strong class="small">{t("mods.needsLoader.title")}</strong>
        <span class="tiny muted">{t("mods.needsLoader.banner")}</span>
      </div>
      <button class="btn sm primary" onclick={() => switchToFabric(instance.id)}
        >{t("mods.needsLoader.switch")}</button
      >
    </div>
  {/if}

  {#if kind === "mod" && boostMissing.length}
    <div class="boost card row">
      <span class="boost-icon"><Icon name="cpu" size={18} /></span>
      <div class="col grow" style="min-width:0">
        <strong class="small">{t("boost.title")}</strong>
        <span class="tiny muted"
          >{t("boost.missing", { mods: boostMissing.map((b) => b.title).join(", ") })}</span
        >
      </div>
      <button class="btn sm primary" disabled={boostRunning} onclick={() => app.installBoost(instance.id)}
        >{#if boostRunning}<span class="spinner sm"></span>{:else}<Icon name="plus" size={15} />{/if}{t(
          "boost.add",
        )}</button
      >
    </div>
  {/if}

  <div class="row wrap">
    <input
      class="input filter"
      bind:value={filter}
      data-page-search
      placeholder={t("instance.content.search")}
      aria-label={t("instance.content.search")}
    />
    <span class="grow"></span>
    <button class="btn sm" onclick={addFiles}
      ><Icon name="upload" size={15} />{t("instance.content.addFiles")}</button
    >
    <button class="btn sm primary" onclick={() => router.go("mods", { instance: instance.id, kind })}
      ><Icon name="plus" size={15} />{t("instance.content.add")}</button
    >
  </div>
  {#if kind === "dataPack"}<p class="hint">{t("instance.content.dataPacksHint")}</p>{/if}

  {#if issues.length}
    <section class="issues card" aria-live="polite">
      <div class="row">
        <Icon name="alert" size={17} />
        <strong class="grow">{t("modHealth.title", { n: issues.length })}</strong>
      </div>
      <ul>
        {#each issues as i (i.kind + i.file + (i.other ?? ""))}
          <li>
            <span class="small grow">{issueText(i)}</span>
            {#if i.kind === "missingDependency" && i.other}
              <button class="btn sm primary" onclick={() => installDependency(i.other ?? "")}
                ><Icon name="download" size={14} />{t("modHealth.install", { name: i.other })}</button
              >
            {:else if i.kind === "dependencyVersion"}
              <button class="btn sm" onclick={checkUpdates}
                ><Icon name="refresh" size={14} />{t("instance.content.checkUpdates")}</button
              >
            {:else if i.kind === "wrongGameVersion" || i.kind === "wrongLoader"}
              <button class="btn sm" onclick={() => findReplacement(i)}
                ><Icon name="search" size={14} />{t("modHealth.replacements")}</button
              >
            {/if}
            {#if i.kind !== "missingDependency" && i.kind !== "dependencyVersion"}
              <button class="btn sm ghost" onclick={() => disableFile(i.file)}
                >{t("instance.content.disable")}</button
              >
            {/if}
          </li>
        {/each}
      </ul>
    </section>
  {/if}

  {#if loading}
    {#each [1, 2, 3] as n (n)}<div class="skeleton" style="height: 3.4rem"></div>{/each}
  {:else if !visible.length}
    <div class="empty card">
      <Icon name="layers" size={34} />
      <strong>{t("instance.content.empty")}</strong>
      <span class="small">{t("instance.content.emptyHint")}</span>
    </div>
  {:else}
    <ul class="list">
      {#each visible as e (e.kind + e.fileName)}
        {@const upd = updateFor(e)}
        <li class:disabled={!e.enabled}>
          {#if e.iconUrl}
            <img class="ic" src={providerImg(e.provider ?? "modrinth", e.iconUrl)} alt="" loading="lazy" />
          {:else}
            <span class="ic placeholder"
              ><Icon name={kinds.find((k) => k.kind === e.kind)?.icon ?? "package"} size={18} /></span
            >
          {/if}
          <div class="col gap-1 grow" style="min-width:0">
            <div class="row" style="gap:0.4rem">
              <strong class="truncate">{e.title}</strong>
              {#if e.dependency}<span class="badge">{t("instance.content.dependency")}</span>{/if}
              {#if e.kind === "mod" && flagForInstalled(e, instance.gameVersion)}{@const f = flagForInstalled(
                  e,
                  instance.gameVersion,
                )!}<span class="badge warning" title={flagText(f)}
                  ><Icon name="alert" size={11} />{t("flagged.badge")}</span
                >{/if}
              {#if e.pinned}<span class="badge" title={t("modVersions.pinHint")}
                  ><Icon name="pin" size={11} />{t("modVersions.pinned")}</span
                >{/if}
              {#if upd}<button
                  class="badge success upd"
                  title={t("modVersions.updateTo", { version: upd.version.versionNumber })}
                  onclick={() => updateOne(upd)}>↑ {upd.version.versionNumber}</button
                >{/if}
            </div>
            <!-- The version opens the list of versions to pick another: it says what it does. -->
            <span class="tiny faint truncate mono row" style="gap:0.25rem"
              >{#if e.provider && e.projectId}<button
                  class="ver"
                  title={t("modVersions.change")}
                  onclick={() => ((versionsFor = e), (versionsOpen = true))}
                  >{e.versionNumber ?? e.fileName}<Icon name="chevronDown" size={11} /></button
                >{:else}{e.versionNumber ?? e.fileName}{/if} · {formatBytes(e.size)}</span
            >
          </div>
          <span class="badge from" class:accent={!!e.provider}
            >{e.provider === "modrinth"
              ? "Modrinth"
              : e.provider === "curseforge"
                ? "CurseForge"
                : t("instance.content.local")}</span
          >
          {#if e.pageUrl}
            <button class="icon-btn sm" aria-label={t("common.open")} onclick={() => openUrl(e.pageUrl ?? "")}
              ><Icon name="external" size={15} /></button
            >
          {/if}
          {#if e.kind === "dataPack"}
            <button class="btn sm" onclick={() => ((packWorlds = e), (packWorldsOpen = true))}
              ><Icon name="globe" size={14} />{t("instance.content.dataPackWorlds")}</button
            >
          {/if}
          <button
            class="switch-mini"
            role="switch"
            aria-checked={e.enabled}
            aria-label={e.enabled ? t("instance.content.disable") : t("instance.content.enable")}
            onclick={() => toggle(e)}><span></span></button
          >
          <button class="icon-btn sm" aria-label={t("common.remove")} onclick={() => remove(e)}
            ><Icon name="trash" size={15} /></button
          >
        </li>
      {/each}
    </ul>
  {/if}
</div>

{#if packWorlds}
  <DatapackWorldsModal
    bind:open={packWorldsOpen}
    {instance}
    file={packWorlds.fileName}
    title={packWorlds.title}
  />
{/if}
{#if versionsFor}
  <VersionsModal bind:open={versionsOpen} {instance} entry={versionsFor} onchanged={load} />
{/if}
{#if replacing}
  <ReplacementsModal
    bind:open={replacingOpen}
    {instance}
    kind="mod"
    title={replacing.title}
    provider={replacing.provider}
    projectId={replacing.projectId}
    oninstalled={load}
  />
{/if}
{#if depProject}
  <ProjectView
    summary={depProject}
    target={instance}
    kind="mod"
    installed={false}
    onclose={() => (depProject = null)}
    oninstalled={() => {
      depProject = null;
      void load();
    }}
  />
{/if}

<style>
  .issues {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    border-color: color-mix(in srgb, var(--c-warning) 45%, var(--c-border));
  }
  .issues > .row :global(.icon) {
    color: var(--c-warning);
  }
  .issues ul {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 0.35rem;
  }
  .issues li {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  .upd {
    border: 0;
    cursor: pointer;
  }
  .menu-wrap {
    position: relative;
  }
  .menu {
    position: absolute;
    right: 0;
    top: calc(100% + 0.3rem);
    z-index: 10;
    min-width: 15rem;
    white-space: nowrap;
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
    color: inherit;
    text-align: left;
    cursor: pointer;
  }
  .menu button:hover:not(:disabled) {
    background: var(--c-hover);
  }
  .menu button:disabled {
    opacity: 0.5;
    cursor: default;
  }
  .filter {
    width: min(18rem, 100%);
  }
  .list {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 0.35rem;
  }
  li {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    padding: 0.55rem 0.75rem;
    border-radius: var(--r-md);
    background: var(--c-glass);
    border: 1px solid var(--c-border);
  }
  li.disabled {
    opacity: 0.55;
  }
  .ic {
    width: 2.3rem;
    height: 2.3rem;
    flex: none;
    border-radius: var(--r-sm);
    object-fit: cover;
    background: var(--c-surface-3);
  }
  .placeholder {
    display: grid;
    place-items: center;
    color: var(--c-text-faint);
  }
  .switch-mini {
    flex: none;
    position: relative;
    width: 2.2rem;
    height: 1.25rem;
    border-radius: 99px;
    border: 1px solid var(--c-border);
    background: var(--c-surface-3);
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  .switch-mini[aria-checked="true"] {
    background: var(--c-accent);
  }
  .switch-mini span {
    position: absolute;
    top: 50%;
    left: 0.15rem;
    width: 0.9rem;
    height: 0.9rem;
    border-radius: 50%;
    background: #fff;
    transform: translateY(-50%);
    transition: left var(--dur) var(--ease);
  }
  .switch-mini[aria-checked="true"] span {
    left: calc(100% - 1.05rem);
  }
  .boost {
    align-items: center;
    gap: var(--sp-3);
    padding: var(--sp-2) var(--sp-3);
  }
  .boost-icon {
    display: grid;
    place-items: center;
    width: 2.1rem;
    height: 2.1rem;
    flex: none;
    border-radius: var(--r-sm);
    background: var(--c-accent-soft);
    color: var(--c-accent);
  }
  .ver {
    display: inline-flex;
    align-items: center;
    gap: 0.15rem;
    padding: 0 0.25rem;
    margin-left: -0.25rem;
    border: 0;
    border-radius: 4px;
    background: none;
    color: inherit;
    font: inherit;
    cursor: pointer;
  }
  .ver:hover {
    color: var(--c-text);
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
  }
  /* "Sky" pages: one sheet with a line between the mods instead of a box around each; what is
     rarely used stays faint until its row is pointed at. */
  :global([data-pages="sky"]) .list {
    gap: 0;
    padding: 0.25rem 0;
    border: 1px solid transparent;
    border-radius: var(--r-lg);
    background: var(--c-glass);
  }
  :global([data-pages="sky"]) li {
    padding: 0.5rem 0.9rem;
    border: 0;
    border-radius: 0;
    background: none;
  }
  :global([data-pages="sky"]) li + li {
    border-top: 1px solid color-mix(in srgb, var(--c-text) 6%, transparent);
  }
  :global([data-pages="sky"]) li:hover {
    background: var(--c-hover);
  }
  :global([data-pages="sky"]) .from {
    background: none;
    border-color: transparent;
    color: var(--c-text-faint);
    font-weight: 500;
  }
  :global([data-pages="sky"]) li:not(:hover):not(:focus-within) > .icon-btn {
    opacity: 0.35;
  }
  /* The layouts on trial: the page's one loud button is Play, so the actions here are quieter. */
  :global([data-pages]:not([data-pages="classic"])) .content .btn.primary {
    background: var(--c-accent-soft);
    color: var(--c-text);
    box-shadow: none;
  }
  :global([data-pages]:not([data-pages="classic"])) .content .btn.primary:hover:not(:disabled) {
    background: color-mix(in srgb, var(--c-accent) 32%, transparent);
  }
</style>
