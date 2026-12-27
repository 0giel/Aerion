<script lang="ts">
  // One setting: a picture, its name with a line on what it does, and the control at the end (under
  // the text when there is no room beside it). What needs more room goes in `below`.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import ResetButton from "./ResetButton.svelte";

  let {
    icon,
    label,
    hint = "",
    controlId,
    reset,
    wide = false,
    dim = false,
    children,
    below,
  }: {
    icon: string;
    label: string;
    hint?: string;
    /** The control's `id`, so a click on the name reaches it. */
    controlId?: string;
    /** `dflt("key")` or `dfltLayout("key")`: the button that puts the default back. */
    reset?: { isDefault: boolean; onreset: () => void };
    /** Over the whole width. */
    wide?: boolean;
    dim?: boolean;
    children?: Snippet;
    below?: Snippet;
  } = $props();
</script>

<div class="set-row" class:wide class:dim data-search-row>
  <div class="head">
    <span class="tile"><Icon name={icon} size={21} /></span>
    <div class="text">
      {#if controlId}<label class="name" for={controlId}>{label}</label>
      {:else}<span class="name">{label}</span>{/if}
      {#if hint}<span class="hint">{hint}</span>{/if}
    </div>
    {#if reset || children}
      <div class="control">
        {#if reset}<ResetButton {...reset} />{/if}
        {#if children}<div class="parts">{@render children()}</div>{/if}
      </div>
    {/if}
  </div>
  {#if below}<div class="below">{@render below()}</div>{/if}
</div>

<style>
  .set-row {
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: 0.7rem;
    min-width: 0;
    padding: 0.7rem 1rem 0.7rem 0.75rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .wide {
    grid-column: 1 / -1;
  }
  .dim {
    opacity: 0.55;
  }
  .head {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.6rem 0.9rem;
    min-height: 2.9rem;
  }
  .tile {
    display: grid;
    flex: none;
    place-items: center;
    width: 2.9rem;
    height: 2.9rem;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-accent) 14%, transparent);
    color: var(--c-accent);
  }
  .text {
    display: flex;
    flex: 1 1 11rem;
    flex-direction: column;
    gap: 0.1rem;
    min-width: 0;
  }
  .name {
    font-weight: 640;
  }
  label.name {
    cursor: pointer;
  }
  .hint {
    font-size: 0.84rem;
    line-height: 1.35;
    color: var(--c-text-muted);
  }
  .control,
  .parts {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: var(--sp-2);
    min-width: 0;
  }
  .control {
    max-width: 100%;
    margin-left: auto;
  }
  .parts {
    flex-wrap: wrap;
  }
  .control :global(.segmented button) {
    padding: 0.32rem 0.7rem;
    font-size: 0.9rem;
  }
  .control :global(.select) {
    width: 15rem;
    max-width: 100%;
  }
  /* The chosen one stands out like the open tab. */
  .control :global(.segmented button[aria-pressed="true"]) {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
    color: var(--c-text);
  }
  .below {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    min-width: 0;
  }
</style>
