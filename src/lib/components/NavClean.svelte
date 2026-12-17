<script lang="ts">
  // "Clean" menu position: one quiet bar on top. A few pages as words in the middle, the rest
  // under "More", the tools (search, console, settings, account) as small icons on the right.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { tick } from "svelte";
  import { DISCORD_URL, REPO_URL } from "../links";
  import { DEFAULT_SKIN } from "../api";
  import Icon from "./Icon.svelte";
  import SkinFace from "./SkinFace.svelte";
  import Logo from "./Logo.svelte";
  import { layout, type NavDef } from "../stores/layout.svelte";
  import { themes } from "../theme/engine.svelte";
  import { dashboards } from "../stores/dashboards.svelte";
  import { ui } from "../stores/ui.svelte";
  import { router, type Page } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { t } from "../i18n/index.svelte";

  let { onpalette }: { onpalette: () => void } = $props();

  /** Pages that live as icons on the right instead of words in the middle. */
  const TOOLS = new Set<Page>(["settings", "console", "accounts"]);
  /** Words in the middle before the rest goes under "More": few, so the eye has one place to go. */
  const SHOWN = 5;

  const pages = $derived(layout.nav.filter((i) => i.visible && !TOOLS.has(i.page)));
  const main = $derived(pages.slice(0, SHOWN));
  const rest = $derived(pages.slice(SHOWN));
  const spring = $derived(layout.springy && themes.active.motion.enabled && !themes.reducedMotion);
  const account = $derived(app.selectedAccount);
  const runningCount = $derived(Object.keys(app.running).length);

  const active = (p: Page) =>
    router.page === p ||
    (p === "instances" && router.page === "instance") ||
    (p === "settings" && router.page === "themeEditor");
  const restActive = $derived(rest.some((i) => active(i.page)) || router.page === "dashboard");

  let open = $state(false);
  let moreEl = $state<HTMLElement>();
  let tabsEl = $state<HTMLElement>();
  let pill = $state<{ x: number; w: number } | null>(null);

  function measure() {
    const el = tabsEl?.querySelector<HTMLElement>('.tab[aria-current="page"]');
    pill = el ? { x: el.offsetLeft, w: el.offsetWidth } : null;
  }
  $effect(() => {
    void [router.page, router.params.id, main.length, rest.length, t("nav.home")];
    void tick().then(measure);
  });
  $effect(() => {
    if (!tabsEl) return;
    const ro = new ResizeObserver(measure);
    ro.observe(tabsEl);
    return () => ro.disconnect();
  });

  function go(item: NavDef) {
    open = false;
    router.go(item.page);
  }
  function outside(e: PointerEvent) {
    if (open && moreEl && !moreEl.contains(e.target as Node)) open = false;
  }
  function onkey(e: KeyboardEvent) {
    if (open && e.key === "Escape") {
      open = false;
      e.stopPropagation();
    }
  }
</script>

<svelte:window onpointerdown={outside} onkeydown={onkey} />

