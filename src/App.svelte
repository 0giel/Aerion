<script lang="ts">
  import { untrack } from "svelte";
  import { onMount, type Component } from "svelte";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import { getCurrentWebview } from "@tauri-apps/api/webview";
  import Background from "./lib/components/Background.svelte";
  import TitleBar from "./lib/components/TitleBar.svelte";
  import StatusBar from "./lib/components/StatusBar.svelte";
  import Rescue from "./lib/components/Rescue.svelte";
  import { startUiZoom } from "./lib/uiZoom";
  import Nav from "./lib/components/Nav.svelte";
  import NavClean from "./lib/components/NavClean.svelte";
  import TaskPanel from "./lib/components/TaskPanel.svelte";
  import Toasts from "./lib/components/Toasts.svelte";
  import Dialogs from "./lib/components/Dialogs.svelte";
  import AccountHelp from "./lib/components/AccountHelp.svelte";
  import UpdateBanner from "./lib/components/UpdateBanner.svelte";
  import CustomizeModal from "./lib/components/CustomizeModal.svelte";
  import WhatsNew from "./lib/components/WhatsNew.svelte";
  import Tour from "./lib/components/Tour.svelte";
  import { layout } from "./lib/stores/layout.svelte";
  import { dashboards } from "./lib/stores/dashboards.svelte";
  import CommandPalette from "./lib/components/CommandPalette.svelte";
  import Modal from "./lib/components/Modal.svelte";
  import Icon from "./lib/components/Icon.svelte";
  import Home from "./lib/pages/Home.svelte";
  import StageHome from "./lib/pages/home/StageHome.svelte";
  import { app } from "./lib/stores/app.svelte";
  import { router, type Page } from "./lib/stores/router.svelte";
  import { ui } from "./lib/stores/ui.svelte";
  import { toasts } from "./lib/stores/toasts.svelte";
  import { commands, errorMessage, events, IS_WINDOWS, themeAssetUrl } from "./lib/api";
  import { media } from "./lib/stores/media.svelte";
  import { gameFrames } from "./lib/gameVideo";
  import { t } from "./lib/i18n/index.svelte";
  import { note, startHeartbeat } from "./lib/watchdog";
  import { confirmPack } from "./lib/packCheck";
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { themes } from "./lib/theme/engine.svelte";
  import { initFx } from "./lib/fx";
  import { measureFrames, SLOW_MS } from "./lib/perfProbe";
  import { toGameTheme } from "./lib/theme/gameTheme";
  import { encodeTheme } from "./lib/theme/shareCode";
  import { addCodeTheme, readThemeCode, themeCodeErrorKey } from "./lib/theme/fromCode";

  // Everything except Home is code-split and loaded on first visit.
  const pages: Partial<Record<Page, () => Promise<{ default: Component<Record<string, never>> }>>> = {
    instances: () => import("./lib/pages/Instances.svelte"),
    instance: () => import("./lib/pages/InstanceDetail.svelte"),
    mods: () => import("./lib/pages/Mods.svelte"),
    accounts: () => import("./lib/pages/Accounts.svelte"),
    skins: () => import("./lib/pages/Skins.svelte"),
    stats: () => import("./lib/pages/Stats.svelte"),
    cloud: () => import("./lib/pages/Cloud.svelte"),
    screenshots: () => import("./lib/pages/Screenshots.svelte"),
    friends: () => import("./lib/pages/Friends.svelte"),
    performance: () => import("./lib/pages/Performance.svelte"),
    dashboard: () => import("./lib/pages/Dashboard.svelte"),
    hud: () => import("./lib/pages/HudEditor.svelte"),
    console: () => import("./lib/pages/Console.svelte"),
    settings: () => import("./lib/pages/Settings.svelte"),
    themeEditor: () => import("./lib/pages/ThemeEditor.svelte"),
    onboarding: () => import("./lib/pages/Onboarding.svelte"),
  };
  const newInstance = () => import("./lib/pages/NewInstanceModal.svelte");
  const updateAll = () => import("./lib/components/UpdateAllModal.svelte");

  let dragging = $state(false);

  // The interface's size: Settings, or growing with the window.
  const zoom = startUiZoom(() => layout.uiScale);
  $effect(() => {
    void layout.uiScale;
    zoom.update();
  });
  onMount(() => zoom.stop);

  // Room for Aerion's own title bar; none with the system's.
  $effect(() => {
    document.documentElement.style.setProperty("--titlebar-h", layout.systemTitleBar ? "0px" : "32px");
  });

  $effect(() => note(`page ${router.page}`));

  // The tray menu's texts follow the language; a changed instance list refreshes its names.
  $effect(() => {
    if (!app.ready) return;
    void app.instances;
    void commands
      .setTrayLabels({
        play: t("tray.play"),
        stop: t("tray.stop"),
        logs: t("tray.logs"),
        quit: t("tray.quit"),
      })
      .catch(() => {});
  });

  onMount(() => {
    const stopFx = initFx();
    // Tells the launcher the window is alive; a window that stopped answering was loaded again.
    const stopHeartbeat = startHeartbeat(() => {
      // Once the settings are in, so it speaks the player's language.
      const tell = () =>
        app.ready ? toasts.info(t("watchdog.recovered"), undefined, 10000) : setTimeout(tell, 300);
      tell();
    });
    // "Show logs" in the tray menu.
    const stopTray = events.trayOpenEvent.listen(({ payload: p }) =>
      router.go(p.page as Page, { id: p.instanceId }),
    );
    // A theme picked in the game's menu: switch to it here; the game gets it with the theme file.
    const stopRequests = events.gameThemeRequestEvent.listen((e) => {
      if (themes.find(e.payload)) void app.saveSettings({ theme: e.payload, themeFollowSystem: false });
    });
    // A theme code pasted in the game's menu (the player saw its name there and said yes).
    const stopCodes = events.gameThemeCodeEvent.listen(async (e) => {
      while (!app.ready) await new Promise((r) => setTimeout(r, 300));
      try {
        const name = await addCodeTheme(await readThemeCode(e.payload));
        toasts.success(t("settings.pastedThemeGame", { name }));
      } catch (err) {
        const key = themeCodeErrorKey(err);
        toasts.error(key ? t(key) : errorMessage(err));
      }
    });
    void (async () => {
      await app.init();
      void commands.frontendLog("info", `UI ready (${app.fatal ? `failed: ${app.fatal}` : "ok"})`);
      // The window is made with the system's bar (see `setup` in lib.rs): off before it shows.
      await getCurrentWindow()
        .setDecorations(layout.systemTitleBar)
        .catch(() => {});
      await getCurrentWindow()
        .show()
        .catch(() => {});
    })();
    const unlisten = getCurrentWebview().onDragDropEvent((e) => {
      const p = e.payload;
      if (p.type === "enter" || p.type === "over") dragging = true;
      else if (p.type === "leave") dragging = false;
      else if (p.type === "drop") {
        dragging = false;
        void handleDrop(p.paths);
      }
    });
    return () => {
      stopFx();
      void unlisten.then((f) => f());
      void stopRequests.then((f) => f());
      void stopCodes.then((f) => f());
      void stopTray.then((f) => f());
      stopHeartbeat();
    };
  });

  async function handleDrop(paths: string[]) {
    if (!paths.length || ui.dropHandler?.(paths)) return;
    for (const path of paths) {
      if (!/\.(mrpack|zip)$/i.test(path)) continue;
      try {
        if (!(await confirmPack(path))) continue;
        await commands.importPack(path);
      } catch (e) {
        toasts.error(errorMessage(e));
      }
    }
  }

  // Running games with the Aerion mod follow the launcher theme (they re-read the file).
  let gameThemeTimer: ReturnType<typeof setTimeout> | undefined;
  let gameThemeSent = "";
  // The user's own menu position beats the theme's; springy animations are a root switch for CSS.
  $effect(() => {
    const side = layout.navSide;
    themes.sideOverride = side === "theme" ? null : side;
    // "On" in Settings means on, even when the system (e.g. Windows) asks for no animations.
    themes.forceMotion = layout.effectsPref === "on";
    themes.apply();
    themes.lite = app.settings?.liteMode === true;
    document.documentElement.dataset.lite = themes.lite ? "on" : "off";
    document.documentElement.dataset.cards = layout.cardStyle;
    document.documentElement.dataset.layout = layout.newLayout ? "new" : "classic";
    document.documentElement.dataset.buttons = layout.buttonShape;
    // The menu look reaches the pages too: cards, buttons and fields (app.css, "Menu looks").
    document.documentElement.dataset.look = layout.look;
    document.documentElement.dataset.spring =
      layout.springy && themes.active.motion.enabled && !themes.reducedMotion ? "on" : "off";
  });

  // A video background reaches the game's menus as frames made from it (once per video).
  let videoFrames = $state<string | null>(null);
  $effect(() => {
    const b = themes.active.background;
    if (!app.ready || b.type !== "video" || !b.asset || !(IS_WINDOWS || media.base)) {
      videoFrames = null;
      return;
    }
    const asset = b.asset;
    void gameFrames(asset, themeAssetUrl(asset)).then((f) => {
      if (themes.active.background.asset === asset) videoFrames = f;
    });
  });

  // One-time changes to a saved menu (Statistics and Performance moved under the account button).
  $effect(() => {
    if (app.ready && app.settings) void untrack(() => layout.migrate());
  });

  // The theme in use as a share code, made off the main path (compression is async).
  let activeCode = $state.raw<{ id: string; code: string } | null>(null);
  $effect(() => {
    const active = themes.active;
    let stale = false;
    encodeTheme(active as unknown as Record<string, unknown>)
      .then((code) => {
        if (!stale) activeCode = { id: active.id, code };
      })
      .catch(() => {});
    return () => {
      stale = true;
    };
  });

  $effect(() => {
    if (!app.ready || !app.settings) return;
    const theme = {
      ...toGameTheme(themes.active, app.settings.gameUi, app.settings.liteMode, videoFrames, themes.all),
      // The game's "Copy code"; until it is made, none (the game then hides its code buttons).
      code: activeCode?.id === themes.active.id ? activeCode.code : null,
    };
    // Only a real change is written: a reload of the same theme mustn't keep postponing it.
    const json = JSON.stringify(theme);
    clearTimeout(gameThemeTimer);
    if (json === gameThemeSent) return;
    gameThemeTimer = setTimeout(() => {
      commands
        .setGameTheme(theme)
        .then(() => (gameThemeSent = json))
        .catch((e) => console.warn("game theme not saved", e));
    }, 300);
  });

  // Once per computer, a few seconds after the first start: if the effects run slowly here,
  // suggest lite mode. It used to run on every start, and its second of moving blur made the
  // first page switches after start-up stutter.
  let probed = false;
  $effect(() => {
    if (!app.ready || !app.settings || probed) return;
    if (app.settings.liteMode || app.settings.litePrompted) return;
    probed = true;
    let forced = false;
    try {
      // A test hook: localStorage "aerion.probe" = "slow" shows the suggestion at once.
      forced = localStorage.getItem("aerion.probe") === "slow";
      if (!forced && localStorage.getItem("aerion.probed") === "1") return;
    } catch {
      /* storage unavailable: test as before */
    }
    setTimeout(async () => {
      let slow = forced;
      if (!slow) {
        const ms = await measureFrames();
        if (ms === null) return;
        try {
          localStorage.setItem("aerion.probed", "1");
        } catch {
          /* storage unavailable */
        }
        slow = ms >= SLOW_MS;
      }
      if (!slow || !app.settings || app.settings.liteMode) return;
      await app.saveSettings({ litePrompted: true });
      toasts.info(
        t("lite.suggest"),
        { label: t("lite.enable"), run: () => void app.saveSettings({ liteMode: true }) },
        20000,
      );
    }, 6000);
  });

  // Ctrl+1…9 follow the sidebar as the user arranged it.
  const order = $derived(layout.nav.filter((i) => i.visible).map((i) => i.page));
  function onkeydown(e: KeyboardEvent) {
    const mod = e.ctrlKey || e.metaKey;
    if (!mod) return;
    if (e.key.toLowerCase() === "k") {
      ui.paletteOpen = !ui.paletteOpen;
      e.preventDefault();
    } else if (e.key.toLowerCase() === "f") {
      // The page's own search field (marked data-page-search), or the palette on pages without one.
      const field = document.querySelector<HTMLInputElement>("[data-page-search]");
      if (field && field.offsetParent !== null) {
        field.focus();
        field.select();
      } else ui.paletteOpen = true;
      e.preventDefault();
    } else if (e.key === "," && app.ready) {
      router.go("settings");
      e.preventDefault();
    } else if (e.key.toLowerCase() === "n" && app.ready) {
      ui.newInstanceOpen = true;
      e.preventDefault();
    } else if (/^[1-9]$/.test(e.key) && order[Number(e.key) - 1]) {
      router.go(order[Number(e.key) - 1]);
      e.preventDefault();
    }
  }
