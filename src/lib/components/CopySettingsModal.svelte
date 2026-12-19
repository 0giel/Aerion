<script lang="ts">
  // Copy chosen settings files (game options, mod configs, servers…) from one instance to
  // others: pick the source, tick the targets, search the files and tick what goes.
  import { untrack } from "svelte";
  import { SvelteSet } from "svelte/reactivity";
  import Modal from "./Modal.svelte";
  import Icon from "./Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { commands, errorMessage } from "../api";
  import type { SettingsFile, SettingsGroup } from "../bindings";
  import { formatBytes, t } from "../i18n/index.svelte";

  let {
    open = $bindable(false),
    from: initialFrom,
    to: initialTo,
  }: { open?: boolean; from: string; to: string[] } = $props();

  const GROUPS: SettingsGroup[] = ["game", "mods", "servers", "aerion"];

  let from = $state("");
  let to = $state<string[]>([]);
  let files = $state.raw<SettingsFile[]>([]);
  const picked = new SvelteSet<string>();
  let query = $state("");
  let loading = $state(false);
  let busy = $state(false);

  // Fresh choices each time the window opens.
  $effect(() => {
    if (!open) return;
    from = initialFrom;
    to = initialTo.filter((id) => id !== initialFrom);
    query = "";
  });

  // The source's files; game options ticked at first (what the old one-click copy took).
  $effect(() => {
    const id = from;
    if (!open || !id) {
      files = [];
      return;
    }
    loading = true;
    untrack(() => (to = to.filter((x) => x !== id)));
    commands
      .listSettingsFiles(id)
      .then((list) => {
        if (from !== id) return;
        files = list;
        picked.clear();
        for (const f of list) if (f.group === "game") picked.add(f.path);
      })
      .catch((e) => toasts.error(errorMessage(e)))
      .finally(() => (loading = false));
  });

  const targets = $derived(app.instances.filter((i) => i.id !== from));
  const shown = $derived.by(() => {
    const q = query.trim().toLowerCase();
    return q ? files.filter((f) => f.path.toLowerCase().includes(q)) : files;
  });
  const allShown = $derived(shown.length > 0 && shown.every((f) => picked.has(f.path)));
  const chosen = $derived(files.filter((f) => picked.has(f.path)));
  const sharedHit = $derived(
    chosen.some((f) => f.group === "game") && app.instances.some((i) => to.includes(i.id) && i.sharedOptions),
  );

  function toggle(path: string, on: boolean) {
    if (on) picked.add(path);
    else picked.delete(path);
  }
  /** Ticks or clears only the files the search shows. */
  function toggleShown() {
    const on = !allShown;
    for (const f of shown) toggle(f.path, on);
  }
  function toggleTarget(id: string, on: boolean) {
    to = on ? [...to, id] : to.filter((x) => x !== id);
  }

  async function go() {
    const n = chosen.length;
    if (
      !(await dialogs.confirm({
        title: t("copySettings.confirmTitle", { n }),
        text: t("copySettings.confirmText", {
          names: app.instances
            .filter((i) => to.includes(i.id))
            .map((i) => i.name)
            .join(", "),
        }),
        confirmLabel: t("copySettings.copy"),
      }))
    )
      return;
    busy = true;
    try {
      await commands.copySettingsFiles(
        from,
        to,
        chosen.map((f) => f.path),
      );
      toasts.success(t("copySettings.done"));
      open = false;
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
</script>

<Modal bind:open title={t("copySettings.title")} width="42rem">
  <div class="col gap-3">
    <div class="pick">
      <label class="col gap-1">
        <span class="small muted">{t("copySettings.from")}</span>
        <select class="select" bind:value={from}>
          {#each app.instances as i (i.id)}<option value={i.id}>{i.name}</option>{/each}
        </select>
      </label>
      <div class="col gap-1">
        <span class="small muted">{t("copySettings.to")}</span>
        <div class="targets">
          {#each targets as i (i.id)}
            <label class="row small">
              <input
                type="checkbox"
                checked={to.includes(i.id)}
                disabled={!!app.running[i.id]}
                onchange={(e) => toggleTarget(i.id, e.currentTarget.checked)}
              />
              <span class="truncate">{i.name}</span>
              {#if app.running[i.id]}<span class="badge warn">{t("copySettings.running")}</span>{/if}
            </label>
          {/each}
        </div>
      </div>
    </div>

    <div class="row gap-2">
      <label class="search grow">
        <Icon name="search" size={15} />
        <input
          class="input"
          bind:value={query}
          placeholder={t("copySettings.search")}
          aria-label={t("copySettings.search")}
        />
      </label>
      <button class="btn ghost" disabled={!shown.length} onclick={toggleShown}
        ><Icon name={allShown ? "x" : "check"} size={14} />{allShown
          ? t("copySettings.none")
          : t("copySettings.all")}</button
      >
    </div>

    <div class="files">
      {#if loading}
        <div class="row small muted pad"><span class="spinner"></span>{t("common.loading")}</div>
      {:else if !files.length}
        <p class="small muted pad">{t("copySettings.empty")}</p>
      {:else if !shown.length}
        <p class="small muted pad">{t("copySettings.noMatch")}</p>
      {:else}
        {#each GROUPS as g (g)}
          {@const rows = shown.filter((f) => f.group === g)}
          {#if rows.length}
            <h4>{t(`copySettings.groups.${g}`)}</h4>
            {#each rows as f (f.path)}
              <label class="row small file">
                <input
                  type="checkbox"
                  checked={picked.has(f.path)}
                  onchange={(e) => toggle(f.path, e.currentTarget.checked)}
                />
                <span class="mono truncate grow">{f.path}</span>
                <span class="faint tiny">{formatBytes(f.size)}</span>
              </label>
            {/each}
          {/if}
        {/each}
      {/if}
    </div>
    {#if sharedHit}<p class="tiny warn-text">{t("copySettings.sharedHint")}</p>{/if}
  </div>
  {#snippet footer()}
    <span class="small muted">{t("copySettings.picked", { n: chosen.length, m: files.length })}</span>
    <span class="grow"></span>
    <button class="btn ghost" onclick={() => (open = false)}>{t("common.cancel")}</button>
    <button class="btn primary" disabled={busy || !chosen.length || !to.length} onclick={go}
      ><Icon name="copy" size={15} />{t("copySettings.copy")}</button
    >
  {/snippet}
</Modal>

<style>
  .pick {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
    align-items: start;
  }
  .targets {
    display: grid;
    gap: 0.3rem;
    max-height: 7.5rem;
    overflow: auto;
  }
  .targets label,
  .file {
    gap: var(--sp-2);
    cursor: pointer;
  }
  .search {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    padding-left: 0.6rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
    color: var(--c-text-muted);
  }
  .search .input {
    flex: 1;
    background: none;
    border: 0;
  }
  .files {
    height: min(20rem, 34vh);
    overflow: auto;
    padding: 0.2rem 0.6rem 0.6rem;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-text) 4%, transparent);
  }
  .files h4 {
    margin: 0.7rem 0 0.3rem;
    font-size: 0.72rem;
    text-transform: uppercase;
    letter-spacing: 0.05em;
    color: var(--c-text-muted);
  }
  .file {
    padding: 0.2rem 0;
  }
  .pad {
    padding-top: 0.6rem;
  }
  .warn-text {
    color: var(--c-warning);
  }
</style>