<div class="navslot" data-side="clean">
  <nav class="bar" aria-label="Main">
    <button class="brand" onclick={() => router.go("home")} title={t("nav.home")}>
      <span class="logo"><Logo /></span>
      <span class="name">Aerion</span>
    </button>

    <div class="mid">
      <div class="tabs" bind:this={tabsEl}>
        {#if pill}
          <span
            class="pill"
            class:sliding={spring}
            aria-hidden="true"
            style:transform="translateX({pill.x}px)"
            style:width="{pill.w}px"
          ></span>
        {/if}
        {#each main as item (item.page)}
          <button class="tab" aria-current={active(item.page) ? "page" : undefined} onclick={() => go(item)}
            >{t(item.key)}</button
          >
        {/each}
        {#if rest.length || dashboards.pages.length}
          <div class="more" bind:this={moreEl}>
            <button
              class="tab"
              aria-current={restActive ? "page" : undefined}
              aria-expanded={open}
              aria-haspopup="menu"
              onclick={() => (open = !open)}>{t("common.more")}<Icon name="chevronDown" size={13} /></button
            >
            {#if open}
              <div class="menu" role="menu">
                {#each rest as item (item.page)}
                  <button
                    role="menuitem"
                    class="row"
                    aria-current={active(item.page) ? "page" : undefined}
                    onclick={() => go(item)}
                  >
                    <Icon name={item.icon} size={17} />
                    <span>{t(item.key)}</span>
                  </button>
                {/each}
                {#each dashboards.pages as d (d.id)}
                  <button
                    role="menuitem"
                    class="row"
                    aria-current={router.page === "dashboard" && router.params.id === d.id
                      ? "page"
                      : undefined}
                    onclick={() => {
                      open = false;
                      router.go("dashboard", { id: d.id });
                    }}
                  >
                    <Icon name={d.icon} size={17} />
                    <span>{d.name}</span>
                  </button>
                {/each}
                <span class="line" aria-hidden="true"></span>
                <button
                  role="menuitem"
                  class="row"
                  onclick={() => {
                    open = false;
                    ui.customize = "nav";
                  }}
                >
                  <Icon name="sliders" size={17} />
                  <span>{t("layout.navTitle")}</span>
                </button>
                <div class="links">
                  <button
                    class="icon"
                    onclick={() => openUrl(REPO_URL)}
                    aria-label={t("nav.github")}
                    title={t("nav.github")}><Icon name="github" size={15} /></button
                  >
                  <button
                    class="icon"
                    onclick={() => openUrl(DISCORD_URL)}
                    aria-label={t("nav.discord")}
                    title={t("nav.discord")}><Icon name="discord" size={15} /></button
                  >
                </div>
              </div>
            {/if}
          </div>
        {/if}
      </div>
    </div>

    <div class="tools">
      <button
        class="icon"
        onclick={onpalette}
        aria-label={t("common.search")}
        title="{t('common.search')} · Ctrl K"><Icon name="search" size={17} /></button
      >
      <button
        class="icon"
        aria-current={active("console") ? "page" : undefined}
        onclick={() => router.go("console")}
        aria-label={t("nav.console")}
        title={t("nav.console")}
      >
        <Icon name="terminal" size={17} />
        {#if runningCount > 0}<span class="dot" aria-label={t("console.running")}></span>{/if}
      </button>
      <button
        class="icon"
        aria-current={active("settings") ? "page" : undefined}
        onclick={() => router.go("settings")}
        aria-label={t("nav.settings")}
        title={t("nav.settings")}><Icon name="settings" size={17} /></button
      >
      <button
        class="account"
        aria-current={active("accounts") ? "page" : undefined}
        onclick={() => router.go("accounts")}
        title={account?.username ?? t("nav.accounts")}
      >
        <SkinFace skinUrl={account ? (account.skinUrl ?? DEFAULT_SKIN) : null} size={26} />
        <span class="who truncate">{account?.username ?? t("accounts.empty")}</span>
      </button>
    </div>
  </nav>
</div>

<style>
  /* Few sizes, one rhythm: 8 / 12 / 16 / 24 px, text 13–14 px, medium weights. */
  .bar {
    position: relative;
    z-index: 3;
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: center;
    height: 3.75rem;
    padding: 0 1.5rem;
  }
  .brand {
    justify-self: start;
    display: flex;
    align-items: center;
    gap: 0.55rem;
    padding: 0.25rem 0.4rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text);
    font-family: var(--font-display);
    font-weight: 700;
    font-size: 0.95rem;
    letter-spacing: -0.01em;
    cursor: pointer;
  }
  .logo {
    display: grid;
    width: 1.6rem;
    height: 1.6rem;
    color: var(--c-accent);
  }
  .logo :global(svg) {
    width: 100%;
    height: 100%;
  }
  .mid {
    justify-self: center;
    min-width: 0;
  }
  .tabs {
    position: relative;
    display: flex;
    align-items: center;
    gap: 0.25rem;
  }
  .tab {
    position: relative;
    z-index: 1;
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    height: 2.125rem;
    padding: 0 0.95rem;
    border: 0;
    border-radius: 999px;
    background: transparent;
    color: var(--c-text-muted);
    font-size: 0.875rem;
    font-weight: 540;
    white-space: nowrap;
    cursor: pointer;
    transition: color var(--dur) var(--ease);
  }
  .tab:hover,
  .tab[aria-expanded="true"] {
    color: var(--c-text);
  }
  .tab[aria-current="page"] {
    color: var(--c-text);
    font-weight: 600;
  }
  /* The current page: a soft pill that slides between the words. */
  .pill {
    position: absolute;
    left: 0;
    top: 50%;
    height: 2.125rem;
    margin-top: -1.0625rem;
    border-radius: 999px;
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
    pointer-events: none;
  }
  .pill.sliding {
    transition:
      transform var(--dur-slow) var(--spring),
      width var(--dur-slow) var(--spring);
  }
  .more {
    position: relative;
  }
  .menu {
    position: absolute;
    top: calc(100% + 0.5rem);
    left: 50%;
    z-index: 10;
    display: flex;
    flex-direction: column;
    gap: 0.125rem;
    min-width: 13rem;
    padding: 0.375rem;
    transform: translateX(-50%);
    background: var(--c-surface);
    border: 1px solid var(--c-border);
    border-radius: var(--r-lg);
    box-shadow: var(--shadow-lg);
    animation: drop var(--dur) var(--ease);
  }
  @keyframes drop {
    from {
      opacity: 0;
      transform: translate(-50%, -0.25rem);
    }
  }
  .row {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    height: 2.25rem;
    padding: 0 0.75rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text-muted);
    font-size: 0.875rem;
    font-weight: 540;
    text-align: left;
    cursor: pointer;
  }
  .row:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  .row[aria-current="page"] {
    color: var(--c-text);
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
  }
  .line {
    height: 1px;
    margin: 0.25rem 0.5rem;
    background: var(--c-border);
  }
  .links {
    display: flex;
    gap: 0.25rem;
    padding: 0.125rem 0.25rem 0;
  }
  .tools {
    justify-self: end;
    display: flex;
    align-items: center;
    gap: 0.25rem;
  }
  .icon {
    position: relative;
    display: grid;
    place-items: center;
    width: 2.25rem;
    height: 2.25rem;
    border: 0;
    border-radius: 999px;
    background: transparent;
    color: var(--c-text-muted);
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  .icon:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  .icon[aria-current="page"] {
    color: var(--c-text);
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
  }
  .dot {
    position: absolute;
    top: 0.45rem;
    right: 0.45rem;
    width: 0.45rem;
    height: 0.45rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .account {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    max-width: 11rem;
    height: 2.25rem;
    margin-left: 0.375rem;
    padding: 0 0.75rem 0 0.3rem;
    border: 0;
    border-radius: 999px;
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
    color: var(--c-text);
    font-size: 0.8125rem;
    font-weight: 560;
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  .account:hover,
  .account[aria-current="page"] {
    background: color-mix(in srgb, var(--c-text) 11%, transparent);
  }
  .account :global(canvas) {
    border-radius: 6px;
  }
  /* A narrow window keeps the bar on one line: the account's name and the brand's word go first. */
  @media (max-width: 860px) {
    .who,
    .name {
      display: none;
    }
    .account {
      padding-right: 0.3rem;
    }
  }
</style>
