<script lang="ts">
  // Settings that belong together: a small heading and the rows (`SetRow`, `SetSwitch`) in two
  // columns where there is room. With `fold` they are folded until clicked, for what is rarely needed.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";

  let {
    title = "",
    hint = "",
    fold = false,
    acts,
    children,
  }: {
    title?: string;
    hint?: string;
    fold?: boolean;
    /** Buttons beside the heading; each marked `data-search-row`, so the search finds it. */
    acts?: Snippet;
    children: Snippet;
  } = $props();
</script>

{#if fold}
  <details data-set-group>
    <summary>
      <span class="chev"><Icon name="chevronRight" size={16} /></span>
      <h3>{title}</h3>
      <span class="hint truncate">{hint}</span>
    </summary>
    <div class="rows">{@render children()}</div>
  </details>
{:else}
  <div class="group" data-set-group>
    {#if title || acts}
      <header>
        <h3>{title}</h3>
        {#if acts}<div class="acts">{@render acts()}</div>{/if}
      </header>
    {/if}
    {#if hint}<p class="hint">{hint}</p>{/if}
    <div class="rows">{@render children()}</div>
  </div>
{/if}

<style>
  .group {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2);
    min-height: 2rem;
  }
  h3 {
    margin: 0;
    font-size: 1.05rem;
    font-weight: 680;
  }
  .acts {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  p.hint {
    max-width: 60rem;
    margin: 0;
    font-size: 0.86rem;
  }
  .rows {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--sp-2) var(--sp-3);
  }
  /* One column where two would be tight, e.g. beside the preview. */
  @container settings (max-width: 62rem) {
    .rows {
      grid-template-columns: minmax(0, 1fr);
    }
  }
  summary {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    min-width: 0;
    padding: 0.8rem 1rem;
    border-radius: var(--r-lg);
    box-shadow: inset 0 0 0 1px var(--c-border);
    list-style: none;
    cursor: pointer;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  summary:hover {
    background: var(--c-hover);
  }
  summary h3 {
    flex: none;
  }
  .chev {
    display: inline-flex;
    transition: transform var(--dur) var(--ease);
  }
  details[open] .chev {
    transform: rotate(90deg);
  }
  details[open] > .rows {
    margin-top: var(--sp-2);
  }
</style>
