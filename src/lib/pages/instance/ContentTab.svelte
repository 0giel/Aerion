<script lang="ts">
  // The mods, packs and shaders of an instance: what to look at and to do on top, the rows below
  // scroll. What is known and done is in content.svelte.ts.
  import { switchToFabric } from "../../loaderCheck";
  import { untrack } from "svelte";
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Icon from "../../components/Icon.svelte";
  import MoreMenu, { type MenuItem } from "../../components/MoreMenu.svelte";
  import ContentRow from "./ContentRow.svelte";
  import ModIssues from "./ModIssues.svelte";
  import Notice from "./Notice.svelte";
  import VersionsModal from "./VersionsModal.svelte";
  import ReplacementsModal from "./ReplacementsModal.svelte";
  import DatapackWorldsModal from "./DatapackWorldsModal.svelte";
  import ProjectView from "../mods/ProjectView.svelte";
  import { InstalledContent } from "./content.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { app } from "../../stores/app.svelte";
  import { bisect } from "../../stores/bisect.svelte";
  import {
    commands,
    type ContentEntry,
    type ContentKind,
    type Instance,
    type ModIssue,
    type ProjectSummary,
    type Provider,
  } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let { instance }: { instance: Instance } = $props();
  const c = new InstalledContent(() => instance);

  // Horizon runs no Java: no mods or shaders from Modrinth/CurseForge, only packs.
  const horizon = untrack(() => instance.loader) === "horizon";
  const ALL: { kind: ContentKind; key: string; icon: string }[] = [
    { kind: "mod", key: "instance.content.mods", icon: "package" },
    { kind: "resourcePack", key: "instance.content.resourcePacks", icon: "image" },
    { kind: "shader", key: "instance.content.shaders", icon: "sparkles" },
    { kind: "dataPack", key: "instance.content.dataPacks", icon: "database" },
  ];
  const kinds = ALL.filter((k) => !horizon || k.kind === "resourcePack" || k.kind === "dataPack");
  // Opened on one list when asked (e.g. data packs after installing one), else mods or packs.
  let kind = $state<ContentKind>(
    untrack(() => router.params.kind) === "dataPack"
      ? "dataPack"
      : ["vanilla", "horizon"].includes(untrack(() => instance.loader))
        ? "resourcePack"
        : "mod",
  );
  const shown = $derived(kinds.find((k) => k.kind === kind)!);

  let filter = $state("");
  const visible = $derived(
    c.entries.filter(
      (e) =>
        e.kind === kind && `${e.title} ${e.fileName}`.toLowerCase().includes(filter.trim().toLowerCase()),
    ),
  );
  /** The row that shows what can be done with it. */
  let opened = $state<string | null>(null);
  const keyOf = (e: ContentEntry) => e.kind + e.fileName;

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

  const running = $derived(!!app.running[instance.id]);
  const searching = $derived(!!bisect.views[instance.id]);
  const boostMissing = $derived(c.boost?.filter((b) => !b.present) ?? []);
  const boostRunning = $derived(
    app.tasks.some((x) => x.instanceId === instance.id && x.kind === "boost" && x.status === "running"),
  );

  $effect(() => {
    void running;
    untrack(() => void c.checkChanged());
  });
  $effect(() => untrack(() => void c.load()));
  // The search for a broken mod switched mods on or off.
  $effect(() => {
    if (bisect.changed) untrack(() => void c.load());
  });
  // Content changes when install/update tasks for this instance finish.
  $effect(() => {
    const done = app.tasks.filter(
      (x) =>
        x.instanceId === instance.id &&
        x.status === "done" &&
        (x.kind === "install" || x.kind === "update" || x.kind === "boost"),
    ).length;
    if (done) untrack(() => void c.load());
  });
  $effect(() => {
    ui.dropHandler = (paths) => {
      const jars = paths.filter((p) => p.toLowerCase().endsWith(".jar"));
      const zips = kind === "mod" ? [] : paths.filter((p) => p.toLowerCase().endsWith(".zip"));
      if (!jars.length && !zips.length) return false;
      void c.add([
        ["mod", jars],
        [kind, zips],
      ]);
      return true;
    };
    return () => (ui.dropHandler = null);
  });

  async function addFiles() {
    const files = await openDialog({
      multiple: true,
      filters: [{ name: t(shown.key), extensions: kind === "mod" ? ["jar"] : ["zip"] }],
    });
    if (files) await c.add([[kind, [files].flat()]]);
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
    const e = c.entries.find((x) => x.kind === "mod" && x.fileName === i.file);
    replacing = { title: e?.title ?? i.name, provider: e?.provider ?? null, projectId: e?.projectId ?? null };
    replacingOpen = true;
  }

  const more = $derived.by((): MenuItem[] => {
    const items: MenuItem[] = [];
    if (kind === "mod" && !searching && c.entries.filter((e) => e.kind === "mod" && e.enabled).length > 1)
      items.push({
        icon: "bug",
        text: t("bisect.start"),
        hint: t("bisect.startHint"),
        disabled: running,
        run: () => bisect.start(instance.id),
      });
    if (!searching) items.push({ icon: "undo", text: t("instance.content.undo"), run: c.undo });
    if (c.entries.length)
      items.push({ icon: "search", text: t("instance.content.identify"), run: c.identify });
    items.push({
      icon: "folder",
      text: t("common.openFolder"),
      run: () => commands.openFolder({ kind: "content", id: instance.id, content: kind }),
    });
    return items;
  });
</script>

