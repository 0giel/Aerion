<script lang="ts">
  // The list of all instances that opens from a button on the Start page.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import { app } from "../../stores/app.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { instanceVersionLabel } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { toBody } from "../../toBody";
  import { start } from "./start.svelte";

  let { anchor, open = $bindable(false) }: { anchor: HTMLElement | undefined; open?: boolean } = $props();

  let box = $state<HTMLElement>();
  let pos = $state("");
  $effect(() => {
    if (!open || !anchor) return;
    const r = anchor.getBoundingClientRect();
    const below = window.innerHeight - r.bottom;
    const up = r.top > below;
    const width = Math.max(r.width, 320);
    const left = Math.max(8, Math.min(r.left, window.innerWidth - width - 8));
    pos =
      `left:${left}px; width:${width}px; max-height:${Math.min(400, (up ? r.top : below) - 16)}px; ` +
      (up ? `bottom:${window.innerHeight - r.top + 6}px` : `top:${r.bottom + 6}px`);
    const away = (e: PointerEvent) => {
      if (!box?.contains(e.target as Node) && !anchor?.contains(e.target as Node)) open = false;
    };
    const key = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      open = false;
      anchor?.focus();
    };
    window.addEventListener("pointerdown", away, true);
    window.addEventListener("keydown", key);
    queueMicrotask(() => box?.querySelector<HTMLElement>("[aria-selected=true], button")?.focus());
    return () => {
      window.removeEventListener("pointerdown", away, true);
      window.removeEventListener("keydown", key);
    };
  });
</script>

{#if open}
  <div class="menu" bind:this={box} style={pos} use:toBody>
    <div role="listbox" aria-label={t("home.chooseInstance")}>
      {#each start.instances as x (x.key)}
        <button
          class="row"
          role="option"
          aria-selected={x.instance.id === app.lastInstance?.id}
          onclick={() => {
            open = false;
            start.choose(x);
          }}
        >
          <InstanceIcon
            name={x.name}
            loader={x.instance.loader}
            icon={x.instance.icon}
            id={x.instance.id}
            size={30}
          />
          <span class="grow truncate">{x.name}</span>
          {#if x.instance.favorite}<span class="star"><Icon name="star" size={13} /></span>{/if}
          <span class="tiny muted">{instanceVersionLabel(x.instance)}</span>
        </button>
      {/each}
    </div>
    <button
      class="row new"
      onclick={() => {
        open = false;
        ui.newInstanceOpen = true;
      }}><span class="plus"><Icon name="plus" size={17} /></span>{t("home.actions.newInstance")}</button
    >
  </div>
{/if}

<style>
  .menu {
    position: fixed;
    z-index: 500;
    padding: 0.35rem;
    overflow: auto;
    border-radius: var(--r-lg);
    background: var(--c-surface);
    border: 1px solid var(--c-border);
    box-shadow: var(--shadow-lg);
    animation: fade-up var(--dur) var(--ease);
  }
  .row {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    width: 100%;
    padding: 0.4rem 0.55rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text);
    cursor: pointer;
    text-align: left;
  }
  .row:hover,
  .row:focus-visible,
  .row[aria-selected="true"] {
    background: var(--c-hover);
  }
  .star {
    display: inline-flex;
    color: var(--c-warning);
  }
  .star :global(svg) {
    fill: currentColor;
  }
  .new {
    margin-top: 0.2rem;
    color: var(--c-text-muted);
  }
  .plus {
    display: grid;
    place-items: center;
    width: 30px;
  }
  :global(:root[data-look="neon"]) .menu {
    background: color-mix(in srgb, var(--c-bg) 70%, var(--c-surface));
  }
</style>
