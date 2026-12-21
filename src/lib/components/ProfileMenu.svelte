<script lang="ts">
  // The account button's menu: switch accounts in one click, plus the rarely opened pages
  // about the player (statistics, performance), so they don't need a place in the menu.
  import Icon from "./Icon.svelte";
  import SkinFace from "./SkinFace.svelte";
  import { router, type Page } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { ui } from "../stores/ui.svelte";
  import { commands, DEFAULT_SKIN, errorMessage, type Account } from "../api";
  import { t } from "../i18n/index.svelte";

  let { anchor, open = $bindable(false) }: { anchor: HTMLElement | undefined; open?: boolean } = $props();

  const ITEMS: { page: Page; icon: string; key: string }[] = [
    { page: "stats", icon: "navStats", key: "nav.stats" },
    { page: "performance", icon: "navPerf", key: "nav.performance" },
    { page: "cloud", icon: "cloud", key: "nav.cloud" },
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

  async function use(a: Account) {
    open = false;
    if (a.id === app.accounts?.selected) return;
    await commands.selectAccount(a.id).catch((e) => toasts.error(errorMessage(e)));
    await app.refreshAccounts();
  }
</script>

{#if open}
  <div class="menu" role="menu" bind:this={box} style={pos} use:toBody>
    {#each app.accounts?.accounts ?? [] as a (a.id)}
      {@const active = a.id === app.accounts?.selected}
      <button role="menuitemradio" aria-checked={active} class="acc" onclick={() => use(a)}>
        <SkinFace skinUrl={a.skinUrl ?? DEFAULT_SKIN} size={26} />
        <span class="who">
          <span class="truncate">{a.username}</span>
          <small class:warn={a.needsRelogin}
            >{a.needsRelogin
              ? t("accounts.reloginNeeded")
              : a.kind === "microsoft"
                ? t("accounts.microsoft")
                : t("accounts.offline")}</small
          >
        </span>
        {#if active}<span class="tick"><Icon name="check" size={16} /></span>{/if}
      </button>
    {/each}
    <button
      role="menuitem"
      aria-current={router.page === "accounts" ? "page" : undefined}
      onclick={() => go("accounts")}
      ><Icon name="users" size={17} /><span>{t("nav.accountMenu.manage")}</span></button
    >
    <hr />
    {#each ITEMS as it (it.page)}
      <button
        role="menuitem"
        aria-current={router.page === it.page ? "page" : undefined}
        onclick={() => go(it.page)}><Icon name={it.icon} size={17} /><span>{t(it.key)}</span></button
      >
    {/each}
    <button
      role="menuitem"
      onclick={() => {
        open = false;
        ui.tour = true;
      }}><Icon name="sparkles" size={17} /><span>{t("tour.menu")}</span></button
    >
  </div>
{/if}

<style>
  .menu {
    position: fixed;
    z-index: 500;
    min-width: 14rem;
    max-width: 18rem;
    padding: 0.3rem;
    display: grid;
    gap: 2px;
    border-radius: var(--r-lg);
    background: var(--c-surface);
    border: 1px solid var(--c-border);
    box-shadow: var(--shadow-lg);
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
  .acc {
    padding: 0.4rem 0.6rem;
  }
  .acc :global(img),
  .acc :global(canvas) {
    border-radius: var(--r-sm);
  }
  .who {
    display: grid;
    min-width: 0;
    flex: 1;
    line-height: 1.2;
  }
  .who small {
    color: var(--c-text-muted);
    font-size: 0.75rem;
  }
  .who small.warn {
    color: var(--c-warning);
  }
  .tick :global(.icon) {
    color: var(--c-accent);
  }
  hr {
    margin: 0.25rem 0.3rem;
    border: 0;
    border-top: 1px solid color-mix(in srgb, var(--c-text) 10%, transparent);
  }
  /* Same as the menu's own drop-downs in each look. */
  :global(:root[data-look="glass"]) .menu {
    background: color-mix(in srgb, var(--c-surface) 62%, transparent);
    -webkit-backdrop-filter: blur(18px) saturate(160%);
    backdrop-filter: blur(18px) saturate(160%);
  }
  :global(:root[data-look="neon"]) .menu {
    background: color-mix(in srgb, var(--c-bg) 70%, var(--c-surface));
  }
</style>
