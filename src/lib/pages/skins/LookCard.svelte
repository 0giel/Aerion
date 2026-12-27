<script lang="ts">
  // An outfit or a skin as a small card in the colour of its clothes. A click chooses it, a double
  // one puts it on.
  import Figure from "../../components/Figure.svelte";
  import Icon from "../../components/Icon.svelte";
  import type { Outfit } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import CapeFront from "./CapeFront.svelte";
  import type { Tint } from "./look";

  let {
    name,
    skinUrl,
    slim,
    cape,
    tint,
    chosen,
    worn,
    onchoose,
    onwear,
  }: {
    name: string;
    skinUrl: string;
    slim: boolean;
    cape?: Outfit["cape"];
    tint: Tint;
    chosen: boolean;
    worn: boolean;
    onchoose: () => void;
    onwear: () => void;
  } = $props();
</script>

<button
  class="look-card"
  class:worn
  aria-pressed={chosen}
  title={name}
  style:--h={tint.h}
  style:--s="{tint.s}%"
  onclick={onchoose}
  ondblclick={onwear}
>
  <span class="figure"><Figure {skinUrl} {slim} still show={0.6} /></span>
  {#if cape}<span class="cape"><CapeFront url={cape.url} /></span>{/if}
  {#if worn}<span class="tick" title={t("skins.wornNow")}><Icon name="check" size={14} /></span>{/if}
  <span class="name truncate">{name}</span>
</button>

<style>
  .look-card {
    position: relative;
    width: 100%;
    height: 100%;
    padding: 0;
    overflow: hidden;
    border: 0;
    border-radius: var(--r-lg);
    background: linear-gradient(120deg, hsl(var(--h) var(--s) 36%), hsl(var(--h) var(--s) 17%));
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    /* White on a shade in every theme: it stands on the skin's colour, not on the page. */
    color: #fff;
    text-align: left;
    cursor: pointer;
  }
  .worn {
    box-shadow: 0 0 0 2px var(--c-success);
  }
  .look-card[aria-pressed="true"] {
    box-shadow: 0 0 0 3px var(--c-accent);
  }
  .figure {
    position: absolute;
    inset: 0.7rem auto 0 0.4rem;
    width: 62%;
    transition: transform var(--dur-slow) var(--ease);
    transform-origin: bottom;
  }
  .look-card:hover .figure {
    transform: scale(1.05);
  }
  .cape {
    position: absolute;
    top: 0.9rem;
    right: 1.1rem;
    width: 2.5rem;
    filter: drop-shadow(0 4px 8px rgb(0 0 0 / 0.45));
    transform: rotate(6deg);
  }
  .tick {
    position: absolute;
    top: 0.5rem;
    left: 0.5rem;
    display: grid;
    place-items: center;
    width: 1.6rem;
    height: 1.6rem;
    border-radius: 99px;
    background: rgb(0 0 0 / 0.7);
    color: #6ee7a0;
  }
  .name {
    position: absolute;
    inset: auto 0 0;
    padding: 1.8rem 0.85rem 0.65rem;
    background: linear-gradient(transparent, rgb(0 0 0 / 0.78) 75%);
    font-weight: 640;
  }
</style>
