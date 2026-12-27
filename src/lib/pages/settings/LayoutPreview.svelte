<script lang="ts">
  // A small drawing of the launcher's window as it is set now, on an instance's page: the menu (its
  // layout, place and look), the picture on top or at the side, the shape of cards and buttons. The
  // cards and the button are the real ones, so they wear whatever is chosen.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { followPlaces, places } from "../../stores/places.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { t } from "../../i18n/index.svelte";

  const side = $derived(layout.side);
  const kind = $derived(layout.arrangement);
  const across = $derived(side === "top" || side === "bottom" || side === "hotbar");
  followPlaces();
  const inst = $derived(app.lastInstance);
  const picture = $derived(inst ? places.picture(inst, null, true) : undefined);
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
  <div class="pv-page" class:beside={layout.choice("instanceLayout") === "side"}>
    <div class="pv-poster" style:background-image={picture ? `url("${picture}")` : undefined}>
      <strong class="truncate">{inst?.name ?? "Aerion"}</strong>
      <span class="btn primary pv-play"><Icon name="play" size={10} />{t("common.play")}</span>
    </div>
    <div class="pv-cards">
      {#each [0, 1, 2, 3, 4, 5] as n (n)}<span class="card"></span>{/each}
    </div>
  </div>
</div>

<style>
  .prev {
    position: relative;
    display: flex;
    flex: none;
    width: 100%;
    aspect-ratio: 13 / 9;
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
    gap: 0.35rem;
    min-width: 0;
    min-height: 0;
    align-self: stretch;
  }
  .pv-page.beside {
    flex-direction: row;
  }
  .pv-poster {
    display: flex;
    flex: 1.15;
    align-items: flex-end;
    justify-content: space-between;
    gap: 0.4rem;
    min-width: 0;
    padding: 0.45rem;
    border-radius: var(--r-md);
    background: linear-gradient(135deg, var(--c-accent), var(--c-surface-3)) center / cover;
    box-shadow: inset 0 -3rem 2rem -1.5rem rgb(0 0 0 / 0.65);
    color: #fff;
  }
  .beside .pv-poster {
    flex: 0 0 40%;
    flex-direction: column;
    align-items: flex-start;
    justify-content: flex-end;
  }
  .pv-poster strong {
    max-width: 100%;
    font-family: var(--font-display);
    font-size: 0.95rem;
    line-height: 1.2;
    letter-spacing: -0.03em;
  }
  .pv-poster .pv-play {
    flex: none;
    gap: 0.25rem;
    height: auto;
    min-height: 0;
    padding: 0.2rem 0.5rem;
    font-size: 0.66rem;
    pointer-events: none;
  }
  .pv-cards {
    display: grid;
    flex: 1;
    grid-template-columns: 1fr 1fr;
    gap: 0.3rem;
    min-width: 0;
  }
  .beside .pv-cards {
    grid-template-columns: 1fr;
  }
  .pv-cards .card {
    padding: 0;
    border-radius: var(--r-sm);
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
