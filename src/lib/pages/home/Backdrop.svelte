<script lang="ts">
  // The picture of the chosen place over the whole window, under the menu and the page. Where the
  // text stands it melts into the theme's own background, which every page of the launcher has.
  import FadePicture from "../../components/FadePicture.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { painting } from "../../stores/painting.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { drift } from "../../drift";

  let {
    src,
    onshown,
  }: {
    src: string | undefined;
    /** Whether a picture is on screen (it exists and could be read). */
    onshown?: (shown: boolean) => void;
  } = $props();

  let shown = $state(false);
  /** The picture drifts against the mouse, behind the text. Also in the lite mode; not where there
   *  is no graphics card to do it. */
  const drifts = $derived(themes.moves && layout.bgParallax && !painting.slow);
  /** The side whose menu has only the picture under it. */
  const bare = $derived((["top", "right"] as const).find((side) => side === layout.side));
</script>

<div class="backdrop" aria-hidden="true">
  <div class="melting">
    <div class="picture" class:drifts {@attach drift({ on: drifts, by: "1.4%" })}>
      <FadePicture {src} onshown={(on) => ((shown = on), onshown?.(on))} />
    </div>
    {#if shown}
      <span class="shade low"></span>
      <!-- A menu without a panel of its own has to read on the picture too. -->
      {#if bare}<span class="shade menu-{bare}"></span>{/if}
    {/if}
  </div>
</div>

<style>
  .backdrop {
    position: fixed;
    inset: 0;
    /* Over the launcher's own background, under the menu and the page. */
    z-index: -1;
    overflow: hidden;
    pointer-events: none;
  }
  .picture {
    position: absolute;
    inset: 0;
  }
  /* Bigger than the window by the drift, so no edge ever shows. */
  .drifts {
    inset: -1.5%;
    will-change: transform;
  }
  /* The mask is on a box that stands still, so the picture moves under it: a trace of the picture
     under the text, and all of it at the other side. */
  .melting {
    position: absolute;
    inset: 0;
    mask-image: linear-gradient(90deg, rgb(0 0 0 / 0.05) 15%, #000 95%);
  }
  /* In the theme's background colour, so its text colour reads on any picture. */
  .shade {
    position: absolute;
    inset: 0;
  }
  /* Under a menu at the bottom. */
  .low {
    background: linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 86%, transparent) 2%, transparent 36%);
  }
  .menu-top {
    background: linear-gradient(180deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 9rem);
  }
  .menu-right {
    background: linear-gradient(270deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 19rem);
  }
</style>
