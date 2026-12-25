<script lang="ts">
  // One person on the Friends page: face, name, one line about them, what can be done right now,
  // and everything else under "…". `compact` (a talk open beside the list) keeps icons only.
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import type { Snippet } from "svelte";

  let {
    name,
    skinUrl,
    line,
    tone = "muted",
    dot = null,
    unread = 0,
    active = false,
    compact = false,
    onopen,
    actions,
    menu,
  }: {
    name: string;
    skinUrl: string;
    line: string;
    tone?: "muted" | "ok" | "plain";
    /** Hosting light on the face: null without an address. */
    dot?: "on" | "off" | "unknown" | null;
    unread?: number;
    active?: boolean;
    compact?: boolean;
    /** Opens the talk; without it the person isn't clickable. */
    onopen?: () => void;
    actions?: Snippet;
    menu?: Snippet;
  } = $props();

  /** The menu opens upwards when there is no room below (the window's edge, a bottom menu). */
  let up = $state(false);
  let panel = $state<HTMLElement>();
  function place(e: Event) {
    const more = e.currentTarget as HTMLDetailsElement;
    if (!more.open || !panel) return;
    const below = window.innerHeight - more.getBoundingClientRect().bottom;
    const above = more.getBoundingClientRect().top;
    up = below < panel.offsetHeight + BOTTOM_ROOM && above > below;
  }
  /** Kept free at the bottom, where the menu bar may sit. */
  const BOTTOM_ROOM = 100;
</script>

<article class="friend card" class:active class:compact class:online={dot === "on"}>
  <button class="who" disabled={!onopen} onclick={onopen}>
    <span class="face-wrap">
      <SkinFace {skinUrl} size={compact ? 34 : 44} />
      {#if dot}<span class="dot {dot}"></span>{/if}
    </span>
    <span class="text">
      <strong class="truncate">{name}</strong>
      <span class="tiny truncate {tone}" title={line}>{line}</span>
    </span>
    {#if unread}<span class="badge accent">{unread}</span>{/if}
  </button>

  <div class="actions">
    {@render actions?.()}
    {#if menu}
      <details class="more" class:up ontoggle={place}>
        <summary class="icon-btn" aria-label="…"><Icon name="more" size={16} /></summary>
        <div class="menu" bind:this={panel}>{@render menu()}</div>
      </details>
    {/if}
  </div>
</article>

<style>
  .friend {
    position: relative;
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    padding: var(--sp-3);
    transition: border-color var(--dur) var(--ease);
  }
  .friend.compact {
    padding: var(--sp-2);
  }
  /* A card with its menu open stands above the cards under it; otherwise they paint over the menu. */
  .friend:has(details[open]) {
    z-index: 10;
  }
  .friend.online {
    border-color: color-mix(in srgb, var(--c-success) 45%, var(--c-border));
  }
  .friend.active {
    border-color: var(--c-accent);
  }
  .who {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    flex: 1;
    min-width: 0;
    padding: 0;
    border: 0;
    background: none;
    color: inherit;
    text-align: left;
  }
  .who:not(:disabled) {
    cursor: pointer;
  }
  .text {
    display: flex;
    flex-direction: column;
    flex: 1;
    min-width: 0;
  }
  .face-wrap {
    position: relative;
    display: inline-flex;
  }
  .dot {
    position: absolute;
    right: -3px;
    bottom: -3px;
    width: 12px;
    height: 12px;
    border-radius: 50%;
    border: 2px solid var(--c-surface);
    background: var(--c-text-faint);
  }
  .dot.on {
    background: var(--c-success);
  }
  .ok {
    color: var(--c-success);
  }
  .muted {
    color: var(--c-text-muted);
  }
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-1);
  }
  .more {
    position: relative;
  }
  .more summary {
    list-style: none;
    cursor: pointer;
  }
  .more summary::-webkit-details-marker {
    display: none;
  }
  .menu {
    position: absolute;
    right: 0;
    top: calc(100% + 4px);
    z-index: 5;
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 2px;
    padding: var(--sp-1);
    min-width: 14rem;
    /* A solid panel: the row underneath must not show through. */
    background: var(--c-surface-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    box-shadow: var(--shadow-md);
  }
  .more.up .menu {
    top: auto;
    bottom: calc(100% + 4px);
  }
  .menu :global(.btn) {
    justify-content: flex-start;
  }
  .menu :global(.faint) {
    padding: 4px 8px 2px;
  }

  /* "Sky" pages: rows on a sheet have no border to light up. */
  :global(:root[data-pages="sky"]) .friend.active {
    background: color-mix(in srgb, var(--c-text) 10%, transparent) !important;
  }
</style>
