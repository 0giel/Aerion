<script lang="ts" module>
  export interface MenuItem {
    icon: string;
    text: string;
    run: () => unknown;
    danger?: boolean;
    disabled?: boolean;
    /** What it does, under the mouse. */
    hint?: string;
  }
</script>

<script lang="ts">
  // "…" with the less used things under it. It opens upwards, for a
  // place at the lower edge of what it belongs to, or `down`. It closes on a click anywhere and on Escape.
  import Icon from "./Icon.svelte";
  import { t } from "../i18n/index.svelte";

  let {
    items,
    down = false,
    size = 18,
    button,
  }: {
    items: MenuItem[];
    down?: boolean;
    size?: number;
    /** A button with a name instead of "…". */
    button?: { icon: string; text: string };
  } = $props();
  let more = $state<HTMLDetailsElement>();

  function close(e: MouseEvent) {
    const onButton = more?.contains(e.target as Node) && (e.target as Element).closest("summary");
    if (more && !onButton) more.open = false;
  }
</script>

<svelte:window
  onclick={close}
  onkeydown={(e) => {
    if (e.key === "Escape" && more) more.open = false;
  }}
/>

<details class="more" class:down bind:this={more}>
  {#if button}
    <summary class="btn"
      ><Icon name={button.icon} {size} />{button.text}<Icon name="chevronDown" size={14} /></summary
    >
  {:else}
    <summary class="icon-btn" title={t("common.more")} aria-label={t("common.more")}
      ><Icon name="more" {size} /></summary
    >
  {/if}
  <div class="menu">
    {#each items as i (i.text)}
      <button
        class="btn sm ghost"
        class:danger={i.danger}
        disabled={i.disabled}
        title={i.hint}
        onclick={i.run}><Icon name={i.icon} size={15} />{i.text}</button
      >
    {/each}
  </div>
</details>

<style>
  .more {
    position: relative;
  }
  summary {
    list-style: none;
    cursor: pointer;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  .menu {
    position: absolute;
    bottom: calc(100% + 4px);
    left: 0;
    z-index: 5;
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 14rem;
    padding: var(--sp-1);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
    box-shadow: var(--shadow-md);
  }
  .down .menu {
    inset: calc(100% + 4px) 0 auto auto;
  }
  .menu .btn {
    justify-content: flex-start;
  }
</style>
