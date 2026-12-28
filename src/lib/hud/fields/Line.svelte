<script lang="ts">
  // One setting on the HUD page: its name, a word on what it does, and the control at the end (under the
  // name when there is no room beside it).
  import type { Snippet } from "svelte";

  let { label, hint = "", children }: { label: string; hint?: string; children: Snippet } = $props();
</script>

<div class="line">
  <div class="text">
    <span>{label}</span>
    {#if hint}<small>{hint}</small>{/if}
  </div>
  <div class="control">{@render children()}</div>
</div>

<style>
  .line {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 0.35rem var(--sp-3);
    min-height: 2.6rem;
    padding: 0.35rem 0;
  }
  /* A thin line between two of them. */
  .line:not(:first-child) {
    border-top: 1px solid var(--c-border);
  }
  .text {
    display: grid;
    flex: 1 1 8rem;
    gap: 0.1rem;
    line-height: 1.35;
  }
  small {
    font-size: 0.84rem;
    color: var(--c-text-muted);
  }
  .control {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
    max-width: 100%;
  }
  .control :global(.segmented button) {
    padding: 0.28rem 0.65rem;
    font-size: 0.9rem;
  }
  .control :global(:is(.select, .input)) {
    width: 13rem;
    max-width: 100%;
  }
</style>
