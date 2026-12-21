<script lang="ts">
  // The "clean" menu look, wherever the menu sits: a few pages in the open (words across a bar,
  // icon and word down a side), the rest under "More", the tools (search, console, settings,
  // account) as small icons. No panel, no frame: the current page is a soft pill.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { tick } from "svelte";
  import { DISCORD_URL, REPO_URL } from "../links";
  import { DEFAULT_SKIN } from "../api";
  import Icon from "./Icon.svelte";
  import SkinFace from "./SkinFace.svelte";
  import ProfileMenu from "./ProfileMenu.svelte";
  import Logo from "./Logo.svelte";
  import { layout, type NavDef } from "../stores/layout.svelte";
  import { reorderable } from "../reorder";
  import { themes } from "../theme/engine.svelte";
  import { dashboards } from "../stores/dashboards.svelte";
  import { ui } from "../stores/ui.svelte";
  import { router, type Page } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { t } from "../i18n/index.svelte";

  let { onpalette }: { onpalette: () => void } = $props();

  /** Pages in the open before the rest goes under "More": few, so the eye has one place to go. */
  const SHOWN = 5;

  const side = $derived(layout.side);
  const vertical = $derived(side === "left" || side === "right");
  /** A side menu as a slim column of icons (the "icons" and "hover" menu styles). */
  const slim = $derived(vertical && layout.mode !== "fixed");
  const pages = $derived(
    layout.nav.filter((i) => i.visible && i.id !== "accounts" && !layout.tools.includes(i.id)),
  );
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

  // The foot's small buttons: search, "customize menu" and the pages the player put down there.
  // They can be dragged into another order.
  const OWN_ICON: Record<string, string> = {
    search: "search",
    customize: "sliders",
    console: "terminal",
    settings: "settings",
  };
  const OWN_LABEL: Record<string, string> = { search: "common.search", customize: "layout.navTitle" };
  const foot = $derived(
    layout.tools.flatMap((id): { id: string; icon: string; key: string; page: Page | null }[] => {
      if (id in OWN_LABEL) return [{ id, icon: OWN_ICON[id], key: OWN_LABEL[id], page: null }];
      const d = layout.nav.find((i) => i.id === id);
      return d?.visible ? [{ id, icon: OWN_ICON[id] ?? d.icon, key: d.key, page: d.page }] : [];
    }),
  );
  function useTool(id: string, page: Page | null) {
    if (page) router.go(page);
    else if (id === "search") onpalette();
    else {
      open = false;
      ui.customize = "nav";
    }
  }
  let open = $state(false);
  let profileOpen = $state(false);
  let accountEl = $state<HTMLElement>();
  let moreEl = $state<HTMLElement>();
  let tabsEl = $state<HTMLElement>();
  let pill = $state<{ x: number; y: number; w: number; h: number } | null>(null);

  function measure() {
    const el = tabsEl?.querySelector<HTMLElement>('.tab[aria-current="page"]');
    pill = el ? { x: el.offsetLeft, y: el.offsetTop, w: el.offsetWidth, h: el.offsetHeight } : null;
  }
  $effect(() => {
    void [router.page, router.params.id, main.length, rest.length, side, slim, t("nav.home")];
    void tick().then(measure);
  });
  $effect(() => {
    if (!tabsEl) return;
    const ro = new ResizeObserver(measure);
    ro.observe(tabsEl);
    return () => ro.disconnect();
  });

  /** A right click anywhere on the menu: edit it (order, hidden pages, dividers). */
  function customize(e: MouseEvent) {
    e.preventDefault();
    open = false;
    ui.customize = "nav";
  }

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

