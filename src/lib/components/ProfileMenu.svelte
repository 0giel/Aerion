<script lang="ts">
  // The account button's menu: the account and the rarely opened pages about the player
  // (statistics, performance), so they don't need a place in the menu.
  import Icon from "./Icon.svelte";
  import { router, type Page } from "../stores/router.svelte";
  import { t } from "../i18n/index.svelte";

  let { anchor, open = $bindable(false) }: { anchor: HTMLElement | undefined; open?: boolean } = $props();

  const ITEMS: { page: Page; icon: string; key: string }[] = [
    { page: "accounts", icon: "navAccount", key: "nav.accountMenu.account" },
    { page: "stats", icon: "navStats", key: "nav.stats" },
    { page: "performance", icon: "navPerf", key: "nav.performance" },
  ];

  let box = $state<HTMLElement>();
  let pos = $state("");
  $effect(() => {
    if (!open || !anchor) return;
    const r = anchor.getBoundingClientRect();
    const above = r.top > window.innerHeight / 2;
    const left = Math.max(8, Math.min(r.left, window.innerWidth - 230));
    pos = above
      ? `left:${left}px; bottom:${window.innerHeight - r.top + 6}px`
      : `left:${left}px; top:${r.bottom + 6}px`;
    const away = (e: PointerEvent) => {
      if (!box?.contains(e.target as Node) && !anchor?.contains(e.target as Node)) open = false;
    };
    const key = (e: KeyboardEvent) => e.key === "Escape" && (open = false);
    window.addEventListener("pointerdown", away, true);
    window.addEventListener("keydown", key);
    queueMicrotask(() => box?.querySelector<HTMLElement>("button")?.focus());
    return () => {
      window.removeEventListener("pointerdown", away, true);
      window.removeEventListener("keydown", key);
    };
  });

  /** Out to the page itself: a menu inside a moved or blurred bar would be placed from the bar. */
  function toBody(node: HTMLElement) {
    document.body.appendChild(node);
    return { destroy: () => node.remove() };
  }

  function go(p: Page) {
    open = false;
    router.go(p);
  }
</script>

{#if open}
  <div class="menu" role="menu" bind:this={box} style={pos} use:toBody>
    {#each ITEMS as it (it.page)}
      <button
        role="menuitem"
        aria-current={router.page === it.page ? "page" : undefined}
        onclick={() => go(it.page)}><Icon name={it.icon} size={17} /><span>{t(it.key)}</span></button
      >
    {/each}
  </div>
{/if}

<style>
  .menu {
    position: fixed;
    z-index: 500;
    min-width: 13rem;
    padding: 0.3rem;
    display: grid;
    gap: 2px;
    border-radius: var(--r-md);
    background: var(--c-surface);
    border: 1px solid color-mix(in srgb, var(--c-text) 10%, transparent);
    box-shadow: 0 10px 30px rgb(0 0 0 / 0.4);
  }
  button {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0.5rem 0.6rem;
    border: 0;
    border-radius: var(--r-sm);
    background: none;
    color: inherit;
    font: inherit;
    font-size: 0.9rem;
    text-align: left;
    cursor: pointer;
  }
  button:hover,
  button:focus-visible,
  button[aria-current="page"] {
    background: var(--c-surface-2);
    outline: none;
  }
  button :global(.icon) {
    color: var(--c-text-muted);
  }
</style>