<div class="content">
  <div class="top">
    <div class="segmented" role="tablist">
      {#each kinds as k (k.kind)}
        <button role="tab" aria-selected={kind === k.kind} onclick={() => (kind = k.kind)}>
          {t(k.key)} <span class="faint">{c.count(k.kind)}</span>
        </button>
      {/each}
    </div>
    <input
      class="input filter"
      bind:value={filter}
      data-page-search
      placeholder={t("instance.content.search")}
      aria-label={t("instance.content.search")}
    />
    <div class="acts">
      <!-- One update button: check, or update everything once something is found. -->
      {#if c.updates?.length && !searching}
        <button class="btn strong" onclick={() => c.update(c.updates ?? [])}
          ><Icon name="download" size={16} />{t("instance.content.updateAll", {
            n: c.updates.length,
          })}</button
        >
      {:else if c.entries.length}
        <button class="btn" onclick={c.checkUpdates} disabled={c.checking}
          ><Icon name="refresh" size={16} />{t(
            c.checking ? "instance.content.checking" : "instance.content.checkUpdates",
          )}</button
        >
      {/if}
      <button class="btn" onclick={addFiles}
        ><Icon name="upload" size={16} />{t("instance.content.addFiles")}</button
      >
      <button class="btn strong" onclick={() => router.go("mods", { instance: instance.id, kind })}
        ><Icon name="plus" size={16} />{t("instance.content.add")}</button
      >
      <MoreMenu items={more} down />
    </div>
  </div>

  <div class="scroll">
    {#if horizon}<p class="small muted">{t("instance.content.horizonNote")}</p>{/if}
    {#if kind === "dataPack"}<p class="small muted">{t("instance.content.dataPacksHint")}</p>{/if}
    {#if c.changed}
      <Notice
        icon="refresh"
        title={t("instance.content.restartTitle")}
        text={t("instance.content.restartHint")}
        action={t("instance.content.restart")}
        actionIcon="play"
        busy={c.restarting}
        onaction={() => c.restart()}
      />
    {/if}
    {#if kind === "mod" && instance.loader === "vanilla"}
      <Notice
        icon="alert"
        title={t("mods.needsLoader.title")}
        text={t("mods.needsLoader.banner")}
        action={t("mods.needsLoader.switch")}
        onaction={() => switchToFabric(instance.id)}
      />
    {/if}
    {#if kind === "mod" && boostMissing.length}
      <Notice
        icon="cpu"
        title={t("boost.title")}
        text={t("boost.missing", { mods: boostMissing.map((b) => b.title).join(", ") })}
        action={t("boost.add")}
        actionIcon="plus"
        busy={boostRunning}
        onaction={() => app.installBoost(instance.id)}
      />
    {/if}
    {#if c.issues.length}
      <ModIssues
        issues={c.issues}
        oninstall={installDependency}
        onupdates={c.checkUpdates}
        onreplace={findReplacement}
        ondisable={c.disableFile}
      />
    {/if}

    {#if c.loading}
      {#each [1, 2, 3] as n (n)}<div class="skeleton"></div>{/each}
    {:else if !visible.length}
      <div class="empty card">
        <Icon name="layers" size={34} />
        {#if filter.trim()}
          <strong>{t("mods.noResults")}</strong>
        {:else}
          <strong>{t("instance.content.empty")}</strong>
          <span class="small">{t("instance.content.emptyHint")}</span>
        {/if}
      </div>
    {:else}
      <ul>
        {#each visible as e (keyOf(e))}
          <ContentRow
            entry={e}
            icon={shown.icon}
            about={c.describe(e)}
            update={c.updateFor(e)}
            gameVersion={instance.gameVersion}
            open={opened === keyOf(e)}
            onopen={() => (opened = opened === keyOf(e) ? null : keyOf(e))}
            ontoggle={() => c.toggle(e)}
            onupdate={(u) => c.update([u])}
            onversions={() => ((versionsFor = e), (versionsOpen = true))}
            onworlds={() => ((packWorlds = e), (packWorldsOpen = true))}
            onremove={() => c.remove(e)}
          />
        {/each}
      </ul>
    {/if}
  </div>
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
  <VersionsModal bind:open={versionsOpen} {instance} entry={versionsFor} onchanged={c.load} />
{/if}
{#if replacing}
  <ReplacementsModal
    bind:open={replacingOpen}
    {instance}
    kind="mod"
    title={replacing.title}
    provider={replacing.provider}
    projectId={replacing.projectId}
    oninstalled={c.load}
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
      void c.load();
    }}
  />
{/if}

<style>
  .content {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    height: 100%;
  }
  .top {
    /* Its menu opens over the rows. */
    position: relative;
    z-index: 2;
    display: flex;
    flex: none;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  .filter {
    flex: 1 1 9rem;
  }
  .acts {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
    margin-left: auto;
  }
  /* The page's one loud button is Play, so the main ones here are a step quieter. */
  .strong {
    background: var(--c-accent-soft);
  }
  .scroll {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-height: 0;
    /* The scrollbar beside the rows, not over them. */
    margin-right: calc(-1 * var(--sp-4));
    padding: 1px var(--sp-4) var(--sp-5) 1px;
    overflow: hidden auto;
    mask-image: linear-gradient(#000 calc(100% - var(--sp-5)), transparent);
  }
  .scroll > :global(*) {
    flex: none;
  }
  .scroll p {
    margin: 0;
  }
  .skeleton {
    height: 4.7rem;
  }
  ul {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 34rem), 1fr));
    gap: var(--sp-2) var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
</style>
