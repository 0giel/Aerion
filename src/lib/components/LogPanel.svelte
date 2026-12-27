<script lang="ts">
  // What an instance's game wrote: the lines with a search, their levels, and copying them. The
  // Console page and the instance's Logs tab show it.
  import { SvelteSet } from "svelte/reactivity";
  import Icon from "./Icon.svelte";
  import LogView from "./LogView.svelte";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands } from "../api";
  import { t } from "../i18n/index.svelte";

  let { id }: { id: string } = $props();
  let filter = $state("");
  let autoscroll = $state(true);
  const all = ["info", "warn", "error", "debug", "raw"] as const;
  const levels = new SvelteSet<string>(["info", "warn", "error", "raw"]);
  const lines = $derived(app.logsFor(id));

  $effect(() => {
    if (id) void app.loadLogs(id);
  });

  function toggleLevel(l: string) {
    if (levels.has(l)) levels.delete(l);
    else levels.add(l);
  }

  async function copy() {
    const text = lines.map((l) => `[${l.level.toUpperCase()}] ${l.text}`).join("\n");
    await navigator.clipboard.writeText(text);
    toasts.success(t("common.copied"));
  }
</script>

<div class="bar row wrap">
  <input
    class="input filter"
    bind:value={filter}
    placeholder={t("console.filter")}
    aria-label={t("console.filter")}
  />
  <div class="row" role="group" aria-label={t("console.levels")}>
    {#each all as l (l)}<button
        class="chip level {l}"
        aria-pressed={levels.has(l)}
        onclick={() => toggleLevel(l)}>{l.toUpperCase()}</button
      >{/each}
  </div>
  <span class="grow"></span>
  <label class="row small muted auto"
    ><input type="checkbox" bind:checked={autoscroll} />{t("console.autoscroll")}</label
  >
  <span class="small faint">{t("console.lines", { n: lines.length })}</span>
  <button class="icon-btn" title={t("console.copy")} aria-label={t("console.copy")} onclick={copy}
    ><Icon name="copy" size={17} /></button
  >
  <button
    class="icon-btn"
    title={t("console.clear")}
    aria-label={t("console.clear")}
    onclick={() => app.clearLogs(id)}><Icon name="trash" size={17} /></button
  >
  <button
    class="icon-btn"
    title={t("common.openFolder")}
    aria-label={t("common.openFolder")}
    onclick={() => id && commands.openFolder({ kind: "gameDir", id })}
    ><Icon name="folder" size={17} /></button
  >
</div>

<div class="view">
  {#if !id || !lines.length}
    <div class="empty card">
      <Icon name="terminal" size={32} />
      <p>{t("console.noGame")}</p>
    </div>
  {:else}
    <LogView {lines} {filter} {levels} {autoscroll} />
  {/if}
</div>

<style>
  .filter {
    flex: 0 1 18rem;
    width: auto;
    min-width: 8rem;
  }
  .auto {
    gap: 0.4rem;
    cursor: pointer;
  }
  .view {
    flex: 1;
    min-height: 0;
  }
  /* The log always fills the page, and a level is told by its colour. */
  .view .empty {
    height: 100%;
    align-content: center;
    justify-content: center;
  }
  .level {
    --level: var(--c-text-faint);
    gap: 0.45rem;
    border-color: transparent !important;
    background: transparent !important;
    color: var(--c-text-muted) !important;
    box-shadow: none !important;
  }
  .level[aria-pressed="true"] {
    background: color-mix(in srgb, var(--c-text) 9%, transparent) !important;
    color: var(--c-text) !important;
  }
  .level::before {
    content: "";
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--level);
    opacity: 0.4;
  }
  .level[aria-pressed="true"]::before {
    opacity: 1;
  }
  .level.info {
    --level: var(--c-info) !important;
  }
  .level.warn {
    --level: var(--c-warning) !important;
  }
  .level.error {
    --level: var(--c-danger) !important;
  }
</style>
