<script lang="ts" generics="T extends string">
  // A page's tabs, in one row over the whole width. An instance's page and the theme editor have it.
  import Icon from "./Icon.svelte";

  let {
    tabs,
    tab,
    onpick,
  }: { tabs: { key: T; label: string; icon: string }[]; tab: T; onpick: (key: T) => void } = $props();
</script>

<div class="bar">
  <div class="tabs" role="tablist">
    {#each tabs as { key, label, icon } (key)}
      <button role="tab" aria-selected={tab === key} title={label} onclick={() => onpick(key)}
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
    display: flex;
    gap: 3px;
    padding: 4px;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  button {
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
  button:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  button[aria-selected="true"] {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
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
