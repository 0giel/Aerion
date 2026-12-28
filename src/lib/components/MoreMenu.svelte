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
  // "…" with the less used things under it. It opens upwards, for a place at the lower edge of what
  // it belongs to, or `down`. It closes on Escape and on a click anywhere but a list in it. With
  // nothing to choose there is no button.
  import type { Snippet } from "svelte";
  import Icon from "./Icon.svelte";
  import { t } from "../i18n/index.svelte";
  import { leave } from "../motion";

  let {
    items = [],
    children,
    down = false,
    size = 18,
    button,
  }: {
    items?: MenuItem[];
    /** What stands under the items, or instead of them; `item` draws one more. */
    children?: Snippet<[item: Snippet<[MenuItem]>]>;
    down?: boolean;
    size?: number;
    /** A button with a name instead of "…". */
    button?: { icon: string; text: string };
  } = $props();
  let open = $state(false);
  let root = $state<HTMLElement>();
  let opener = $state<HTMLElement>();

  function close(e: MouseEvent) {
    const at = e.target as Element;
    if (open && !opener?.contains(at) && !(root?.contains(at) && at.closest("select"))) open = false;
  }
</script>

<svelte:window onclick={close} onkeydown={(e) => e.key === "Escape" && (open = false)} />

{#snippet item(i: MenuItem)}
  <button class="btn sm ghost" class:danger={i.danger} disabled={i.disabled} title={i.hint} onclick={i.run}
    ><Icon name={i.icon} size={15} />{i.text}</button
  >
{/snippet}

{#if items.length || children}
  <div class="more" class:down bind:this={root}>
    <button
      class={button ? "btn" : "icon-btn"}
      title={button ? undefined : t("common.more")}
      aria-label={button ? undefined : t("common.more")}
      aria-haspopup="menu"
      aria-expanded={open}
      bind:this={opener}
      onclick={() => (open = !open)}
      >{#if button}<Icon name={button.icon} {size} />{button.text}<Icon
          name="chevronDown"
          size={14}
        />{:else}<Icon name="more" {size} />{/if}</button
    >
    {#if open}
      <div class="menu opens" out:leave>
        {#each items as i (i.text)}{@render item(i)}{/each}
        {@render children?.(item)}
      </div>
    {/if}
  </div>
{/if}

<style>
  .more {
    position: relative;
  }
  .menu {
    --opens-y: 6px;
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
    --opens-y: -6px;
    inset: calc(100% + 4px) 0 auto auto;
  }
  .menu .btn {
    justify-content: flex-start;
  }
  .menu > :global(.divider) {
    width: 100%;
    margin: 2px 0;
  }
  .menu > :global(.faint) {
    padding: 4px 8px 2px;
  }
</style>
