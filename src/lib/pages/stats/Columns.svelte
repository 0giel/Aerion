<script lang="ts">
  // Upright bars of one scale. The highest says its value; under the mouse the pointed one does.
  import { enter } from "../../motion";
  import { hours } from "./format";

  export interface Column {
    key: string | number;
    /** Under the bar; empty for none. */
    label: string;
    /** Its whole name, for the tooltip. */
    name: string;
    secs: number;
  }
  let { columns, of }: { columns: Column[]; /** Which chart it is. */ of: string } = $props();

  const best = $derived(Math.max(...columns.map((c) => c.secs)));
  const top = $derived(columns.findIndex((c) => c.secs === best));
</script>

<ul class="columns" style:--gap={columns.length > 12 ? "2px" : "0.4rem"}>
  {#each columns as c, n (c.key)}
    <li class:top={n === top} title="{c.name}: {hours(c.secs)}">
      <span class="room">
        <span
          class="column"
          style:height="{c.secs && best ? Math.max(1.5, (c.secs / best) * 100) : 0}%"
          {@attach enter({ of, at: n, y: 18 })}><span class="value">{hours(c.secs)}</span></span
        >
      </span>
      <span class="label">{c.label}</span>
    </li>
  {/each}
</ul>

<style>
  .columns {
    display: grid;
    flex: 1;
    grid-auto-columns: minmax(0, 1fr);
    grid-auto-flow: column;
    min-height: 0;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.35rem;
    min-width: 0;
    min-height: 0;
    padding-inline: calc(var(--gap) / 2);
  }
  .room {
    display: flex;
    flex: 1;
    align-items: flex-end;
    justify-content: center;
    width: 100%;
    min-height: 0;
    /* For the value over the highest bar. */
    padding-top: 1.4rem;
  }
  .column {
    position: relative;
    width: 100%;
    max-width: 3rem;
    border-radius: 4px 4px 0 0;
    background: color-mix(in srgb, var(--c-accent) 48%, var(--c-surface));
  }
  .columns:not(:hover) .top .column,
  li:hover .column {
    background: var(--c-accent);
  }
  .value {
    position: absolute;
    bottom: calc(100% + 0.2rem);
    left: 50%;
    font-size: 0.8rem;
    font-weight: 650;
    white-space: nowrap;
    opacity: 0;
    transform: translateX(-50%);
  }
  /* At the ends it stays inside the chart. */
  li:first-child .value {
    left: 0;
    transform: none;
  }
  li:last-child .value {
    right: 0;
    left: auto;
    transform: none;
  }
  .columns:not(:hover) .top .value,
  li:hover .value {
    opacity: 1;
  }
  .label {
    height: 1.2em;
    color: var(--c-text-muted);
    font-size: 0.8rem;
    line-height: 1.2;
    white-space: nowrap;
  }
</style>
