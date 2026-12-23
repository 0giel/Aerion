<script lang="ts">
  // The Cloud page: every world in the cloud, from every instance, with where its copy stands;
  // sorted by instance, size or date; every world of an instance at once; old copies cleared.
  import Icon from "./Icon.svelte";
  import CloudCopyList from "./CloudCopyList.svelte";
  import { cloud, cloudRows, type CloudRow } from "../stores/cloud.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { router } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { commands } from "../api";
  import type { CloudBackup, CloudWorld } from "../bindings";
  import { formatDecimal, formatRelative, t } from "../i18n/index.svelte";

  /** Bytes of every copy on the Drive, for the page's space bar. */
  let { ontotal }: { ontotal?: (bytes: number) => void } = $props();

  let chosen = $state.raw<CloudWorld[]>([]);
  type Sort = "instance" | "size" | "new";
  let sort = $state<Sort>("instance");
  let copies = $state.raw<CloudBackup[] | null>(null);
  let busy = $state<string | null>(null);
  /** The world whose copies are open. */
  let open = $state<string | null>(null);

  async function load() {
    // The local part first: the Drive list can take a moment.
    chosen = await cloud.overview();
    copies = await cloud.backups();
  }
  $effect(() => {
    void cloud.version;
    if (cloud.ready) void load();
  });

  /** Uploads started anywhere (the Worlds tab, after a game) show at once. */
  const sending = $derived(
    app.tasks
      .filter((x) => x.kind === "cloudUpload" && x.status === "running")
      .map((x) => `${x.instanceId}/${x.subject}`),
  );
  const rows = $derived(
    cloudRows(chosen, copies).map((r) => {
      // An instance still on this computer, even when none of its worlds is chosen here.
      const inst = app.instances.find((i) => i.id === r.instanceId);
      const here = inst ? { ...r, hasInstance: true, instanceName: inst.name } : r;
      return sending.includes(`${r.instanceId}/${r.name}`) ? { ...here, state: "uploading" as const } : here;
    }),
  );
  const onDrive = $derived((copies ?? []).reduce((n, b) => n + b.sizeBytes, 0));
  $effect(() => ontotal?.(onDrive));
  const newest = (r: CloudRow) => r.copies[0]?.created ?? 0;
  /** By instance: one group per instance. By size or date: one list, the instance in each row. */
  const groups = $derived.by(() => {
    if (sort !== "instance") {
      const by = sort === "size" ? (r: CloudRow) => r.sizeBytes : newest;
      return [{ name: "", id: "", rows: [...rows].sort((a, b) => by(b) - by(a)) }];
    }
    const out: { name: string; id: string; rows: CloudRow[] }[] = [];
    for (const r of rows) {
      const name = r.instanceName || t("cloud.noInstance");
      const last = out.at(-1);
      if (last?.name === name) last.rows.push(r);
      else out.push({ name, id: r.hasInstance ? r.instanceId : "", rows: [r] });
    }
    return out;
  });
  /** Copies past the newest of each world. */
  const older = (list: CloudRow[]) => list.flatMap((r) => r.copies.slice(1));
  const extra = $derived(older(rows));
  const bytes = (list: CloudBackup[]) => list.reduce((n, b) => n + b.sizeBytes, 0);

  const size = (b: number) =>
    b > 1 << 30 ? `${formatDecimal(b / (1 << 30))} GB` : `${formatDecimal(Math.max(0.1, b / (1 << 20)))} MB`;

  type Look = { icon: string; tone: string; label: string };
  function look(r: CloudRow): Look {
    switch (r.state) {
      case "synced":
        return { icon: "cloudCheck", tone: "ok", label: t("cloud.state.synced") };
      case "pending":
        return { icon: "cloudUp", tone: "warn", label: t("cloud.state.pending") };
      case "never":
        return { icon: "cloudUp", tone: "warn", label: t("cloud.state.never") };
      case "uploading":
        return { icon: "cloudUp", tone: "busy", label: t("cloud.state.uploading") };
      case "missing":
        return { icon: "cloudSlash", tone: "", label: t("cloud.state.missing") };
      default:
        return r.hasInstance
          ? { icon: "cloud", tone: "", label: t("cloud.state.off") }
          : { icon: "cloud", tone: "", label: t("cloud.state.driveOnly") };
    }
  }
  /** The world is on this computer, so it can be sent or switched on and off. */
  const local = (r: CloudRow) => r.hasInstance && r.state !== "missing" && (r.chosen || !!r.name);

  async function act(key: string, fn: () => Promise<unknown>) {
    busy = key;
    try {
      await fn();
    } catch (e) {
      cloud.fail(e);
    } finally {
      busy = null;
      await load();
    }
  }

  const send = (r: CloudRow) => act(`s:${r.key}`, () => commands.cloudUpload(r.instanceId, r.folder));
  const toggle = (r: CloudRow) =>
    act(`t:${r.key}`, () => commands.cloudSetWorld(r.instanceId, r.folder, !r.chosen));

  /** Keep only the newest copy of each of these worlds. */
  async function prune(list: CloudRow[], title: string) {
    const old = older(list);
    if (!old.length) return;
    const freed = size(bytes(old));
    const ok = await dialogs.confirm({
      title,
      text: t("cloud.pruneText", { copies: t("cloud.copies", { n: old.length }), size: freed }),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    await act("prune", async () => {
      for (const b of old) await commands.cloudDelete(b.id);
      toasts.success(t("cloud.pruned", { size: freed }));
    });
  }

  async function every(id: string, on: boolean) {
    await act(`e:${id}`, () => cloud.setInstance(id, on));
  }

  async function remove(r: CloudRow) {
    const ok = await dialogs.confirm({
      title: t("cloud.removeWorldTitle", { world: r.name }),
      text: r.chosen
        ? `${t("cloud.removeWorldText")} ${t("cloud.removeWorldKeep")}`
        : t("cloud.removeWorldText"),
      confirmLabel: t("cloud.removeWorld"),
      danger: true,
    });
    if (!ok) return;
    await act(`d:${r.key}`, async () => {
      if (r.chosen) await commands.cloudSetWorld(r.instanceId, r.folder, false);
      for (const b of r.copies) await commands.cloudDelete(b.id);
    });
  }
</script>

<div class="col gap-2">
  <div class="row gap-2">
    <span class="label grow">{t("cloud.worlds")}</span>
    {#if copies === null}<span class="spinner"></span>{:else if copies.length}<span class="tiny faint"
        >{t("cloud.onDrive", { size: size(onDrive), copies: t("cloud.copies", { n: copies.length }) })}</span
      >{/if}
  </div>
  {#if rows.length}
    <div class="row gap-2 wrap">
      <div class="segmented" role="group" aria-label={t("cloud.sort")}>
        {#each [["instance", "cloud.sortInstance"], ["size", "cloud.sortSize"], ["new", "cloud.sortNew"]] as [k, key] (k)}
          <button aria-pressed={sort === k} onclick={() => (sort = k as Sort)}>{t(key)}</button>
        {/each}
      </div>
      <span class="grow"></span>
      {#if extra.length}
        <button
          class="btn sm ghost"
          title={t("cloud.pruneAllHint")}
          disabled={!!busy}
          onclick={() => prune(rows, t("cloud.pruneAllTitle"))}
          >{#if busy === "prune"}<span class="spinner"></span>{:else}<Icon name="eraser" size={14} />{/if}{t(
            "cloud.pruneAll",
          )} · {size(bytes(extra))}</button
        >
      {/if}
    </div>
  {/if}
  {#if copies !== null && !rows.length}
    <span class="hint">{t("cloud.noWorlds")}</span>
  {/if}
  {#each groups as g (g.name)}
    <div class="group col">
      {#if g.name}
        <div class="row gap-2 group-head">
          <span class="tiny faint group-name truncate grow">{g.name}</span>
          {#if g.id}
            {@const on = !!cloud.status?.every.includes(g.id)}
            <button
              class="every tiny"
              aria-pressed={on}
              title={t("cloud.everyHint")}
              disabled={!!busy}
              onclick={() => every(g.id, !on)}
              >{#if busy === `e:${g.id}`}<span class="spinner"></span>{:else}<Icon
                  name={on ? "cloudCheck" : "cloud"}
                  size={13}
                />{/if}{t("cloud.every")}</button
            >
          {/if}
        </div>
      {/if}
      {#each g.rows as r (r.key)}
        {@const l = look(r)}
        <div class="world row gap-2">
          <span class="state {l.tone}" title={l.label}
            >{#if r.state === "uploading"}<span class="spinner"></span>{:else}<Icon
                name={l.icon}
                size={16}
              />{/if}</span
          >
          <div class="col grow" style="min-width:0">
            <span class="small truncate"
              >{r.name}{#if !g.name}<span class="tiny faint">
                  · {r.instanceName || t("cloud.noInstance")}</span
                >{/if}</span
            >
            <span class="tiny faint truncate"
              ><span class="label {l.tone}">{l.label}</span>{#if r.copies.length}&nbsp;· {t(
                  "cloud.lastCopy",
                  {
                    when: formatRelative(Math.floor(r.copies[0].created / 1000)),
                  },
                )}
                · {size(r.sizeBytes)} · {t("cloud.copies", { n: r.copies.length })}{/if}</span
            >
          </div>
          {#if r.copies.length}
            <button
              class="btn sm ghost"
              aria-expanded={open === r.key}
              title={t("cloud.historyHint")}
              onclick={() => (open = open === r.key ? null : r.key)}
              ><Icon name="clock" size={14} />{t("cloud.history")}</button
            >
          {/if}
          {#if local(r) && (r.state === "pending" || r.state === "never")}
            <button class="btn sm ghost" disabled={!!busy} onclick={() => send(r)}
              >{#if busy === `s:${r.key}`}<span class="spinner"></span>{:else}<Icon
                  name="cloudUp"
                  size={14}
                />{/if}{t("instance.worlds.cloudSend")}</button
            >
          {/if}
          {#if local(r)}
            <button
              class="icon-btn sm toggle"
              aria-pressed={r.chosen}
              aria-label={t("instance.worlds.cloudToggle")}
              title={r.chosen ? t("instance.worlds.cloudOn") : t("instance.worlds.cloudOff")}
              disabled={!!busy}
              onclick={() => toggle(r)}><Icon name={r.chosen ? "cloudCheck" : "cloud"} size={15} /></button
            >
          {/if}
          {#if r.hasInstance}
            <button
              class="icon-btn sm"
              aria-label={t("cloud.openInstance")}
              title={t("cloud.openInstance")}
              onclick={() => router.go("instance", { id: r.instanceId, tab: "worlds" })}
              ><Icon name="arrowRight" size={15} /></button
            >
          {/if}
          {#if r.copies.length || r.chosen}
            <button
              class="icon-btn sm"
              aria-label={t("cloud.removeWorld")}
              title={t("cloud.removeWorld")}
              disabled={!!busy}
              onclick={() => remove(r)}
              >{#if busy === `d:${r.key}`}<span class="spinner"></span>{:else}<Icon
                  name="trash"
                  size={14}
                />{/if}</button
            >
          {/if}
        </div>
        {#if open === r.key && r.copies.length}
          <div class="history">
            {#if r.copies.length > 1}
              <div class="row prune-one">
                <button
                  class="btn sm ghost"
                  disabled={!!busy}
                  onclick={() => prune([r], t("cloud.pruneWorldTitle", { world: r.name || r.folder }))}
                  ><Icon name="eraser" size={14} />{t("cloud.pruneWorld", {
                    size: size(bytes(r.copies.slice(1))),
                  })}</button
                >
              </div>
            {/if}
            <CloudCopyList
              copies={r.copies}
              target={r.hasInstance ? r.instanceId : null}
              onchange={() => void load()}
            />
          </div>
        {/if}
      {/each}
    </div>
  {/each}
</div>

<style>
  .group {
    gap: 2px;
  }
  .group-name {
    padding: 0 0.2rem 0.15rem;
  }
  .group-head {
    padding-right: 0.2rem;
  }
  .every {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    padding: 0.15rem 0.55rem;
    border: 1px solid var(--c-border);
    border-radius: 999px;
    background: none;
    color: var(--c-text-muted);
    font-weight: 600;
    cursor: pointer;
  }
  .every:hover {
    color: var(--c-text);
  }
  .every[aria-pressed="true"] {
    border-color: color-mix(in srgb, var(--c-accent) 55%, transparent);
    background: color-mix(in srgb, var(--c-accent) 14%, transparent);
    color: var(--c-accent);
  }
  .group + .group {
    margin-top: var(--sp-2);
  }
  .prune-one {
    justify-content: flex-end;
    margin-bottom: 0.2rem;
  }
  .world {
    padding: 0.4rem 0.55rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
  }
  .state {
    width: 22px;
    flex: none;
    display: grid;
    place-items: center;
    color: var(--c-text-faint);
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
  .label.ok,
  .label.warn,
  .label.busy {
    font-weight: 600;
  }
  .history {
    padding: 0.35rem 0.55rem 0.45rem calc(22px + 0.55rem + var(--sp-2));
    margin-top: -2px;
    border-radius: 0 0 var(--r-sm) var(--r-sm);
    background: color-mix(in srgb, var(--c-surface-2) 55%, transparent);
  }
  .toggle[aria-pressed="true"] {
    color: var(--c-accent);
  }
</style>
