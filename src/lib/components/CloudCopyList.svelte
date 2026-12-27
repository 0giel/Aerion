<script lang="ts">
  // Copies of one world on Google Drive in its instance, newest first: bring one back over the
  // world, beside it as a new world, or delete it.
  import Icon from "./Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { deleteCopy, restoreCopy, type RestoreWay } from "../cloudCopy";
  import type { CloudBackup } from "../bindings";
  import { formatBytes, formatRelative, i18n, t } from "../i18n/index.svelte";

  let {
    copies,
    target,
    limit = 0,
    onchange,
  }: {
    copies: CloudBackup[];
    /** The instance the world belongs to. */
    target: string;
    /** Show only this many until "older copies" is clicked (0: all). */
    limit?: number;
    onchange?: () => void;
  } = $props();

  let busy = $state<string | null>(null);
  let all = $state(false);
  const shown = $derived(limit && !all ? copies.slice(0, limit) : copies);
  const running = $derived(!!app.running[target]);

  const when = (ms: number) =>
    new Intl.DateTimeFormat(i18n.locale, { dateStyle: "medium", timeStyle: "short" }).format(ms);

  async function run(b: CloudBackup, act: () => Promise<unknown>) {
    busy = b.id;
    await act();
    busy = null;
  }
  const restore = (b: CloudBackup, way: RestoreWay) => run(b, () => restoreCopy(target, b, way));
  const remove = (b: CloudBackup) => run(b, async () => (await deleteCopy(b)) && onchange?.());
</script>

<ul class="copies">
  {#each shown as b, i (b.id)}
    <li class="row gap-2">
      <Icon name="clock" size={13} />
      <span class="small grow truncate"
        >{when(b.created)}
        <span class="faint"
          >· {formatRelative(Math.floor(b.created / 1000))} · {formatBytes(b.sizeBytes)}</span
        >{#if i === 0}
          <span class="badge accent">{t("cloud.newest")}</span>{/if}</span
      >
      <button
        class="btn sm ghost"
        disabled={!!busy || running}
        title={running ? t("instance.worlds.closeGame") : t("cloud.restoreHint")}
        onclick={() => restore(b, "over")}
        ><Icon name="undo" size={13} />{t("instance.worlds.restore")}</button
      >
      <button
        class="btn sm ghost"
        disabled={!!busy || running}
        title={running ? t("instance.worlds.closeGame") : t("cloud.asCopyHint")}
        onclick={() => restore(b, "beside")}
        >{#if busy === b.id}<span class="spinner"></span>{:else}<Icon name="copy" size={13} />{/if}{t(
          "cloud.asCopy",
        )}</button
      >
      <button
        class="icon-btn sm"
        aria-label={t("common.delete")}
        title={t("common.delete")}
        disabled={!!busy}
        onclick={() => remove(b)}><Icon name="trash" size={14} /></button
      >
    </li>
  {/each}
  {#if limit && copies.length > limit}
    <li>
      <button class="btn sm ghost more" onclick={() => (all = !all)}
        ><Icon name={all ? "chevronUp" : "chevronDown"} size={13} />{all
          ? t("cloud.fewerCopies")
          : t("cloud.olderCopies", { n: copies.length - limit })}</button
      >
    </li>
  {/if}
</ul>

<style>
  .copies {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    gap: 2px;
    color: var(--c-text-muted);
  }
  .badge {
    margin-left: 0.35rem;
  }
  .more {
    margin-left: -0.4rem;
  }
</style>
