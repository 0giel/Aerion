<script lang="ts">
  // What an instance's game wrote: the lines with a search, their levels, and copying them. The
  // Console page and the instance's Logs tab show it.
  import type { Snippet } from "svelte";
  import { SvelteSet } from "svelte/reactivity";
  import Icon from "./Icon.svelte";
  import LogView from "./LogView.svelte";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands } from "../api";
  import { formatNumber, t } from "../i18n/index.svelte";
  import { countLevels, logRows, type Level } from "../logLines";

  let {
    id,
    lead,
    above,
  }: {
    id: string;
    /** What stands before the search: the page's title. */
    lead?: Snippet;
    /** What stands between the tools and the lines: a crash. */
    above?: Snippet;
  } = $props();

  let search = $state("");
  /** The chosen levels; none: everything. */
  const only = new SvelteSet<Level>();
  const lines = $derived(app.logsFor(id));
  const counts = $derived(countLevels(lines));
  const rows = $derived(logRows(lines, only, search));
  const levels = $derived(
    (["warn", "error", "debug"] as const).filter((l) => l !== "debug" || counts.debug || only.has(l)),
  );

  $effect(() => {
    if (id) void app.loadLogs(id);
  });

  function toggle(l: Level) {
    if (!only.delete(l)) only.add(l);
  }

  async function copy() {
    const text = lines.map((l) => `[${l.level.toUpperCase()}] ${l.text}`).join("\n");
    await navigator.clipboard.writeText(text);
    toasts.success(t("common.copied"));
  }
</script>

<div class="log-panel">
  <div class="bar">
    {@render lead?.()}
    <label class="search">
      <Icon name="search" size={17} />
      <input
        data-page-search
        bind:value={search}
        placeholder={t("console.filter")}
        aria-label={t("console.filter")}
        onkeydown={(e) => {
          if (e.key === "Escape") search = "";
        }}
      />
      <span>{t("console.lines", { n: rows.length })}</span>
    </label>
    <div class="segmented" role="group" aria-label={t("console.levels")}>
      <button aria-pressed={!only.size} onclick={() => only.clear()}>{t("console.all")}</button>
      {#each levels as l (l)}
        <button class={l} class:any={counts[l]} aria-pressed={only.has(l)} onclick={() => toggle(l)}
          >{t(`console.show.${l}`)} <b>{formatNumber(counts[l])}</b></button
        >
      {/each}
    </div>
    <div class="tools">
      <button class="icon-btn" title={t("console.copy")} aria-label={t("console.copy")} onclick={copy}
        ><Icon name="copy" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("common.openFolder")}
        aria-label={t("common.openFolder")}
        onclick={() => id && commands.openFolder({ kind: "gameDir", id })}
        ><Icon name="folder" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("console.clear")}
        aria-label={t("console.clear")}
        onclick={() => app.clearLogs(id)}><Icon name="trash" size={18} /></button
      >
    </div>
  </div>

  {@render above?.()}

  <div class="view">
    {#if rows.length}
      {#key id}<LogView {rows} {search} />{/key}
    {:else}
      <div class="empty">
        <Icon name={lines.length ? "search" : "terminal"} size={32} />
        <p>{t(lines.length ? "console.nothing" : "console.noGame")}</p>
        {#if !lines.length && id && !app.running[id]}
          <button class="btn" disabled={app.isBusy(id)} onclick={() => app.launch(id)}
            ><Icon name="play" size={16} />{t("common.play")}</button
          >
        {/if}
      </div>
    {/if}
  </div>
</div>

<style>
  .log-panel {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    height: 100%;
    min-height: 0;
  }
  .bar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  .search {
    display: flex;
    flex: 1 1 14rem;
    align-items: center;
    gap: var(--sp-2);
    max-width: 26rem;
    height: 2.5rem;
    margin-left: auto;
    padding: 0 0.9rem;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    color: var(--c-text-muted);
    cursor: text;
  }
  .search:focus-within {
    box-shadow: inset 0 0 0 1px var(--c-accent);
  }
  .search input {
    flex: 1;
    min-width: 0;
    padding: 0;
    border: 0;
    outline: none;
    background: none;
    color: var(--c-text);
    font: inherit;
  }
  .search span {
    font-size: 0.82rem;
    white-space: nowrap;
  }
  .segmented button {
    white-space: nowrap;
  }
  .segmented b {
    font-weight: 700;
  }
  .warn.any b {
    color: var(--c-warning);
  }
  .error.any b {
    color: var(--c-danger);
  }
  .tools {
    display: flex;
  }
  .view {
    flex: 1;
    min-height: 12rem;
  }
  .empty {
    align-content: center;
    justify-content: center;
    gap: var(--sp-3);
    height: 100%;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 60%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
</style>
