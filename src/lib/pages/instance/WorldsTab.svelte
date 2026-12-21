<script lang="ts">
  // Worlds of the instance and their zip backups (manual, automatic, restore).
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import { router } from "../../stores/router.svelte";
  import CloudCopyList from "../../components/CloudCopyList.svelte";
  import { app } from "../../stores/app.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { commands, errorMessage, worldIconUrl, type Instance } from "../../api";
  import type { CloudBackup, WorldBackup, WorldInfo, WorldSync } from "../../bindings";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let { instance }: { instance: Instance } = $props();
  let worlds = $state.raw<WorldInfo[] | null>(null);
  let backups = $state.raw<WorldBackup[]>([]);
  let busy = $state<string | null>(null);
  const running = $derived(!!app.running[instance.id]);
  let cloudOn = $state.raw<string[]>([]);
  let cloudList = $state.raw<CloudBackup[]>([]);
  let cloudState = $state.raw<Record<string, WorldSync>>({});

  const size = (b: number) =>
    b > 1 << 30 ? `${(b / (1 << 30)).toFixed(1)} GB` : `${Math.max(0.1, b / (1 << 20)).toFixed(1)} MB`;

  async function load() {
    const id = instance.id;
    [worlds, backups] = await Promise.all([
      commands.listWorlds(id).catch(() => []),
      commands.listWorldBackups(id).catch(() => []),
    ]);
  }
  $effect(() => {
    void instance.id;
    void load();
  });

  async function loadCloud() {
    const id = instance.id;
    if (!cloud.ready) {
      cloudOn = [];
      cloudList = [];
      cloudState = {};
      return;
    }
    const [all, list] = await Promise.all([cloud.overview(), cloud.backups()]);
    const mine = all.filter((w) => w.instanceId === id);
    cloudOn = mine.map((w) => w.folder);
    cloudState = Object.fromEntries(mine.map((w) => [w.folder, w.state]));
    cloudList = list;
  }
  $effect(() => {
    if (!cloud.status) void cloud.load();
  });
  $effect(() => {
    void instance.id;
    void cloud.ready;
    void cloud.version;
    void loadCloud();
    // A restore from the cloud also adds a local backup.
    if (cloud.version) void load();
  });

  const uploading = (name: string) =>
    app.tasks.some(
      (x) =>
        x.kind === "cloudUpload" &&
        x.status === "running" &&
        x.instanceId === instance.id &&
        x.subject === name,
    );

  async function toggleCloud(w: WorldInfo) {
    const on = !cloudOn.includes(w.folder);
    try {
      cloudOn = await commands.cloudSetWorld(instance.id, w.folder, on);
      // The first copy goes up right away.
      if (on) await commands.cloudUpload(instance.id, w.folder);
    } catch (e) {
      cloud.fail(e);
    }
    void loadCloud();
  }

  async function setEvery(on: boolean) {
    await cloud.setInstance(instance.id, on);
    void loadCloud();
  }

  async function upload(w: WorldInfo) {
    try {
      await commands.cloudUpload(instance.id, w.folder);
    } catch (e) {
      cloud.fail(e);
    }
  }

  /** A world from another instance or computer: it comes in beside any world here. */
  async function restoreCloud(b: CloudBackup) {
    try {
      await commands.cloudRestore(instance.id, b, false);
    } catch (e) {
      cloud.fail(e);
    }
  }

  async function removeCloud(b: CloudBackup) {
    const ok = await dialogs.confirm({
      title: t("cloud.deleteTitle"),
      text: t("cloud.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    busy = `c:${b.id}`;
    try {
      await commands.cloudDelete(b.id);
      cloudList = cloudList.filter((x) => x.id !== b.id);
    } catch (e) {
      cloud.fail(e);
    } finally {
      busy = null;
    }
  }

  /** Where the copy of a chosen world stands: icon, colour and words. */
  function syncLook(w: WorldInfo) {
    let st = uploading(w.name) ? "uploading" : (cloudState[w.folder] ?? "never");
    // No copy left on the Drive (deleted there by hand): not sent after all.
    if ((st === "synced" || st === "pending") && !cloudOf(w.folder).length) st = "never";
    const icon = st === "synced" ? "cloudCheck" : "cloudUp";
    const tone = st === "synced" ? "ok" : st === "uploading" ? "busy" : "warn";
    return { icon, tone, label: t(`cloud.state.${st}`) };
  }

  const cloudOf = (folder: string) =>
    cloudList.filter((b) => b.instanceId === instance.id && b.world === folder);
  const fromElsewhere = $derived(
    cloudList.filter((b) => b.instanceId !== instance.id || !worlds?.some((w) => w.folder === b.world)),
  );
  /** Instance it came from, with the game version unless the name already says it. */
  const from = (b: CloudBackup) => {
    const name = b.instanceName || "?";
    return b.gameVersion && !name.includes(b.gameVersion) ? `${name} (${b.gameVersion})` : name;
  };
  const when = (ms: number) => formatRelative(Math.floor(ms / 1000));

  async function run(key: string, fn: () => Promise<unknown>, ok?: string) {
    busy = key;
    try {
      await fn();
      if (ok) toasts.success(ok);
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = null;
    }
  }

  async function restore(b: WorldBackup) {
    const ok = await dialogs.confirm({
      title: t("instance.worlds.restoreTitle", { world: b.world }),
      text: t("instance.worlds.restoreText"),
      confirmLabel: t("instance.worlds.restore"),
    });
    if (ok)
      await run(
        `r:${b.file}`,
        () => commands.restoreWorldBackup(instance.id, b.file),
        t("instance.worlds.restored"),
      );
  }

  async function remove(b: WorldBackup) {
    const ok = await dialogs.confirm({
      title: t("instance.worlds.deleteBackupTitle"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (ok) await run(`d:${b.file}`, () => commands.deleteWorldBackup(instance.id, b.file));
  }

  const backupsOf = (folder: string) => backups.filter((b) => b.world === folder);
  const orphaned = $derived(backups.filter((b) => !worlds?.some((w) => w.folder === b.world)));
</script>

<div class="col gap-3">
  <div class="row">
    <span class="hint grow">{t("instance.worlds.hint")}</span>
    <button class="btn sm ghost" onclick={() => commands.openFolder({ kind: "gameDir", id: instance.id })}
      ><Icon name="folder" size={14} />{t("common.openFolder")}</button
    >
  </div>
  {#if cloud.status?.available && !cloud.ready}
    <div class="cloud-ask row gap-2">
      <Icon name={cloud.status.needsReconnect ? "cloudSlash" : "cloud"} size={18} />
      <span class="small grow"
        >{cloud.status.needsReconnect ? t("cloud.ended") : t("instance.worlds.cloudAsk")}</span
      >
      {#if cloud.connecting}
        <span class="spinner"></span>
        <button class="btn sm ghost" onclick={() => cloud.cancel()}>{t("common.cancel")}</button>
      {:else}
        <button class="btn sm" onclick={() => cloud.connect()}
          >{cloud.status.needsReconnect ? t("cloud.reconnect") : t("cloud.connect")}</button
        >
      {/if}
    </div>
  {/if}
  {#if cloud.ready}
    <div class="cloud-ask row gap-3">
      <div class="grow">
        <Switch
          label={t("cloud.everyLong")}
          hint={t("cloud.everyHint")}
          checked={!!cloud.status?.every.includes(instance.id)}
          onchange={(v) => void setEvery(v)}
        />
      </div>
      <button class="btn sm ghost" onclick={() => router.go("cloud")}
        ><Icon name="cloud" size={14} />{t("cloud.manage")}</button
      >
    </div>
  {/if}
  {#if worlds === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !worlds.length && !orphaned.length && !fromElsewhere.length}
    <div class="empty card">
      <Icon name="globe" size={32} />
      <p class="muted">{t("instance.worlds.empty")}</p>
    </div>
  {:else}
    {#each worlds as w (w.folder)}
      {@const list = backupsOf(w.folder)}
      {@const inCloud = cloudOf(w.folder)}
      {@const on = cloudOn.includes(w.folder)}
      <article class="world card col gap-2">
        <div class="row">
          {#if w.hasIcon}<img class="wicon" src={worldIconUrl(instance.id, w.folder)} alt="" />{:else}<span
              class="wicon"><Icon name="globe" size={20} /></span
            >{/if}
          <div class="col gap-1 grow" style="min-width:0">
            <strong class="truncate">{w.name}</strong>
            <span class="tiny faint truncate"
              >{w.folder} · {formatRelative(w.lastPlayed)} · {size(w.sizeBytes)}{#if cloud.ready && on}&nbsp;· <span
                  class="sync {syncLook(w).tone}">{syncLook(w).label}</span
                >{/if}</span
            >
          </div>
          {#if cloud.ready}
            {#if on}
              <button
                class="btn sm ghost"
                disabled={uploading(w.name)}
                title={t("instance.worlds.cloudSendHint")}
                onclick={() => upload(w)}
                >{#if uploading(w.name)}<span class="spinner"></span>{:else}<Icon
                    name="cloudUp"
                    size={14}
                  />{/if}{t("instance.worlds.cloudSend")}</button
              >
            {/if}
            <button
              class="icon-btn sm cloud-toggle"
              aria-pressed={on}
              aria-label={t("instance.worlds.cloudToggle")}
              title={on
                ? `${t("instance.worlds.cloudOn")} · ${syncLook(w).label}`
                : t("instance.worlds.cloudOff")}
              onclick={() => toggleCloud(w)}
              ><span class={on ? syncLook(w).tone : ""}
                ><Icon name={on ? syncLook(w).icon : "cloud"} size={16} /></span
              ></button
            >
          {/if}
          <button
            class="btn sm"
            disabled={!!busy}
            onclick={() =>
              run(
                `b:${w.folder}`,
                () => commands.backupWorld(instance.id, w.folder),
                t("instance.worlds.backedUp"),
              )}
            >{#if busy === `b:${w.folder}`}<span class="spinner"></span>{:else}<Icon
                name="download"
                size={14}
              />{/if}{t("instance.worlds.backup")}</button
          >
        </div>
        {#if inCloud.length}
          <div class="cloud-copies">
            <CloudCopyList
              copies={inCloud}
              target={instance.id}
              limit={1}
              onchange={() => void loadCloud()}
            />
          </div>
        {/if}
        {#if list.length}
          <ul class="backups">
            {#each list as b (b.file)}
              <li class="row">
                <Icon name="clock" size={13} />
                <span class="small grow"
                  >{formatRelative(b.created)} · {size(b.sizeBytes)}{#if b.auto}
                    <span class="badge">{t("instance.worlds.auto")}</span>{/if}</span
                >
                <button
                  class="btn sm ghost"
                  disabled={!!busy || running}
                  title={running ? t("instance.worlds.closeGame") : ""}
                  onclick={() => restore(b)}
                  ><Icon name="undo" size={13} />{t("instance.worlds.restore")}</button
                >
                <button
                  class="icon-btn sm"
                  aria-label={t("common.delete")}
                  disabled={!!busy}
                  onclick={() => remove(b)}><Icon name="trash" size={14} /></button
                >
              </li>
            {/each}
          </ul>
        {/if}
      </article>
    {/each}
    {#if fromElsewhere.length}
      <details class="world card col gap-2">
        <summary class="row gap-2"
          ><Icon name="cloud" size={16} /><strong class="grow">{t("instance.worlds.cloudElsewhere")}</strong
          ><span class="badge">{fromElsewhere.length}</span></summary
        >
        <span class="hint">{t("instance.worlds.cloudElsewhereHint")}</span>
        <ul class="backups flat">
          {#each fromElsewhere as b (b.id)}
            <li class="row">
              <span class="small grow truncate"
                ><strong>{b.worldName}</strong> · {from(b)} · {when(b.created)} · {size(b.sizeBytes)}</span
              >
              <button class="btn sm ghost" disabled={!!busy || running} onclick={() => restoreCloud(b)}
                ><Icon name="download" size={13} />{t("instance.worlds.restoreHere")}</button
              >
              <button
                class="icon-btn sm"
                aria-label={t("common.delete")}
                disabled={!!busy}
                onclick={() => removeCloud(b)}><Icon name="trash" size={14} /></button
              >
            </li>
          {/each}
        </ul>
      </details>
    {/if}
    {#if orphaned.length}
      <article class="world card col gap-2">
        <strong>{t("instance.worlds.deletedWorlds")}</strong>
        <ul class="backups">
          {#each orphaned as b (b.file)}
            <li class="row">
              <span class="small grow">{b.world} · {formatRelative(b.created)} · {size(b.sizeBytes)}</span>
              <button class="btn sm ghost" disabled={!!busy || running} onclick={() => restore(b)}
                ><Icon name="undo" size={13} />{t("instance.worlds.restore")}</button
              >
              <button
                class="icon-btn sm"
                aria-label={t("common.delete")}
                disabled={!!busy}
                onclick={() => remove(b)}><Icon name="trash" size={14} /></button
              >
            </li>
          {/each}
        </ul>
      </article>
    {/if}
  {/if}
</div>

<style>
  .wicon {
    width: 40px;
    height: 40px;
    flex: none;
    border-radius: var(--r-sm);
    display: grid;
    place-items: center;
    background: var(--c-surface-2);
    color: var(--c-text-faint);
    image-rendering: pixelated;
    object-fit: cover;
  }
  .backups {
    list-style: none;
    margin: 0;
    padding: 0 0 0 calc(40px + var(--sp-2));
    display: grid;
    gap: 2px;
    color: var(--c-text-muted);
  }
  .cloud-copies {
    padding-left: calc(40px + var(--sp-2));
  }
  .backups li {
    gap: var(--sp-2);
  }
  .backups .badge {
    margin-left: 0.35rem;
  }
  .backups.flat {
    padding-left: 0;
  }
  .cloud-toggle > span {
    display: grid;
  }
  .ok {
    color: var(--c-success);
  }
  .warn {
    color: var(--c-warning);
  }
  .busy {
    color: var(--c-accent);
  }
  .sync {
    font-weight: 600;
  }
  .cloud-ask {
    padding: 0.55rem 0.8rem;
    border-radius: var(--r-md);
    border: 1px dashed var(--c-border);
    color: var(--c-text-muted);
  }
  details > summary {
    cursor: pointer;
    list-style: none;
  }
  details > summary::-webkit-details-marker {
    display: none;
  }
  details[open] > summary {
    margin-bottom: var(--sp-2);
  }
  .empty {
    display: grid;
    justify-items: center;
    gap: var(--sp-2);
    padding: var(--sp-5);
    color: var(--c-text-faint);
  }
</style>