</script>

<svelte:window {onkeydown} />

<Background />
{#if !layout.systemTitleBar}
  <TitleBar />
{/if}

<div class="shell">
  {#if router.page !== "onboarding" && app.ready && !app.issues.length}
    {#if layout.arrangement === "bar"}
      <NavClean onpalette={() => (ui.paletteOpen = true)} />
    {:else}
      <Nav onpalette={() => (ui.paletteOpen = true)} />
    {/if}
  {/if}
  <main class="content" id="main">
    {#if app.ready && router.page !== "onboarding" && !app.issues.length}<StatusBar />{/if}
    {#if app.fatal}
      <div class="center fatal">
        <div class="card col" style="max-width: 32rem">
          <h2>{t("errors.title")}</h2>
          <p class="muted selectable">{app.fatal}</p>
          <div class="row wrap gap-2">
            <button class="btn primary" onclick={() => location.reload()}>{t("common.retry")}</button>
            <button class="btn ghost" onclick={() => commands.openFolder({ kind: "root" }).catch(() => {})}
              >{t("rescue.folder")}</button
            >
          </div>
        </div>
      </div>
    {:else if !app.ready}
      <div class="center splash"><span class="spinner" aria-label={t("common.loading")}></span></div>
    {:else if app.issues.length}
      <Rescue />
    {:else if router.page === "home" && layout.newLayout}
      <StageHome />
    {:else if router.page === "home" && !dashboards.homeActive}
      <Home />
    {:else if router.page === "home"}
      {#await pages.dashboard?.() then mod}
        {#if mod}<mod.default />{/if}
      {/await}
    {:else}
      {#key router.page + JSON.stringify(router.params)}
        {#await pages[router.page]?.() then mod}
          {#if mod}<mod.default />{/if}
        {/await}
      {/key}
    {/if}
  </main>
</div>

{#if app.ready}
  <TaskPanel />
  {#if ui.newInstanceOpen}
    {#await newInstance() then mod}
      <mod.default bind:open={ui.newInstanceOpen} />
    {/await}
  {/if}
  {#if ui.updateAllOpen}
    {#await updateAll() then mod}
      <mod.default bind:open={ui.updateAllOpen} />
    {/await}
  {/if}
  <CommandPalette bind:open={ui.paletteOpen} onnew={() => (ui.newInstanceOpen = true)} />
  {#if app.manualDownloads.length}
    <Modal
      open={true}
      title={t("instances.manualDownloads")}
      onclose={() => (app.manualDownloads = [])}
      width="40rem"
    >
      <div class="col gap-3">
        <p class="muted">{t("instances.manualDownloadsText")}</p>
        {#each app.manualDownloads as d (d.fileName)}
          <div class="row between card flat">
            <div class="col gap-1 grow">
              <strong class="truncate">{d.name}</strong>
              <span class="tiny faint mono truncate selectable">{d.fileName} → {d.folder}</span>
            </div>
            <button class="btn sm" onclick={() => openUrl(d.url)}
              ><Icon name="external" size={15} />CurseForge</button
            >
          </div>
        {/each}
      </div>
    </Modal>
  {/if}
{/if}
<Toasts />
<Dialogs />
<AccountHelp />
<UpdateBanner />
<CustomizeModal />
<WhatsNew />
<Tour />

{#if dragging}
  <div class="drop" aria-hidden="true">
    <div class="drop-inner"><Icon name="download" size={36} /><span>{t("common.dropHere")}</span></div>
  </div>
{/if}

<style>
  .shell {
    position: relative;
    z-index: 1;
    display: grid;
    grid-template-columns: auto 1fr;
    height: calc(100vh - var(--titlebar-h));
    margin-top: var(--titlebar-h);
  }
  :global([data-sidebar="right"]) .shell {
    grid-template-columns: 1fr auto;
  }
  /* A long side menu must not make the window's row taller than the window: the new home's
     dock would slide out below it. */
  :global([data-layout="new"]:is([data-sidebar="left"], [data-sidebar="right"])) .shell {
    grid-template-rows: minmax(0, 1fr);
  }
  :global([data-sidebar="top"]) .shell {
    grid-template-columns: 1fr;
    grid-template-rows: auto 1fr;
  }
  :global([data-sidebar="bottom"]) .shell {
    grid-template-columns: 1fr;
    grid-template-rows: 1fr auto;
  }
  :global([data-sidebar="hotbar"]) .shell {
    grid-template-columns: 1fr;
  }
  /* The bar floats over the bottom: pages scroll on under it (nothing is cut at a hard edge)
     and end with room for it; the home screen, which doesn't scroll, keeps the room outside. */
  :global([data-sidebar="hotbar"]) .content :global(.page) {
    padding-bottom: calc(var(--sp-6) + 4.6rem);
  }
  :global([data-sidebar="hotbar"]) .content:has(> :global(:is(.home, .stage-home))) {
    padding-bottom: 4.6rem;
  }
  /* The new home fills exactly what the status line above it leaves. */
  .content:has(> :global(.stage-home)) {
    display: flex;
    flex-direction: column;
  }
  .content {
    /* Always the last track, also when the navigation is hidden (onboarding, splash). */
    grid-column: -2;
    min-width: 0;
    min-height: 0;
    position: relative;
  }
  :global([data-sidebar="right"]) .content {
    grid-column: 1;
  }
  :global([data-sidebar="right"]) .shell > :global(.navslot) {
    grid-column: 2;
    grid-row: 1;
  }
  :global([data-sidebar="top"]) .content {
    grid-column: auto;
    grid-row: -2;
  }
  :global([data-sidebar="bottom"]) .content {
    grid-column: auto;
    grid-row: 1;
  }
  :global([data-sidebar="bottom"]) .shell > :global(.navslot) {
    grid-column: 1;
    grid-row: 2;
  }
  .splash,
  .fatal {
    height: 100%;
  }
  .spinner {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    border: 3px solid var(--c-accent-soft);
    border-top-color: var(--c-accent);
    animation: spin 0.8s linear infinite;
  }
  .drop {
    position: fixed;
    inset: 0;
    z-index: 300;
    display: grid;
    place-items: center;
    background: rgb(0 0 0 / 0.45);
    pointer-events: none;
  }
  .drop-inner {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.75rem;
    padding: 2.5rem 3.5rem;
    border: 2px dashed var(--c-accent);
    border-radius: var(--r-xl);
    background: var(--c-surface);
    font-size: 1.1rem;
    font-weight: 600;
  }
</style>
