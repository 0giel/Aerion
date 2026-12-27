<script lang="ts">
  // Everyone behind the podium, from the fourth place on.
  import RankIcon from "./RankIcon.svelte";
  import type { Ranked } from "./rankings";

  let {
    items,
    best,
    first,
    symbol,
    plain = false,
    onopen,
  }: {
    items: Ranked[];
    /** The winner's value: the bars are a share of it. */
    best: number;
    /** The place of the first row. */
    first: number;
    symbol: string;
    /** Without bars. */
    plain?: boolean;
    onopen?: (item: Ranked) => void;
  } = $props();
</script>

<ol class="list" class:plain start={first}>
  {#each items as item, n (item.key)}
    <li>
      <svelte:element
        this={onopen ? "button" : "div"}
        class="line"
        title={item.tip}
        onclick={onopen && (() => onopen(item))}
        role={onopen ? "button" : undefined}
      >
        <span class="place">{first + n}</span>
        <RankIcon {item} {symbol} size={26} />
        <span class="truncate">{item.name}</span>
        {#if !plain}<span class="track"
            ><span class="fill" style:width="{Math.max(1.5, (item.value / best) * 100)}%"></span></span
          >{/if}
        <span class="value">{item.text}</span>
      </svelte:element>
    </li>
  {/each}
</ol>

<style>
  .list {
    margin: 0;
    padding: var(--sp-2);
    overflow: auto;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    list-style: none;
  }
  .line {
    display: grid;
    grid-template-columns: 1.5rem auto minmax(0, 1fr) minmax(0, 1.6fr) 5.4rem;
    align-items: center;
    gap: 0.7rem;
    width: 100%;
    padding: 0.32rem 0.6rem;
    border: 0;
    border-radius: var(--r-md);
    background: none;
    color: inherit;
    text-align: left;
  }
  .plain .line {
    grid-template-columns: 1.5rem auto minmax(0, 1fr) auto;
  }
  button.line {
    cursor: pointer;
  }
  .line:hover {
    background: var(--c-hover);
  }
  .place {
    color: var(--c-text-muted);
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    text-align: right;
  }
  .track {
    height: 0.55rem;
  }
  .fill {
    display: block;
    height: 100%;
    border-radius: 0 4px 4px 0;
    background: var(--c-accent);
  }
  .value {
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    text-align: right;
    white-space: nowrap;
  }
</style>
