<script lang="ts">
  // The chosen place as a lit screen standing at an angle: a preview of the world to go back to. The
  // player stands in front of it and is bigger than it, so they seem to step out of the picture. It
  // fills the box it is put in.
  import FadePicture from "../../components/FadePicture.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { painting } from "../../stores/painting.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { drift } from "../../drift";

  let {
    src,
    side,
    onshown,
  }: {
    src: string | undefined;
    /** The side of the window it stands on; it is turned towards the other one, to the text. */
    side: "left" | "right";
    /** Whether a picture is on screen (it exists and could be read). */
    onshown: (shown: boolean) => void;
  } = $props();

  let shown = $state(false);
  /** The world moves behind the frame, against the mouse, like behind a window. Also in the lite
   *  mode; not where there is no graphics card to do it. */
  const drifts = $derived(themes.moves && layout.bgParallax && !painting.slow);
</script>

<div class="frame {side}" class:shown aria-hidden="true">
  <div class="picture" class:drifts {@attach drift({ on: drifts, by: "2%" })}>
    <FadePicture {src} onshown={(on) => ((shown = on), onshown(on))} />
  </div>
</div>

<style>
  .frame {
    --turn: -13deg;
    position: absolute;
    inset: 0;
    overflow: hidden;
    border: 3px solid color-mix(in srgb, var(--c-accent) 80%, var(--c-bg));
    border-radius: var(--r-lg);
    background: var(--c-surface);
    box-shadow:
      0 0 3.5rem color-mix(in srgb, var(--c-accent) 38%, transparent),
      0 2rem 4rem rgb(0 0 0 / var(--shadow-a));
    opacity: 0;
    transform: perspective(70vw) rotateY(var(--turn)) rotateX(2deg);
    pointer-events: none;
  }
  .left {
    --turn: 13deg;
  }
  .shown {
    opacity: 1;
  }
  .picture {
    position: absolute;
    inset: 0;
  }
  /* Bigger than the frame by the drift, so no edge ever shows. */
  .drifts {
    inset: -2.2%;
    will-change: transform;
  }
</style>
