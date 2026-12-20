<script lang="ts">
  // Settings → Data: every world in the cloud, from every instance, with where its copy stands.
  import Icon from "./Icon.svelte";
  import CloudCopyList from "./CloudCopyList.svelte";
  import { cloud, cloudRows, type CloudRow } from "../stores/cloud.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { router } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { commands } from "../api";
  import type { CloudBackup, CloudWorld } from "../bindings";
  import { formatRelative, t } from "../i18n/index.svelte";

  let chosen = $state.raw<CloudWorld[]>([]);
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
    cloudRows(chosen, copies).map((r) =>
      sending.includes(`${r.instanceId}/${r.name}`) ? { ...r, state: "uploading" as const } : r,
    ),
  );
  const total = $derived((copies ?? []).reduce((n, b) => n + b.sizeBytes, 0));
  const groups = $derived.by(() => {
    const out: { name: string; rows: CloudRow[] }[] = [];
    for (const r of rows) {
      const name = r.instanceName || t("cloud.noInstance");
      const last = out.at(-1);
      if (last?.name === name) last.rows.push(r);
      else out.push({ name, rows: [r] });
    }
    return out;
  });

  const size = (b: number) =>
    b > 1 << 30 ? `${(b / (1 << 30)).toFixed(1)} GB` : `${Math.max(0.1, b / (1 << 20)).toFixed(1)} MB`;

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
    <span class="small grow">{t("cloud.worlds")}</span>
    {#if copies === null}<span class="spinner"></span>{:else if copies.length}<span class="tiny faint"
        >{t("cloud.onDrive", { size: size(total), copies: t("cloud.copies", { n: copies.length }) })}</span
      >{/if}
  </div>
  {#if copies !== null && !rows.length}
    <span class="hint">{t("cloud.noWorlds")}</span>
  {/if}
  {#each groups as g (g.name)}
    <div class="group col">
      <span class="tiny faint group-name truncate">{g.name}</span>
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
            <span class="small truncate">{r.name}</span>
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
