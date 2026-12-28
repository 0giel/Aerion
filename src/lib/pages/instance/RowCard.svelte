<script lang="ts">
  // One thing of an instance as a row: a picture, its name with a line under it, and what to press at
  // the end. Mods, worlds, servers and schematics all look like this. With `onopen` the whole row is a
  // button that shows more of it.
  import type { Snippet } from "svelte";

  let {
    label = "",
    hint,
    open = false,
    onopen,
    big = false,
    dim = false,
    picture,
    title,
    line,
    end,
    below,
  }: {
    /** What the row's button says to a screen reader. */
    label?: string;
    /** Under the mouse. */
    hint?: string;
    open?: boolean;
    onopen?: () => void;
    /** Higher, with a wide picture. */
    big?: boolean;
    /** Switched off. */
    dim?: boolean;
    /** An `img`, or a `span` with an icon. */
    picture: Snippet;
    title: Snippet;
    line: Snippet;
    end?: Snippet;
    /** Shown under the row while it is open. */
    below?: Snippet;
  } = $props();
</script>

<li class:open class:big class:dim>
  <div class="head">
    {#if onopen}
      <button class="show" aria-label={label} aria-expanded={open} title={hint} onclick={onopen}></button>
    {/if}
    <div class="picture">{@render picture()}</div>
    <div class="text">
      <div class="title">{@render title()}</div>
      <div class="line">{@render line()}</div>
    </div>
    {@render end?.()}
  </div>
  {#if open && below}<div class="below opens">{@render below()}</div>{/if}
</li>

<style>
  li {
    min-width: 0;
    overflow: hidden;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    transition: background var(--dur) var(--ease);
  }
  li:hover {
    background: var(--c-surface-2);
  }
  .open {
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  .head {
    position: relative;
    display: flex;
    align-items: center;
    gap: 0.9rem;
    height: 4.7rem;
    padding: 0 1rem 0 0.75rem;
  }
  .big > .head {
    height: 6.6rem;
    padding-left: 0.6rem;
  }
  /* What is said stays quiet, the buttons don't. */
  .dim:not(.open) :is(.picture, .text) {
    opacity: 0.5;
  }
  /* The whole row is a button; the others stand over it. */
  .show {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: inherit;
    background: none;
    cursor: pointer;
  }
  .show:focus-visible {
    outline-offset: -3px;
  }
  .head > :global(:not(.show)) {
    position: relative;
    flex: none;
  }
  .picture {
    width: 3.3rem;
    height: 3.3rem;
    overflow: hidden;
    border-radius: var(--r-md);
    background: var(--c-surface-3);
    pointer-events: none;
  }
  .big .picture {
    width: 9.4rem;
    height: 5.4rem;
  }
  .picture > :global(img) {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  /* The game's own small icons: blocks, not a blur, and whole. */
  .picture > :global(img.tiny) {
    object-fit: contain;
    image-rendering: pixelated;
  }
  .picture > :global(span) {
    display: grid;
    place-items: center;
    height: 100%;
    color: var(--c-text-faint);
  }
  .head > .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.15rem;
    min-width: 0;
    pointer-events: none;
  }
  .title,
  .line {
    display: flex;
    align-items: center;
    gap: 0.45rem;
    min-width: 0;
  }
  .title > :global(strong) {
    font-size: 1.05rem;
    font-weight: 660;
  }
  .big .title > :global(strong) {
    font-size: 1.2rem;
  }
  .title > :global(.badge) {
    flex: none;
    pointer-events: auto;
  }
  .line {
    font-size: 0.88rem;
    color: var(--c-text-muted);
  }
  .line :global(:is(button, a)) {
    pointer-events: auto;
  }
  .below {
    padding: 0 0.9rem 0.7rem;
  }
</style>
