<script lang="ts">
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { DISCORD_URL, REPO_URL } from "../links";
  import Icon from "./Icon.svelte";
  import { reorderable } from "../reorder";
  import SkinFace from "./SkinFace.svelte";
  import ProfileMenu from "./ProfileMenu.svelte";
  import { DEFAULT_SKIN } from "../api";
  import Logo from "./Logo.svelte";
  import InstanceIcon from "./InstanceIcon.svelte";
  import { tick } from "svelte";
  import { layout } from "../stores/layout.svelte";
  import { themes } from "../theme/engine.svelte";
  import { dashboards } from "../stores/dashboards.svelte";
  import { ui } from "../stores/ui.svelte";
  import { router, type Page } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { t } from "../i18n/index.svelte";

  let { onpalette }: { onpalette: () => void } = $props();

  const items = $derived(layout.nav.filter((i) => i.visible));
  const favorites = $derived(layout.navFavorites ? app.instances.filter((i) => i.favorite).slice(0, 6) : []);

  const side = $derived(layout.side);
  const hotbar = $derived(side === "hotbar");
  const horizontal = $derived(side === "top" || side === "bottom" || hotbar);
  const mode = $derived(horizontal ? "fixed" : layout.mode);
  const spring = $derived(layout.springy && themes.active.motion.enabled && !themes.reducedMotion);
  let hovered = $state(false);
  let itemsEl = $state<HTMLElement>();
  let slide = $state<{ x: number; y: number; w: number; h: number } | null>(null);

  let collapsed = $state(readCollapsed());
  // Hover mode is a slim rail that opens under the cursor; icons mode never opens.
  const shut = $derived(mode === "fixed" ? collapsed : mode === "icons" || !hovered);

  function measure() {
    const el = itemsEl?.querySelector<HTMLElement>('.item[aria-current="page"]');
    slide = el ? { x: el.offsetLeft, y: el.offsetTop, w: el.offsetWidth, h: el.offsetHeight } : null;
  }
  $effect(() => {
    // Re-measure whenever something that moves the active button changes.
    void [
      router.page,
      router.params.id,
      items.length,
      shut,
      side,
      layout.iconSize,
      layout.gaps,
      dashboards.pages.length,
    ];
    void tick().then(measure);
  });
  $effect(() => {
    if (!itemsEl) return;
    const ro = new ResizeObserver(measure);
    ro.observe(itemsEl);
    return () => ro.disconnect();
  });
  function readCollapsed() {
    try {
      return localStorage.getItem("nav.collapsed") === "1";
    } catch {
      return false;
    }
  }
  function toggle() {
    collapsed = !collapsed;
    try {
      localStorage.setItem("nav.collapsed", collapsed ? "1" : "0");
    } catch {
      /* storage unavailable */
    }
  }

  const active = (p: Page) =>
    router.page === p ||
    (p === "instances" && router.page === "instance") ||
    (p === "settings" && router.page === "themeEditor");
  const runningCount = $derived(Object.keys(app.running).length);

  // Hotbar: keys 1–9 pick a slot, like in the game (not while typing), and the wheel over the bar
  // moves the selection.
  const pages = $derived(items.map((i) => i.page));
  function typing(e: Event) {
    const el = e.target as HTMLElement | null;
    return !!el?.closest("input, textarea, select, [contenteditable=''], [contenteditable='true'], dialog");
  }
  function onkey(e: KeyboardEvent) {
    if (!hotbar || e.ctrlKey || e.metaKey || e.altKey || typing(e)) return;
    if (/^[1-9]$/.test(e.key) && pages[Number(e.key) - 1]) {
      router.go(pages[Number(e.key) - 1]);
      e.preventDefault();
    }
  }
  let wheelAt = 0;
  function onwheel(e: WheelEvent) {
    if (!hotbar || !pages.length || Date.now() - wheelAt < 120) return;
    wheelAt = Date.now();
    const now = pages.findIndex((p) => active(p));
    const next = (Math.max(now, 0) + (e.deltaY > 0 ? 1 : -1) + pages.length) % pages.length;
    router.go(pages[next]);
    e.preventDefault();
  }
  let profileOpen = $state(false);
  let accountEl = $state<HTMLElement>();
  const account = $derived(app.selectedAccount);
