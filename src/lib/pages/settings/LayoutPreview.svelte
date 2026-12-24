<script lang="ts">
  // A small drawing of the launcher window with the menu as it is set now: its layout, its place
  // and its look. It follows every change at once, so the choices beside it are easy to read.
  import { layout } from "../../stores/layout.svelte";
  import { t } from "../../i18n/index.svelte";

  const side = $derived(layout.side);
  const kind = $derived(layout.arrangement);
  const across = $derived(side === "top" || side === "bottom" || side === "hotbar");
  const icons = $derived(layout.mode !== "fixed" || kind === "bar");
</script>

<div
  class="prev"
  data-kind={kind}
  data-side={side}
  data-look={layout.look}
  class:across
  class:icons
  role="img"
  aria-label={t("settings.ui.previewLabel")}
>
  <div class="pv-nav">
    {#each [0, 1, 2, 3, 4] as n (n)}
      <span class="pv-it" class:on={n === 0}></span>
    {/each}
  </div>
  <div class="pv-page">
    <span class="pv-title"></span>
    <span class="pv-play"></span>
    <span class="pv-row"><span></span><span></span></span>
  </div>
</div>

<style>
  .prev {
    position: relative;
    display: flex;
    flex: none;
    width: 13rem;
    height: 8.2rem;
    gap: 0.35rem;
    padding: 0.4rem;
    overflow: hidden;
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    background: var(--c-bg);
  }
  .prev[data-side="right"] {
    flex-direction: row-reverse;
  }
  .prev[data-side="top"] {
    flex-direction: column;
  }
  .prev[data-side="bottom"] {
    flex-direction: column-reverse;
  }
  .prev[data-side="hotbar"] {
    flex-direction: column-reverse;
    align-items: center;
  }

  /* The menu itself. */
  .pv-nav {
    display: flex;
    flex-direction: column;
    flex: none;
    gap: 0.25rem;
    width: 3.2rem;
    padding: 0.3rem;
    border-radius: var(--r-sm);
    background: var(--c-surface);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .icons:not(.across) .pv-nav {
    width: 1.3rem;
    align-items: center;
  }
  .across .pv-nav {
    flex-direction: row;
    width: auto;
    height: 1.1rem;
    padding: 0.2rem 0.3rem;
    align-items: center;
  }
  [data-kind="bar"].across .pv-nav {
    justify-content: center;
  }
  [data-kind="classic"][data-side="hotbar"] .pv-nav {
    height: auto;
    padding: 0.18rem;
    gap: 0.15rem;
  }
  [data-kind="bar"][data-side="hotbar"] .pv-nav {
    border-radius: 1rem;
    padding: 0.2rem 0.5rem;
  }
  .pv-it {
    flex: none;
    width: 100%;
    height: 0.38rem;
    border-radius: 2px;
    background: var(--c-text-faint);
    opacity: 0.45;
  }
  .icons:not(.across) .pv-it {
    width: 0.5rem;
    height: 0.5rem;
  }
  .across .pv-it {
    width: 0.9rem;
    height: 0.32rem;
  }
  [data-kind="classic"][data-side="hotbar"] .pv-it {
    width: 0.7rem;
    height: 0.7rem;
    border-radius: 2px;
    background: var(--c-surface-2);
    box-shadow: inset 0 0 0 1px var(--c-border);
    opacity: 1;
  }
  .pv-it.on {
    background: var(--c-accent);
    opacity: 1;
  }
  /* The bar of tabs: the current page on a pill. */
  [data-kind="bar"] .pv-it.on {
    border-radius: 1rem;
  }

  /* The page beside it. */
  .pv-page {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.3rem;
    min-width: 0;
    padding: 0.3rem;
    align-self: stretch;
  }
  [data-side="hotbar"] .pv-page {
    width: 100%;
  }
  .pv-title {
    width: 45%;
    height: 0.45rem;
    border-radius: 2px;
    background: var(--c-text);
    opacity: 0.8;
  }
  .pv-play {
    width: 70%;
    height: 0.9rem;
    border-radius: var(--r-sm);
    background: var(--c-accent);
  }
  .pv-row {
    display: flex;
    gap: 0.25rem;
  }
  .pv-row span {
    width: 34%;
    height: 0.9rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }

  /* The looks, as the real menu wears them. */
  [data-look="clean"] .pv-nav {
    background: color-mix(in srgb, var(--c-text) 5%, transparent);
    box-shadow: none;
  }
  [data-look="glass"] .pv-nav {
    background:
      linear-gradient(155deg, rgb(255 255 255 / 0.16), rgb(255 255 255 / 0.03) 55%),
      color-mix(in srgb, var(--c-surface) 45%, transparent);
    box-shadow: inset 0 0 0 1px rgb(255 255 255 / 0.16);
  }
  [data-look="neon"] .pv-nav {
    background: color-mix(in srgb, var(--c-bg) 85%, var(--c-surface));
    box-shadow:
      inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 40%, transparent),
      0 0 10px color-mix(in srgb, var(--c-accent) 20%, transparent);
  }
  [data-look="neon"] .pv-it.on {
    background: color-mix(in srgb, var(--c-accent) 25%, transparent);
    box-shadow:
      0 0 0 1px var(--c-accent),
      0 0 6px var(--c-accent);
  }
  [data-look="float"] .pv-nav {
    margin: 0.15rem;
    border-radius: var(--r-md);
    box-shadow: 0 4px 10px rgb(0 0 0 / 0.35);
  }
</style>
