<script lang="ts" generics="T extends string">
  // A page's tabs, in one row over the whole width. An instance's page and the theme editor have it.
  import Icon from "./Icon.svelte";
  import { ChosenButton } from "./chosenButton.svelte";

  let {
    tabs,
    tab,
    onpick,
  }: { tabs: { key: T; label: string; icon: string }[]; tab: T; onpick: (key: T) => void } = $props();

  let row = $state<HTMLElement>();
  const chosen = new ChosenButton(
    () => row,
    '[aria-selected="true"]',
    () => [tab, tabs],
  );
  const mark = $derived(chosen.rect);
  /** The mark slides to another tab, but keeps up with a window that changes size. */
  let slides = $state(false);
  function pick(key: T) {
    slides = key !== tab;
    onpick(key);
  }
</script>

<div class="bar">
  <div class="tabs" role="tablist" bind:this={row}>
    {#if mark}<span
        class="mark"
        class:slides
        style:transform="translateX({mark.x}px)"
        style:width="{mark.w}px"
        ontransitionend={() => (slides = false)}
      ></span>{/if}
    {#each tabs as { key, label, icon } (key)}
      <button role="tab" aria-selected={tab === key} title={label} onclick={() => pick(key)}
        ><Icon name={icon} size={17} /><span class="truncate">{label}</span></button
      >
    {/each}
  </div>
</div>

<style>
  .bar {
    container-type: inline-size;
    flex: none;
  }
  .tabs {
    position: relative;
    display: flex;
    gap: 3px;
    padding: 4px;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .mark {
    position: absolute;
    inset: 4px auto 4px 0;
    border-radius: calc(var(--r-lg) - 4px);
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
  }
  .mark.slides {
    transition:
      transform var(--dur-slow) var(--ease),
      width var(--dur-slow) var(--ease);
  }
  button {
    /* Over the mark. */
    position: relative;
    display: flex;
    flex: 1 1 auto;
    align-items: center;
    justify-content: center;
    gap: 0.55rem;
    min-width: 0;
    padding: 0.62rem 0.5rem;
    border: 0;
    border-radius: calc(var(--r-lg) - 4px);
    background: transparent;
    color: var(--c-text-muted);
    font-weight: 600;
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  button:hover:not([aria-selected="true"]) {
    background: var(--c-hover);
    color: var(--c-text);
  }
  button[aria-selected="true"] {
    color: var(--c-text);
  }
  button[aria-selected="true"] :global(.icon) {
    color: var(--c-accent);
  }
  /* No room for both: the words say more than the pictures. */
  @container (max-width: 56rem) {
    button :global(.icon) {
      display: none;
    }
  }
</style>
