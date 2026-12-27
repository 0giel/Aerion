<script lang="ts">
  // How many of everything there is, on one strip.
  import type { Stats_Serialize as Stats } from "../../bindings";
  import { i18n, t } from "../../i18n/index.svelte";

  let { stats }: { stats: Stats } = $props();
  const numbers = $derived([
    ["launches", stats.totalLaunches],
    ["instances", stats.instanceCount],
    ["worlds", stats.worldCount],
    ["screenshots", stats.screenshotCount],
    ["mods", stats.modCount],
  ] as const);
</script>

<dl>
  {#each numbers as [name, count] (name)}
    <div>
      <dd>{count.toLocaleString(i18n.locale)}</dd>
      <dt>{t(`stats.${name}`)}</dt>
    </div>
  {/each}
</dl>

<style>
  dl {
    display: grid;
    grid-auto-columns: auto;
    grid-auto-flow: column;
    justify-content: space-between;
    gap: var(--sp-2);
    margin: 0;
    padding: 0.7rem var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  div {
    display: grid;
    justify-items: center;
    min-width: 0;
    text-align: center;
  }
  dd {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.45rem;
    font-weight: 800;
    line-height: 1.2;
  }
  dt {
    color: var(--c-text-muted);
    font-size: 0.78rem;
  }
</style>