</script>

<svelte:window onkeydown={onkey} />

<div
  class="navslot"
  class:rail={mode === "hover"}
  data-side={side}
  role="presentation"
  onmouseenter={() => (hovered = true)}
  onmouseleave={() => (hovered = false)}
  onfocusin={() => (hovered = true)}
  onfocusout={() => (hovered = false)}
>
  <nav
    class="nav"
    data-tour="nav"
    class:collapsed={shut}
    class:open={mode === "hover" && !shut}
    class:sliding={spring}
    class:labels={hotbar && layout.navLabels}
    style:--nav-icon="{layout.iconSize}px"
    aria-label="Main"
    oncontextmenu={(e) => {
      // A right click anywhere on the menu: edit it.
      e.preventDefault();
      ui.customize = "nav";
    }}
  >
    <div class="brand">
      <span class="logo"><Logo /></span>
      <span class="name">Aerion</span>
    </div>
    <div
      class="items"
      bind:this={itemsEl}
      {onwheel}
      use:reorderable={{ onmove: (a, b) => void layout.moveNav(a, b) }}
    >
      {#if spring && slide}
        <span
          class="slider"
          aria-hidden="true"
          style:transform="translate({slide.x}px, {slide.y}px)"
          style:width="{slide.w}px"
          style:height="{slide.h}px"
        ></span>
      {/if}
      {#each items as item, n (item.page)}
        <button
          class="item"
          data-reorder={item.id}
          data-tour={item.page}
          style:--i={n}
          aria-current={active(item.page) ? "page" : undefined}
          title={shut ? t(item.key) : undefined}
          onclick={() => router.go(item.page)}
        >
          <Icon name={item.icon} size={layout.iconSize} />
          <span class="label">{t(item.key)}</span>
          {#if hotbar && n < 9}<span class="num" aria-hidden="true">{n + 1}</span>{/if}
          {#if item.page === "console" && runningCount > 0}<span class="dot" aria-label={t("console.running")}
            ></span>{/if}
        </button>
        {#if layout.gaps.includes(item.id)}<span class="gap" aria-hidden="true"></span>{/if}
      {/each}
      {#each dashboards.pages as d (d.id)}
        <button
          class="item"
          aria-current={router.page === "dashboard" && router.params.id === d.id ? "page" : undefined}
          title={shut ? d.name : undefined}
          onclick={() => router.go("dashboard", { id: d.id })}
        >
          <Icon name={d.icon} size={layout.iconSize} />
          <span class="label">{d.name}</span>
        </button>
      {/each}
    </div>
    {#if favorites.length}
      <div class="favs" aria-label={t("instances.favorites")}>
        <span class="section label">{t("instances.favorites")}</span>
        {#each favorites as f (f.id)}
          {@const isRunning = !!app.running[f.id]}
          <div class="fav">
            <button
              class="item"
              aria-current={router.page === "instance" && router.params.id === f.id ? "page" : undefined}
              title={f.name}
              onclick={() => router.go("instance", { id: f.id })}
            >
              <InstanceIcon name={f.name} loader={f.loader} icon={f.icon} id={f.id} size={20} />
              <span class="label truncate">{f.name}</span>
              {#if isRunning}<span class="dot"></span>{/if}
            </button>
            <button
              class="icon-btn sm quick"
              aria-label={t(isRunning ? "common.stop" : "common.play") + ": " + f.name}
              title={t(isRunning ? "common.stop" : "common.play")}
              onclick={() => (isRunning ? app.stop(f.id) : app.launch(f.id))}
              ><Icon name={isRunning ? "stop" : "play"} size={13} /></button
            >
          </div>
        {/each}
      </div>
    {/if}
    <div class="spacer"></div>
    <button class="item palette" data-tour="search" onclick={onpalette} title={t("palette.placeholder")}>
      <Icon name="command" size={17} />
      <span class="label">{t("common.search")}</span>
      <kbd class="label">Ctrl K</kbd>
    </button>
    <button
      class="account"
      data-tour="account"
      bind:this={accountEl}
      aria-haspopup="menu"
      aria-expanded={profileOpen}
      onclick={() => (profileOpen = !profileOpen)}
      title={account?.username ?? t("nav.accounts")}
    >
      {#if account}
        <SkinFace skinUrl={account.skinUrl ?? DEFAULT_SKIN} size={28} />
      {:else}
        <span class="nobody" aria-hidden="true"><Icon name="navAccount" size={18} /></span>
      {/if}
      <span class="label truncate">{account?.username ?? t("nav.signIn")}</span>
    </button>
    <ProfileMenu anchor={accountEl} bind:open={profileOpen} />
    <div class="tools">
      <button
        class="icon-btn collapse"
        hidden={mode !== "fixed"}
        onclick={toggle}
        aria-label={collapsed ? t("nav.expand") : t("nav.collapse")}
        title={collapsed ? t("nav.expand") : t("nav.collapse")}
      >
        <Icon name="panelLeft" size={17} />
      </button>
      <button
        class="icon-btn github"
        onclick={() => openUrl(REPO_URL)}
        aria-label={t("nav.github")}
        title={t("nav.github")}><Icon name="github" size={16} /></button
      >
      <button
        class="icon-btn discord"
        onclick={() => openUrl(DISCORD_URL)}
        aria-label={t("nav.discord")}
        title={t("nav.discord")}><Icon name="discord" size={16} /></button
      >
      <button
        class="icon-btn customize"
        data-tour="customize"
        onclick={() => (ui.customize = "nav")}
        aria-label={t("layout.navTitle")}
        title={t("layout.navTitle")}><Icon name="sliders" size={16} /></button
      >
    </div>
  </nav>
</div>

<style>
  .nav {
    position: relative;
    z-index: 2;
    display: flex;
    flex-direction: column;
    gap: 0.25rem;
    width: 13.5rem;
    /* A panel of its own, clear of the window's edges, like the island on the home screen. */
    margin: var(--float);
    padding: var(--sp-4) var(--sp-3) var(--sp-3);
    background: color-mix(in srgb, var(--c-surface) calc(var(--glass) * 80%), transparent);
    -webkit-backdrop-filter: blur(var(--blur));
    backdrop-filter: blur(var(--blur));
    border: 1px solid var(--c-border);
    border-radius: var(--r-lg);
    box-shadow: var(--shadow-md);
    transition: width var(--dur) var(--ease);
  }
  .navslot {
    --float: 0.6rem;
  }
  .nav {
    /* The block behind the icon of the current page. It is worked out here, on the element that
       carries the icon size; on a parent it would not see that size. */
    --tile: calc(var(--nav-icon, 20px) + 0.7rem);
  }
  .nav.collapsed {
    width: 4.25rem;
  }
  .brand {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0 0.45rem 0.9rem;
    font-family: var(--font-display);
    font-weight: 700;
    font-size: 1.02rem;
    letter-spacing: -0.01em;
  }
  .logo {
    display: grid;
    width: 1.75rem;
    height: 1.75rem;
    flex: none;
    color: var(--c-accent);
  }
  .logo :global(svg) {
    width: 100%;
    height: 100%;
  }
  :global([data-spring="on"]) .logo {
    transition: transform var(--dur-slow) var(--spring);
  }
  :global([data-spring="on"]) .brand:hover .logo {
    transform: rotate(-12deg) scale(1.18);
  }
  .items {
    display: flex;
    flex-direction: column;
    gap: 0.15rem;
  }
  .item,
  .account {
    position: relative;
    display: flex;
    align-items: center;
    gap: 0.75rem;
    height: 2.5rem;
    padding: 0 0.75rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text-muted);
    font-weight: 560;
    cursor: pointer;
    text-align: left;
    white-space: nowrap;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  .item:hover,
  .account:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  .item[aria-current="page"] {
    background: var(--c-accent-soft);
    color: var(--c-text);
  }
  /* Main pages: no pill. The icon sits on a block that turns solid on the current page. */
  .items .item:hover,
  .items .item[aria-current="page"] {
    background: transparent;
  }
  .items .item::before,
  .slider::before {
    content: "";
    position: absolute;
    left: calc(0.75rem - 0.35rem);
    top: 50%;
    width: var(--tile);
    height: var(--tile);
    margin-top: calc(var(--tile) / -2);
    border-radius: var(--r-sm);
    background: transparent;
    transition: background var(--dur) var(--ease);
  }
  .items .item:hover::before {
    background: var(--c-hover);
  }
  .items .item[aria-current="page"]::before,
  .slider::before {
    background: var(--c-accent);
    /* A darker lower edge makes it read as a block, not a flat square. */
    box-shadow:
      inset 0 -3px 0 rgb(0 0 0 / 0.2),
      0 4px 14px color-mix(in srgb, var(--c-accent) 30%, transparent);
  }
  .items .item :global(.icon) {
    position: relative;
  }
  .items .item[aria-current="page"] :global(.icon) {
    color: var(--c-accent-text);
  }
  .items .item[aria-current="page"] .label {
    font-weight: 680;
  }
  .palette kbd {
    margin-left: auto;
  }
  .dot {
    position: absolute;
    left: 1.75rem;
    top: 0.55rem;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
    box-shadow: 0 0 0 3px color-mix(in srgb, var(--c-success) 25%, transparent);
  }
  .spacer {
    flex: 1;
  }
  .account {
    height: 3rem;
    margin: 0.2rem 0;
    padding: 0 0.5rem;
    gap: 0.6rem;
    color: var(--c-text);
    font-weight: 650;
    background: color-mix(in srgb, var(--c-surface-2) 70%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .tools {
    display: flex;
    justify-content: space-between;
  }
  /* GitHub sits with the customise button on the right. */
  .tools .github {
    margin-left: auto;
  }
  .favs {
    display: flex;
    flex-direction: column;
    gap: 0.15rem;
    margin-top: var(--sp-3);
    min-height: 0;
    overflow-y: auto;
  }
  .section {
    padding: 0 0.6rem 0.3rem;
    font-family: var(--font-display);
    font-size: 0.62rem;
    font-weight: 600;
    text-transform: uppercase;
    letter-spacing: 0.14em;
    color: var(--c-text-faint);
  }
  .fav {
    position: relative;
    display: flex;
    align-items: center;
  }
  .fav .item {
    flex: 1;
    min-width: 0;
    height: 2.3rem;
    font-size: 0.88rem;
  }
  .fav .quick {
    position: absolute;
    right: 0.25rem;
    opacity: 0;
    transition: opacity var(--dur) var(--ease);
  }
  .fav:hover .quick,
  .fav .quick:focus-visible {
    opacity: 1;
  }
  .collapsed .label,
  .collapsed .name {
    display: none;
  }
  .collapsed .item,
  .collapsed .account {
    justify-content: center;
    padding: 0;
  }
  .collapsed .items .item::before,
  .collapsed .slider::before {
    left: 50%;
    margin-left: calc(var(--tile) / -2);
  }
  .collapsed .brand {
    justify-content: center;
    padding: 0 0 0.9rem;
  }
  .collapsed .tools {
    flex-direction: column;
    align-items: center;
    gap: 0.2rem;
  }
  .collapsed .tools .github {
    margin-left: 0;
  }
  .collapsed .section,
  .collapsed .fav .quick {
    display: none;
  }

  /* The slot is the grid item; in hover mode it keeps only the slim rail's width and the menu opens over the page. */
  .navslot {
    display: flex;
    min-width: 0;
  }
  .navslot > .nav {
    flex: none;
    /* Short windows: the menu scrolls instead of losing its bottom buttons. */
    overflow-x: hidden;
    overflow-y: auto;
    scrollbar-width: none;
  }
  .navslot.rail {
    position: relative;
    z-index: 30;
    width: calc(4.25rem + 2 * var(--float));
  }
  .navslot.rail > .nav {
    position: absolute;
    top: 0;
    bottom: 0;
    left: 0;
  }
  .navslot.rail[data-side="right"] > .nav {
    left: auto;
    right: 0;
  }
  .nav.open {
    box-shadow: 0 0 40px rgb(0 0 0 / calc(var(--shadow-a) * 0.8));
  }

  /* Icon size follows the setting. */
  .logo {
    /* The mark is about 1.4 times as wide as tall. */
    width: calc(var(--nav-icon) * 1.85);
    height: calc(var(--nav-icon) * 1.32);
  }
  .item {
    height: calc(var(--nav-icon) + 1.3rem);
  }

  /* Dividers between groups of buttons. */
  .gap {
    flex: none;
    height: 1px;
    margin: 0.3rem 0.75rem;
    background: var(--c-border);
  }

  /* Springy mode: one highlight slides between the buttons. */
  .slider {
    position: absolute;
    left: 0;
    top: 0;
    pointer-events: none;
    will-change: transform;
    transition:
      transform var(--dur-slow) var(--spring),
      width var(--dur-slow) var(--spring),
      height var(--dur-slow) var(--spring);
  }
  .items {
    position: relative;
  }
  .sliding .items .item {
    z-index: 1;
  }
  .sliding .items .item[aria-current="page"] {
    background: transparent;
  }
  .sliding .items .item[aria-current="page"]::before {
    background: transparent;
    box-shadow: none;
  }
  .sliding .item :global(.icon) {
    transition: transform var(--dur) var(--spring);
  }
  .sliding .item:hover :global(.icon) {
    transform: scale(1.14) rotate(-4deg);
  }
  .sliding .item:active :global(.icon) {
    transform: scale(0.82);
  }
  .sliding .item {
    animation: nav-in var(--dur-slow) var(--spring) both;
    animation-delay: calc(var(--i, 0) * 28ms);
  }
  @keyframes nav-in {
    from {
      opacity: 0;
      transform: translateX(-10px) scale(0.96);
    }
    to {
      opacity: 1;
      transform: none;
    }
  }

  /* Menu on the top or the bottom: a row. */
  [data-side="top"] .nav,
  [data-side="bottom"] .nav {
    flex: 1;
    flex-direction: row;
    align-items: center;
    width: auto;
    height: 3.6rem;
    padding: 0 var(--sp-4);
  }
  [data-side="top"] .brand,
  [data-side="bottom"] .brand {
    padding: 0 1rem 0 0;
  }
  [data-side="top"] .items,
  [data-side="bottom"] .items {
    flex-direction: row;
  }
  [data-side="top"] .gap,
  [data-side="bottom"] .gap {
    width: 1px;
    height: auto;
    margin: 0.7rem 0.3rem;
  }
  /* A row has no room for the search label, its shortcut or the account name. */
  [data-side="top"] .palette .label,
  [data-side="top"] .palette kbd,
  [data-side="bottom"] .palette .label,
  [data-side="bottom"] .palette kbd {
    display: none;
  }
  [data-side="top"] .palette,
  [data-side="bottom"] .palette {
    padding: 0 0.6rem;
  }
  [data-side="top"] .nav,
  [data-side="bottom"] .nav {
    overflow: hidden;
  }
  [data-side="top"] .collapse,
  [data-side="top"] .favs,
  [data-side="bottom"] .collapse,
  [data-side="bottom"] .favs {
    display: none;
  }
  [data-side="top"] .dot,
  [data-side="bottom"] .dot {
    left: 1.6rem;
  }

  /* Hotbar: a row of square slots floating over the bottom of the page, like the game's own bar.
     The account sits apart on the left (the off-hand slot), search on the right. */
  .navslot[data-side="hotbar"] {
    position: absolute;
    left: 50%;
    bottom: 0.75rem;
    z-index: 30;
    transform: translateX(-50%);
  }
  [data-side="hotbar"] .nav {
    flex-direction: row;
    align-items: center;
    width: auto;
    --slot: calc(var(--nav-icon) + 1.45rem);
    height: auto;
    margin: 0;
    padding: 0.3rem;
    gap: 0.3rem;
    overflow: visible;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-bg) 82%, transparent);
    box-shadow: 0 4px 0 rgb(0 0 0 / 0.35);
  }
  [data-side="hotbar"] .brand,
  [data-side="hotbar"] .favs,
  [data-side="hotbar"] .palette .label,
  [data-side="hotbar"] .palette kbd,
  [data-side="hotbar"] .spacer,
  [data-side="hotbar"] .tools,
  [data-side="hotbar"] .account .label {
    display: none;
  }
  [data-side="hotbar"] .items {
    flex-direction: row;
    gap: 0.2rem;
  }
  [data-side="hotbar"] .item,
  [data-side="hotbar"] .account {
    width: var(--slot);
    height: var(--slot);
    margin: 0;
    padding: 0;
    justify-content: center;
    border-radius: 3px;
    background: color-mix(in srgb, var(--c-surface-2) 85%, transparent);
    box-shadow:
      inset 0 0 0 1px var(--c-border),
      inset 0 -3px 0 rgb(0 0 0 / 0.22);
    overflow: visible;
  }
  [data-side="hotbar"] .account {
    order: -1;
    margin-right: 0.45rem;
  }
  [data-side="hotbar"] .palette {
    margin-left: 0.45rem;
  }
  [data-side="hotbar"] .items .item::before {
    display: none;
  }
  [data-side="hotbar"] .items .item:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  /* The chosen slot: a raised accent block with a frame, a little bigger than the rest. */
  [data-side="hotbar"] .items .item[aria-current="page"] {
    z-index: 1;
    background: var(--c-accent);
    box-shadow:
      0 0 0 2px var(--c-text),
      inset 0 -4px 0 rgb(0 0 0 / 0.22),
      0 6px 16px color-mix(in srgb, var(--c-accent) 35%, transparent);
    transform: translateY(-3px);
    transition: transform var(--dur) var(--spring, var(--ease));
  }
  [data-side="hotbar"] .items .label {
    position: absolute;
    left: 50%;
    bottom: calc(100% + 0.7rem);
    display: none;
    padding: 0.3rem 0.6rem;
    transform: translateX(-50%);
    border-radius: 3px;
    background: var(--c-bg);
    box-shadow:
      inset 0 0 0 1px var(--c-border),
      0 3px 0 rgb(0 0 0 / 0.3);
    color: var(--c-text);
    font-family: var(--font-display);
    font-size: 0.72rem;
    font-weight: 600;
    letter-spacing: 0.02em;
    pointer-events: none;
  }
  /* The name of the chosen page shows above the bar, the hovered one instead while pointing. */
  [data-side="hotbar"] .items .item[aria-current="page"] .label,
  [data-side="hotbar"] .items .item:hover .label {
    display: block;
  }
  [data-side="hotbar"] .items:hover .item[aria-current="page"]:not(:hover) .label {
    display: none;
  }
  .num {
    position: absolute;
    right: 0.2rem;
    bottom: 0.1rem;
    font-family: var(--font-display);
    font-size: 0.56rem;
    font-weight: 700;
    color: var(--c-text-faint);
    font-variant-numeric: tabular-nums;
  }
  [aria-current="page"] > .num {
    color: var(--c-accent-text);
    opacity: 0.75;
  }
  /* With names: each slot shows its page's name under the icon, so the bar says what it holds. */
  [data-side="hotbar"] .labels .item,
  [data-side="hotbar"] .labels .account {
    flex-direction: column;
    gap: 0.15rem;
    width: auto;
    min-width: var(--slot);
    height: calc(var(--slot) + 0.8rem);
    padding: 0 0.45rem;
  }
  [data-side="hotbar"] .labels .items .label,
  [data-side="hotbar"] .labels .palette > span.label,
  [data-side="hotbar"] .labels .account .label {
    position: static;
    display: block;
    max-width: 5.5rem;
    padding: 0;
    transform: none;
    background: none;
    box-shadow: none;
    color: var(--c-text-muted);
    font-family: inherit;
    font-size: 0.62rem;
    font-weight: 600;
    letter-spacing: 0;
    line-height: 1.25;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  [data-side="hotbar"] .labels .items .item[aria-current="page"] .label {
    color: var(--c-accent-text);
  }
  [data-side="hotbar"] .labels .items .item:hover .label {
    color: var(--c-text);
  }
  [data-side="hotbar"] .labels .num {
    top: 0.15rem;
    bottom: auto;
    left: 0.25rem;
    right: auto;
  }
  /* No account yet: a figure in place of the empty face, so the slot reads as "sign in". */
  .nobody {
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    flex: none;
    border-radius: calc(var(--r-sm) * 0.8);
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
    color: var(--c-accent);
  }
  [data-side="hotbar"] .gap {
    width: 2px;
    margin: 0.5rem 0.15rem;
  }
  [data-side="hotbar"] .dot {
    left: auto;
    right: 0.2rem;
    top: 0.2rem;
  }

  /* ---------- The looks on the classic menu ("Menu layout" apart from the look) ----------
     The classic menu (side panel or slots) dressed in the chosen look, as the bar of tabs is. */
  :global(:root[data-look="neon"]) .nav {
    background: color-mix(in srgb, var(--c-bg) 88%, var(--c-surface));
    border-color: color-mix(in srgb, var(--c-accent) 30%, transparent);
    box-shadow: 0 0 24px color-mix(in srgb, var(--c-accent) 14%, transparent);
  }
  :global(:root[data-look="neon"]) .items .item[aria-current="page"]::before,
  :global(:root[data-look="neon"]) .slider::before {
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
    box-shadow:
      0 0 0 1px color-mix(in srgb, var(--c-accent) 55%, transparent),
      0 0 16px color-mix(in srgb, var(--c-accent) 40%, transparent);
  }
  :global(:root[data-look="neon"]) .items .item[aria-current="page"] :global(.icon) {
    color: var(--c-accent);
    filter: drop-shadow(0 0 5px color-mix(in srgb, var(--c-accent) 70%, transparent));
  }
  :global(:root[data-look="neon"]) .items .item:hover {
    color: var(--c-accent);
  }
  :global(:root[data-look="neon"]) .logo {
    filter: drop-shadow(0 0 6px color-mix(in srgb, var(--c-accent) 70%, transparent));
  }
  :global(:root[data-look="neon"]) [data-side="hotbar"] .item,
  :global(:root[data-look="neon"]) [data-side="hotbar"] .account {
    background: transparent;
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 28%, transparent);
  }
  :global(:root[data-look="neon"]) [data-side="hotbar"] .items .item[aria-current="page"] {
    background: color-mix(in srgb, var(--c-accent) 18%, transparent);
    box-shadow:
      0 0 0 1px var(--c-accent),
      0 0 18px color-mix(in srgb, var(--c-accent) 45%, transparent);
  }
  :global(:root[data-look="neon"]) [data-side="hotbar"] .items .item[aria-current="page"] :global(.icon) {
    color: var(--c-accent);
  }

  :global(:root[data-look="neon"]) [data-side="hotbar"] .labels .items .item[aria-current="page"] .label,
  :global(:root[data-look="neon"]) [aria-current="page"] > .num {
    color: var(--c-accent);
  }

  :global(:root[data-look="glass"]) .nav {
    background:
      linear-gradient(155deg, rgb(255 255 255 / 0.12), rgb(255 255 255 / 0.02) 50%),
      color-mix(in srgb, var(--c-surface) 40%, transparent);
    border-color: rgb(255 255 255 / 0.14);
    box-shadow:
      inset 0 1px 0 rgb(255 255 255 / 0.14),
      0 12px 32px rgb(0 0 0 / 0.28);
  }
  :global(:root[data-look="glass"]) [data-side="hotbar"] .item,
  :global(:root[data-look="glass"]) [data-side="hotbar"] .account {
    background: linear-gradient(180deg, rgb(255 255 255 / 0.1), rgb(255 255 255 / 0.03));
    box-shadow: inset 0 0 0 1px rgb(255 255 255 / 0.12);
  }

  :global(:root[data-look="clean"]) .nav {
    background: color-mix(in srgb, var(--c-text) 4%, var(--c-bg));
    border-color: transparent;
    box-shadow: none;
  }
  :global(:root[data-look="clean"]) [data-side="hotbar"] .item,
  :global(:root[data-look="clean"]) [data-side="hotbar"] .account {
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
    box-shadow: none;
  }

  :global(:root[data-look="float"]) .nav {
    background: var(--c-surface);
    border-color: transparent;
    box-shadow: var(--shadow-lg);
  }
  :global(:root[data-look="float"]) [data-side="hotbar"] .item,
  :global(:root[data-look="float"]) [data-side="hotbar"] .account {
    background: var(--c-surface-2);
    box-shadow: 0 2px 6px rgb(0 0 0 / calc(var(--shadow-a) * 0.8));
  }
</style>
