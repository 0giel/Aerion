<script lang="ts">
  // The worlds of the instance, each with Play and its copies. What is known and done is in
  // worlds.svelte.ts.
  import { untrack } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import CopyList from "./CopyList.svelte";
  import WorldRow from "./WorldRow.svelte";
  import { Worlds } from "./worlds.svelte";
  import { app } from "../../stores/app.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { router } from "../../stores/router.svelte";
  import { commands, type Instance } from "../../api";
  import type { CloudBackup } from "../../bindings";
  import { formatBytes, formatRelative, t } from "../../i18n/index.svelte";

  let { instance }: { instance: Instance } = $props();
  const worlds = new Worlds(() => instance);
  /** From so many on there is a search. */
  const MANY = 8;
  const running = $derived(!!app.running[instance.id]);

  let query = $state("");
  const wanted = $derived((worlds.list?.length ?? 0) >= MANY ? query.trim().toLowerCase() : "");
  const shown = $derived(
    (worlds.list ?? []).filter((w) => `${w.name} ${w.folder}`.toLowerCase().includes(wanted)),
  );
  let opened = $state<string | null>(null);

  // Read again when the game ends: a new world may be there.
  $effect(() => {
    void running;
    untrack(() => void worlds.load());
  });
  $effect(() => {
    if (!cloud.status) void cloud.load();
  });
  $effect(() => {
    void cloud.ready;
    const again = cloud.version;
    untrack(() => {
      void worlds.loadCloud();
      // A restore from the cloud also adds a local backup.
      if (again) void worlds.load();
    });
  });

  /** The instance it came from, with the game version unless the name already says it. */
  function from(b: CloudBackup) {
    const name = b.instanceName || "?";
    return b.gameVersion && !name.includes(b.gameVersion) ? `${name} (${b.gameVersion})` : name;
  }
</script>

<div class="tab-top">
  {#if (worlds.list?.length ?? 0) >= MANY}
    <input
      class="input tab-find"
      bind:value={query}
      data-page-search
      placeholder={t("instance.worlds.search")}
      aria-label={t("instance.worlds.search")}
    />
  {:else}
    <span class="small muted hint-text">{t("instance.worlds.hint")}</span>
  {/if}
  <div class="tab-acts">
    <button class="btn" onclick={() => commands.openFolder({ kind: "gameDir", id: instance.id })}
      ><Icon name="folder" size={16} />{t("common.openFolder")}</button
    >
  </div>
</div>

<div class="tab-scroll">
  {#if cloud.status?.available && !cloud.ready}
    <div class="cloud">
      <Icon name={cloud.status.needsReconnect ? "cloudSlash" : "cloud"} size={20} />
      <span class="grow">{t(cloud.status.needsReconnect ? "cloud.ended" : "instance.worlds.cloudAsk")}</span>
      {#if cloud.connecting}
        <span class="spinner"></span>
        <button class="btn sm ghost" onclick={() => cloud.cancel()}>{t("common.cancel")}</button>
      {:else}
        <button class="btn sm" onclick={() => cloud.connect()}
          >{t(cloud.status.needsReconnect ? "cloud.reconnect" : "cloud.connect")}</button
        >
      {/if}
    </div>
  {:else if cloud.ready}
    <div class="cloud">
      <div class="grow">
        <Switch
          label={t("cloud.everyLong")}
          hint={t("cloud.everyHint")}
          checked={!!cloud.status?.every.includes(instance.id)}
          onchange={(v) => void worlds.setEvery(v)}
        />
      </div>
      <button class="btn sm" onclick={() => router.go("cloud")}
        ><Icon name="cloud" size={14} />{t("cloud.manage")}</button
      >
    </div>
  {/if}

  {#if worlds.list === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !worlds.list.length && !worlds.orphaned.length && !worlds.fromElsewhere.length}
    <div class="empty card">
      <Icon name="globe" size={34} />
      <p>{t("instance.worlds.empty")}</p>
    </div>
  {:else}
    <ul class="row-grid">
      {#each shown as w (w.folder)}
        <WorldRow
          inst={instance}
          {worlds}
          world={w}
          open={opened === w.folder}
          onopen={() => (opened = opened === w.folder ? null : w.folder)}
        />
      {/each}
    </ul>
    {#if wanted && !shown.length}<p class="muted">{t("mods.noResults")}</p>{/if}
    {#if worlds.fromElsewhere.length}
      <details class="card">
        <summary
          ><Icon name="cloud" size={18} /><strong>{t("instance.worlds.cloudElsewhere")}</strong><span
            class="badge">{worlds.fromElsewhere.length}</span
          ></summary
        >
        <p class="small muted">{t("instance.worlds.cloudElsewhereHint")}</p>
        <CopyList
          copies={worlds.fromElsewhere.map((b) => ({
            key: b.id,
            text: `${b.worldName} · ${from(b)} · ${formatRelative(Math.floor(b.created / 1000))} · ${formatBytes(b.sizeBytes)}`,
            restore: () => worlds.restoreCloud(b),
            remove: () => worlds.removeCloud(b),
          }))}
          action={t("instance.worlds.restoreHere")}
          busy={!!worlds.busy}
          {running}
        />
      </details>
    {/if}
    {#if worlds.orphaned.length}
      <details class="card">
        <summary
          ><Icon name="clock" size={18} /><strong>{t("instance.worlds.deletedWorlds")}</strong><span
            class="badge">{worlds.orphaned.length}</span
          ></summary
        >
        <CopyList
          copies={worlds.orphaned.map((b) => ({
            key: b.file,
            text: `${b.world} · ${formatRelative(b.created)} · ${formatBytes(b.sizeBytes)}`,
            auto: b.auto,
            restore: () => worlds.restore(b),
            remove: () => worlds.remove(b),
          }))}
          action={t("instance.worlds.restore")}
          busy={!!worlds.busy}
          {running}
        />
      </details>
    {/if}
  {/if}
</div>

<style>
  .hint-text {
    flex: 1 1 20rem;
  }
  .cloud {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding: 0.55rem 0.9rem;
    border: 1px dashed var(--c-border);
    border-radius: var(--r-lg);
    color: var(--c-text-muted);
  }
  summary {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    cursor: pointer;
    list-style: none;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  details[open] > summary {
    margin-bottom: var(--sp-2);
  }
</style>
