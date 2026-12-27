<script lang="ts">
  // The picture of the chosen place over the whole window, under the menu and the page. Where the
  // text stands it melts into the theme's own background, which every page of the launcher has.
  import FadePicture from "../../components/FadePicture.svelte";
  import Slant from "../../components/Slant.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { painting } from "../../stores/painting.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { drift } from "../../drift";

  let {
    src,
    shade,
    onshown,
  }: {
    src: string | undefined;
    /** Where the text stands: left or right of the slanted cut, or at the left without a cut. */
    shade: "cut-left" | "cut-right" | "side";
    /** Whether a picture is on screen (it exists and could be read). */
    onshown?: (shown: boolean) => void;
  } = $props();

  let shown = $state(false);
  /** The picture drifts against the mouse; the cut, the text and the player stand still in front
   *  of it. Also in the lite mode; not where there is no graphics card to do it. */
  const drifts = $derived(themes.moves && layout.bgParallax && !painting.slow);
  /** The side whose menu has only the picture under it. */
  const bare = $derived(
    (["top", "left", "right"] as const).find(
      (side) => side === layout.side && shade !== `cut-${side}` && !(shade === "side" && side === "left"),
    ),
  );
</script>

<div class="backdrop {shade}" aria-hidden="true">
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
  {#if shown && shade !== "side"}
    <Slant side={shade === "cut-left" ? "left" : "right"} panel={false} />
  {/if}
</div>

<style>
  .backdrop {
    --slant-top: 61vw;
    --slant-lean: min(14vw, 30vh);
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
  /* The mask is on a box that stands still, so the picture moves under it. How much of the picture
     is seen: a trace at the edge where the text starts, a third of it at the end of the text,
     and all of it from there on. */
  .melting {
    position: absolute;
    inset: 0;
    mask-image: linear-gradient(
      var(--way),
      rgb(0 0 0 / 0.05) 15%,
      rgb(0 0 0 / var(--most)) var(--cut),
      #000 var(--cut)
    );
  }
  /* The gradient runs across the slanted cut and ends exactly on it: the cut's angle, and how far
     from the window's middle it goes through half the height. */
  .cut-left,
  .cut-right {
    --most: 0.34;
    --tilt: atan2(var(--slant-lean), 100vh);
    --cut: calc(50% + (var(--slant-top) - 50vw - var(--slant-lean) / 2) * cos(var(--tilt)));
  }
  .cut-left {
    --way: calc(90deg + var(--tilt));
  }
  .cut-right {
    --way: calc(270deg - var(--tilt));
  }
  .side {
    --way: 90deg;
    --most: 1;
    --cut: 95%;
  }
  /* In the theme's background colour, so its text colour reads on any picture. */
  .shade {
    position: absolute;
    inset: 0;
  }
  /* Under the cards and a menu at the bottom. */
  .low {
    background: linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 86%, transparent) 2%, transparent 36%);
  }
  /* A narrow window has no player: the text takes its whole width. */
  @media (max-width: 820px) {
    .backdrop {
      --slant-top: 104vw;
    }
  }
  .menu-top {
    background: linear-gradient(180deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 9rem);
  }
  .menu-left {
    background: linear-gradient(90deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 19rem);
  }
  .menu-right {
    background: linear-gradient(270deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 19rem);
  }
</style>
