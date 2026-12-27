<script lang="ts" module>
  /** The instance page's tabs, in order: key, label and icon. */
  export const TABS = [
    ["content", "instance.tabContent", "layers"],
    ["worlds", "instance.tabWorlds", "globe"],
    ["screenshots", "instance.tabScreenshots", "image"],
    ["schematics", "instance.tabSchematics", "grid"],
    ["servers", "instance.tabServers", "monitor"],
    ["settings", "instance.tabSettings", "sliders"],
    ["logs", "instance.tabLogs", "terminal"],
  ] as const;
  export type Tab = (typeof TABS)[number][0];
</script>

<script lang="ts">
  // The tabs of an instance's page, in one row over the whole width.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";

  let { tab = $bindable() }: { tab: Tab } = $props();
</script>

<div class="bar">
  <div class="tabs" role="tablist">
    {#each TABS as [key, label, icon] (key)}
      <button role="tab" aria-selected={tab === key} title={t(label)} onclick={() => (tab = key)}
        ><Icon name={icon} size={17} /><span class="truncate">{t(label)}</span></button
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
