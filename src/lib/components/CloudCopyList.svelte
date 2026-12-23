<script lang="ts">
  // Copies of one world on Google Drive, newest first: bring one back over the world, beside it
  // as a new world, or delete it. Without a target instance, each copy can go into any instance.
  import Icon from "./Icon.svelte";
  import { cloud } from "../stores/cloud.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { app } from "../stores/app.svelte";
  import { commands } from "../api";
  import type { CloudBackup } from "../bindings";
  import { formatDecimal, formatRelative, i18n, t } from "../i18n/index.svelte";

  let {
    copies,
    target,
    limit = 0,
    onchange,
  }: {
    copies: CloudBackup[];
    /** The instance the world belongs to here; `null`: choose one per copy. */
    target: string | null;
    /** Show only this many until "older copies" is clicked (0: all). */
    limit?: number;
    onchange?: () => void;
  } = $props();

  let busy = $state<string | null>(null);
  let all = $state(false);
  const shown = $derived(limit && !all ? copies.slice(0, limit) : copies);
  const running = (id: string) => !!app.running[id];

  const size = (b: number) =>
    b > 1 << 30 ? `${formatDecimal(b / (1 << 30))} GB` : `${formatDecimal(Math.max(0.1, b / (1 << 20)))} MB`;
  const when = (ms: number) =>
    new Intl.DateTimeFormat(i18n.locale, { dateStyle: "medium", timeStyle: "short" }).format(ms);

  async function restore(id: string, b: CloudBackup, asCopy: boolean, ask = !asCopy) {
    if (ask) {
      const ok = await dialogs.confirm({
        title: t("instance.worlds.restoreTitle", { world: b.worldName }),
        text: t("instance.worlds.restoreText"),
        confirmLabel: t("instance.worlds.restore"),
      });
      if (!ok) return;
    }
    busy = b.id;
    try {
      await commands.cloudRestore(id, b, asCopy);
    } catch (e) {
      cloud.fail(e);
    } finally {
      busy = null;
    }
  }

  async function remove(b: CloudBackup) {
    const ok = await dialogs.confirm({
      title: t("cloud.deleteTitle"),
      text: t("cloud.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    busy = b.id;
    try {
      await commands.cloudDelete(b.id);
      onchange?.();
    } catch (e) {
      cloud.fail(e);
    } finally {
      busy = null;
    }
  }
</script>

<ul class="copies">
  {#each shown as b, i (b.id)}
    <li class="row gap-2">
      <Icon name="clock" size={13} />
      <span class="small grow truncate"
        >{when(b.created)}
        <span class="faint">· {formatRelative(Math.floor(b.created / 1000))} · {size(b.sizeBytes)}</span
        >{#if i === 0}
          <span class="badge accent">{t("cloud.newest")}</span>{/if}</span
      >
      {#if target}
        {@const id = target}
        <button
          class="btn sm ghost"
          disabled={!!busy || running(id)}
          title={running(id) ? t("instance.worlds.closeGame") : t("cloud.restoreHint")}
          onclick={() => restore(id, b, false)}
          ><Icon name="undo" size={13} />{t("instance.worlds.restore")}</button
        >
        <button
          class="btn sm ghost"
          disabled={!!busy || running(id)}
          title={running(id) ? t("instance.worlds.closeGame") : t("cloud.asCopyHint")}
          onclick={() => restore(id, b, true)}
          >{#if busy === b.id}<span class="spinner"></span>{:else}<Icon name="copy" size={13} />{/if}{t(
            "cloud.asCopy",
          )}</button
        >
      {:else}
        <select
          class="select into"
          aria-label={t("cloud.downloadInto")}
          disabled={!!busy}
          onchange={(e) => {
            const el = e.currentTarget;
            const id = el.value;
            el.value = "";
            // Another instance's world never overwrites one here: on a clash it lands beside it.
            if (id) void restore(id, b, false, false);
          }}
        >
          <option value="">{t("cloud.downloadInto")}</option>
          {#each app.instances as inst (inst.id)}
            <option value={inst.id} disabled={running(inst.id)}>{inst.name}</option>
          {/each}
        </select>
      {/if}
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
  .into {
    width: auto;
    max-width: 13rem;
    height: 28px;
    font-size: 0.86rem;
  }
  .badge {
    margin-left: 0.35rem;
  }
  .more {
    margin-left: -0.4rem;
  }
</style>