<div class="navslot clean" data-side={side} data-look={layout.look} class:vertical class:slim>
  <nav class="bar" aria-label="Main" data-tour="nav" oncontextmenu={customize}>
    {#if side !== "hotbar"}
      <button class="brand" onclick={() => router.go("home")} title={t("nav.home")}>
        <span class="logo"><Logo /></span>
        <span class="name">Aerion</span>
      </button>
    {/if}

    <div class="tabs" bind:this={tabsEl} use:reorderable={{ onmove: (a, b) => void layout.moveNav(a, b) }}>
      {#if pill}
        <span
          class="pill"
          class:sliding={spring}
          aria-hidden="true"
          style:transform="translate({pill.x}px, {pill.y}px)"
          style:width="{pill.w}px"
          style:height="{pill.h}px"
        ></span>
      {/if}
      {#each main as item (item.page)}
        <button
          class="tab"
          data-reorder={item.id}
          data-tour={item.page}
          aria-current={active(item.page) ? "page" : undefined}
          title={slim ? t(item.key) : undefined}
          onclick={() => go(item)}
        >
          {#if vertical}<Icon name={item.icon} size={18} />{/if}
          <span class="word">{t(item.key)}</span>
        </button>
      {/each}
      {#if rest.length || dashboards.pages.length}
        <div class="more" bind:this={moreEl}>
          <button
            class="tab"
            data-tour="more"
            aria-current={restActive ? "page" : undefined}
            aria-expanded={open}
            aria-haspopup="menu"
            title={slim ? t("common.more") : undefined}
            onclick={() => (open = !open)}
          >
            {#if vertical}<Icon name="more" size={18} />{/if}
            <span class="word">{t("common.more")}</span>
            {#if !vertical}<Icon name="chevronDown" size={13} />{/if}
          </button>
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
                  aria-current={router.page === "dashboard" && router.params.id === d.id ? "page" : undefined}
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

    <div class="tools" use:reorderable={{ onmove: (a, b) => void layout.moveTool(a, b) }}>
      {#each foot as tool (tool.id)}
        <button
          class="icon"
          data-reorder={tool.id}
          data-tour={tool.page ?? tool.id}
          aria-current={tool.page && active(tool.page) ? "page" : undefined}
          onclick={() => useTool(tool.id, tool.page)}
          aria-label={t(tool.key)}
          title="{t(tool.key)}{tool.id === 'search' ? ' · Ctrl K' : ''} · {t('nav.toolsDrag')}"
        >
          <Icon name={tool.icon} size={17} />
          {#if tool.page === "console" && runningCount > 0}<span class="dot" aria-label={t("console.running")}
            ></span>{/if}
        </button>
      {/each}
      <button
        class="account"
        data-tour="account"
        bind:this={accountEl}
        aria-haspopup="menu"
        aria-expanded={profileOpen}
        aria-current={active("accounts") || active("stats") || active("performance") || active("cloud")
          ? "page"
          : undefined}
        onclick={() => (profileOpen = !profileOpen)}
        title={account?.username ?? t("nav.accounts")}
      >
        {#if account}
          <SkinFace skinUrl={account.skinUrl ?? DEFAULT_SKIN} size={24} />
        {:else}
          <span class="nobody" aria-hidden="true"><Icon name="navAccount" size={16} /></span>
        {/if}
        <span class="who truncate">{account?.username ?? t("nav.signIn")}</span>
      </button>
      <ProfileMenu anchor={accountEl} bind:open={profileOpen} />
    </div>
  </nav>
</div>

<style>
  /* Few sizes, one rhythm: 4 / 8 / 12 / 16 / 24 px, text 13–14 px, medium weights. */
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
    flex: none;
    color: var(--c-accent);
  }
  .logo :global(svg) {
    width: 100%;
    height: 100%;
  }
  .tabs {
    position: relative;
    justify-self: center;
    display: flex;
    align-items: center;
    gap: 0.25rem;
    min-width: 0;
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
  /* The current page: a soft pill that slides between the pages. */
  .pill {
    position: absolute;
    left: 0;
    top: 0;
    border-radius: 999px;
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
    pointer-events: none;
  }
  .pill.sliding {
    transition:
      transform var(--dur-slow) var(--spring),
      width var(--dur-slow) var(--spring),
      height var(--dur-slow) var(--spring);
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
    white-space: nowrap;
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
    flex: none;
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
    padding: 0 0.75rem 0 0.35rem;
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
  /* No account yet: a figure in place of the empty face, so the button reads as "sign in". */
  .nobody {
    display: grid;
    place-items: center;
    width: 24px;
    height: 24px;
    flex: none;
    border-radius: 6px;
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
    color: var(--c-accent);
  }
  .account :global(canvas) {
    border-radius: 6px;
  }

  /* At the bottom: the same bar; "More" opens upwards. */
  [data-side="bottom"] .menu,
  [data-side="hotbar"] .menu {
    top: auto;
    bottom: calc(100% + 0.5rem);
  }

  /* The bottom bar position: one floating capsule over the page, pages and tools in a row. */
  [data-side="hotbar"] {
    position: fixed;
    left: 50%;
    bottom: 0.9rem;
    z-index: 20;
    transform: translateX(-50%);
  }
  [data-side="hotbar"] .bar {
    display: flex;
    gap: 0.5rem;
    height: auto;
    padding: 0.3rem;
    background: color-mix(in srgb, var(--c-surface) calc(var(--glass) * 85%), transparent);
    -webkit-backdrop-filter: blur(var(--blur));
    backdrop-filter: blur(var(--blur));
    border: 1px solid var(--c-border);
    border-radius: 999px;
    box-shadow: var(--shadow-md);
  }
  [data-side="hotbar"] .tools {
    padding-left: 0.5rem;
    border-left: 1px solid var(--c-border);
  }
  [data-side="hotbar"] .who {
    display: none;
  }
  [data-side="hotbar"] .account {
    margin-left: 0;
    padding-right: 0.35rem;
  }

  /* On a side: a quiet column, icon and word per page, the tools at the foot. */
  .vertical {
    /* The window under Aerion's own title bar. */
    height: calc(100vh - var(--titlebar-h));
  }
  .vertical .bar {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 1rem;
    width: 13rem;
    height: 100%;
    padding: 1.25rem 0.75rem 1rem;
  }
  .vertical .brand {
    align-self: flex-start;
  }
  .vertical .tabs {
    flex-direction: column;
    align-items: stretch;
    gap: 0.125rem;
  }
  .vertical .tab {
    justify-content: flex-start;
    gap: 0.75rem;
    width: 100%;
    height: 2.375rem;
    padding: 0 0.8rem;
    border-radius: var(--r-md);
  }
  .vertical .pill {
    border-radius: var(--r-md);
  }
  .vertical .more .tab {
    width: 100%;
  }
  .vertical .menu {
    top: 0;
    left: calc(100% + 0.5rem);
    transform: none;
  }
  [data-side="right"] .menu {
    left: auto;
    right: calc(100% + 0.5rem);
  }
  .vertical .tools {
    flex-wrap: wrap;
    margin-top: auto;
    justify-self: auto;
  }
  .vertical .account {
    flex: 1 1 100%;
    max-width: none;
    order: -1;
    margin: 0 0 0.25rem;
  }

  /* A side menu in the "icons" or "hover" style: a slim column of icons. */
  .slim .bar {
    width: 4rem;
    align-items: center;
    padding-inline: 0.5rem;
  }
  .slim .name,
  .slim .word,
  .slim .who {
    display: none;
  }
  .slim .brand {
    align-self: center;
  }
  .slim .tab {
    justify-content: center;
    width: 2.75rem;
    padding: 0;
  }
  .slim .tools {
    flex-direction: column;
  }
  .slim .account {
    flex: none;
    width: 2.25rem;
    padding: 0;
    justify-content: center;
  }

  /* ── Other looks on the same frame ─────────────────────────────────────────────────────── */

  /* Glass and Floating: the menu is a panel of its own, clear of the window's edges. */
  [data-look="glass"]:not([data-side="hotbar"]) .bar,
  [data-look="float"]:not([data-side="hotbar"]) .bar {
    margin: 0.6rem 0.75rem;
    height: 3.25rem;
    padding: 0 0.5rem 0 0.75rem;
    border-radius: 999px;
  }
  [data-look="glass"].vertical .bar,
  [data-look="float"].vertical .bar {
    height: calc(100% - 1.2rem);
    margin: 0.6rem;
    padding: 1.1rem 0.6rem 0.75rem;
    border-radius: var(--r-xl, 1.25rem);
  }
  [data-look="glass"] .bar {
    background: color-mix(in srgb, var(--c-surface) 42%, transparent);
    -webkit-backdrop-filter: blur(18px) saturate(160%);
    backdrop-filter: blur(18px) saturate(160%);
    border: 1px solid color-mix(in srgb, #fff 13%, transparent);
    box-shadow:
      inset 0 1px 0 color-mix(in srgb, #fff 10%, transparent),
      0 8px 30px rgb(0 0 0 / 0.28);
  }
  [data-look="glass"] .pill {
    background: color-mix(in srgb, #fff 13%, transparent);
    box-shadow: inset 0 1px 0 color-mix(in srgb, #fff 16%, transparent);
  }
  [data-look="glass"] .menu {
    background: color-mix(in srgb, var(--c-surface) 62%, transparent);
    -webkit-backdrop-filter: blur(18px) saturate(160%);
    backdrop-filter: blur(18px) saturate(160%);
    border-color: color-mix(in srgb, #fff 13%, transparent);
  }
  /* Lite mode: no blur to work out every frame; the glass turns solid. */
  :global([data-lite="on"]) [data-look="glass"] .bar,
  :global([data-lite="on"]) [data-look="glass"] .menu {
    -webkit-backdrop-filter: none;
    backdrop-filter: none;
    background: var(--c-surface);
  }

  /* Neon: dark and quiet; the current page and what is under the pointer glow in the accent. */
  [data-look="neon"] .bar {
    border-bottom: 1px solid color-mix(in srgb, var(--c-accent) 18%, transparent);
  }
  [data-look="neon"].vertical .bar {
    border-bottom: 0;
    border-right: 1px solid color-mix(in srgb, var(--c-accent) 18%, transparent);
  }
  [data-look="neon"][data-side="right"] .bar {
    border-right: 0;
    border-left: 1px solid color-mix(in srgb, var(--c-accent) 18%, transparent);
  }
  [data-look="neon"][data-side="bottom"] .bar {
    border-bottom: 0;
    border-top: 1px solid color-mix(in srgb, var(--c-accent) 18%, transparent);
  }
  [data-look="neon"] .pill {
    background: color-mix(in srgb, var(--c-accent) 14%, transparent);
    box-shadow:
      0 0 0 1px color-mix(in srgb, var(--c-accent) 45%, transparent),
      0 0 18px color-mix(in srgb, var(--c-accent) 35%, transparent);
  }
  [data-look="neon"] .tab[aria-current="page"],
  [data-look="neon"] .icon[aria-current="page"] {
    color: var(--c-accent);
    text-shadow: 0 0 10px color-mix(in srgb, var(--c-accent) 60%, transparent);
  }
  [data-look="neon"] .tab:hover,
  [data-look="neon"] .icon:hover {
    color: var(--c-accent);
  }
  [data-look="neon"] .icon[aria-current="page"] {
    background: color-mix(in srgb, var(--c-accent) 14%, transparent);
  }
  [data-look="neon"] .logo {
    filter: drop-shadow(0 0 6px color-mix(in srgb, var(--c-accent) 70%, transparent));
  }

  /* Floating: a solid panel with a shadow; the current page sits on an accent block with a
     darker lower edge, as the launcher's main buttons do. */
  [data-look="float"] .bar {
    background: var(--c-surface);
    border: 1px solid var(--c-border);
    box-shadow: var(--shadow-lg);
  }
  [data-look="float"] .pill {
    background: var(--c-accent);
    box-shadow: inset 0 -3px 0 rgb(0 0 0 / 0.2);
  }
  [data-look="float"] .tab[aria-current="page"] {
    color: var(--c-accent-text);
  }
  [data-look="float"].vertical .pill {
    border-radius: var(--r-md);
  }

  /* The bottom bar position in these looks: its capsule takes the look's surface. */
  [data-look="float"][data-side="hotbar"] .bar {
    background: var(--c-surface);
    box-shadow: var(--shadow-lg);
  }
  [data-look="neon"][data-side="hotbar"] .bar {
    border: 1px solid color-mix(in srgb, var(--c-accent) 30%, transparent);
    box-shadow: 0 0 24px color-mix(in srgb, var(--c-accent) 18%, transparent);
  }

  /* A narrow window keeps a bar on one line: the account's name and the brand's word go first. */
  @media (max-width: 860px) {
    .bar .who,
    .bar .name {
      display: none;
    }
    .account {
      padding-right: 0.35rem;
    }
  }
</style>
