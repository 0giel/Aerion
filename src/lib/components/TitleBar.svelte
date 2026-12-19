<script lang="ts">
  // Aerion's own window title bar: drag to move, double click to maximize, and the three window
  // buttons. It sits over the background in the theme's colours; Settings can bring back the
  // system's bar instead.
  import { onMount } from "svelte";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import Logo from "./Logo.svelte";
  import { t } from "../i18n/index.svelte";

  const win = getCurrentWindow();
  let maximized = $state(false);

  onMount(() => {
    const check = () =>
      void win
        .isMaximized()
        .then((m) => (maximized = m))
        .catch(() => {});
    check();
    const stop = win.onResized(check);
    return () => void stop.then((f) => f());
  });

  function drag(e: MouseEvent) {
    // Only the bar itself, not its buttons; a double click maximizes.
    if (e.button !== 0 || (e.target as HTMLElement).closest("button")) return;
    if (e.detail === 2) void win.toggleMaximize().catch(() => {});
    else void win.startDragging().catch(() => {});
  }
</script>

<div class="titlebar" role="presentation" onmousedown={drag}>
  <span class="brand"><span class="glyph"><Logo /></span>Aerion</span>
  <div class="controls">
    <button
      type="button"
      title={t("titlebar.minimize")}
      aria-label={t("titlebar.minimize")}
      onclick={() => void win.minimize().catch(() => {})}
    >
      <svg viewBox="0 0 10 10" aria-hidden="true"><path d="M1 5h8" /></svg>
    </button>
    <button
      type="button"
      title={t(maximized ? "titlebar.restore" : "titlebar.maximize")}
      aria-label={t(maximized ? "titlebar.restore" : "titlebar.maximize")}
      onclick={() => void win.toggleMaximize().catch(() => {})}
    >
      {#if maximized}
        <svg viewBox="0 0 10 10" aria-hidden="true"
          ><path d="M3 3V1.5h5.5V7H7" /><rect x="1.5" y="3" width="5.5" height="5.5" rx="0.8" /></svg
        >
      {:else}
        <svg viewBox="0 0 10 10" aria-hidden="true"><rect x="1.5" y="1.5" width="7" height="7" rx="1" /></svg>
      {/if}
    </button>
    <button
      type="button"
      class="close"
      title={t("titlebar.close")}
      aria-label={t("titlebar.close")}
      onclick={() => void win.close().catch(() => {})}
    >
      <svg viewBox="0 0 10 10" aria-hidden="true"><path d="M1.5 1.5l7 7M8.5 1.5l-7 7" /></svg>
    </button>
  </div>
</div>

<style>
  .titlebar {
    position: fixed;
    inset: 0 0 auto 0;
    z-index: 400;
    height: var(--titlebar-h);
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-left: 0.8rem;
    user-select: none;
    -webkit-user-select: none;
    background: color-mix(in srgb, var(--c-bg, #141519) 55%, transparent);
    border-bottom: 1px solid color-mix(in srgb, var(--c-text) 6%, transparent);
    backdrop-filter: blur(10px);
  }
  .brand {
    display: flex;
    align-items: center;
    gap: 0.45rem;
    font-size: 0.75rem;
    font-weight: 600;
    letter-spacing: 0.02em;
    color: var(--c-text-muted);
    pointer-events: none;
  }
  .glyph {
    width: 14px;
    height: 14px;
    color: var(--c-accent);
  }
  .controls {
    display: flex;
    height: 100%;
  }
  button {
    width: 44px;
    height: 100%;
    display: grid;
    place-items: center;
    border: 0;
    background: transparent;
    color: var(--c-text-muted);
    cursor: default;
    transition:
      background 0.12s,
      color 0.12s;
  }
  button:hover {
    background: color-mix(in srgb, var(--c-text) 10%, transparent);
    color: var(--c-text);
  }
  button.close:hover {
    background: #e5484d;
    color: #fff;
  }
  button:focus-visible {
    outline: 2px solid var(--c-accent);
    outline-offset: -2px;
  }
  svg {
    width: 10px;
    height: 10px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.1;
    stroke-linecap: round;
    stroke-linejoin: round;
  }
</style>
