<script lang="ts">
  // The chosen outfit or skin like a poster: its name in big letters, the player and the cape, on
  // the colour of the clothes. What can be done with it (`children`) stands under the name.
  import { onMount, type Snippet } from "svelte";
  import Figure from "../../components/Figure.svelte";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";
  import CapeFront from "./CapeFront.svelte";
  import type { Tint } from "./look";
  import { nameSize } from "./nameSize";

  let {
    id,
    name,
    line,
    skinUrl,
    slim,
    capeUrl,
    tint,
    children,
    corner,
  }: {
    /** Something else is shown when this changes: it comes in anew. */
    id: string;
    name: string;
    line: string;
    skinUrl: string;
    slim: boolean;
    capeUrl: string | null;
    tint: Tint;
    children: Snippet;
    /** In the lower right corner, where there is room. */
    corner?: Snippet;
  } = $props();

  /** The name's part of the poster. */
  const WORDS = 0.52;
  /** Under so many rem there is no room for the cape and the corner beside the player. */
  const ROOMY = 62;
  let [width, height] = $state([0, 0]);
  /** The letters are drawn this much closer together (`letter-spacing`), in their size. */
  const CLOSER = 0.045;
  const pen = document.createElement("canvas").getContext("2d")!;
  let heading = $state<HTMLElement>();
  /** Counts the fonts that came after the first drawing: the name is measured again then. */
  let fonts = $state(0);
  onMount(() => void document.fonts.ready.then(() => fonts++));
  const letters = $derived.by(() => {
    void fonts;
    if (!heading) return 0;
    pen.font = `800 100px ${getComputedStyle(heading).fontFamily}`;
    const measure = (text: string) => pen.measureText(text).width / 100 - text.length * CLOSER;
    // A little less than there is, for what the measuring gets wrong.
    return nameSize(name, (width * WORDS - 3.2 * remPx()) * 0.97, height, 1.7 * remPx(), measure);
  });
  const roomy = $derived(width >= ROOMY * remPx());
</script>

<section
  bind:clientWidth={width}
  bind:clientHeight={height}
  style:--h={tint.h}
  style:--s="{tint.s}%"
  aria-label={name}
>
  <div class="player" {@attach enter({ of: id, x: 40, y: 0 })}>
    <Figure {skinUrl} {slim} {capeUrl} show={0.62} />
  </div>
  {#if capeUrl && roomy}
    <div class="cape" {@attach enter({ of: capeUrl, at: 2, y: -16 })}><CapeFront url={capeUrl} /></div>
  {/if}
  <div class="words">
    <h2
      bind:this={heading}
      style:letter-spacing="{-CLOSER}em"
      style:font-size="{letters}px"
      {@attach enter({ of: id, x: -30, y: 0 })}
    >
      {name}
    </h2>
    <p class="line" title={line}>{line}</p>
    <div class="actions">{@render children()}</div>
  </div>
  {#if corner && roomy}<div class="corner">{@render corner()}</div>{/if}
</section>

<style>
  section {
    position: relative;
    min-width: 0;
    min-height: 0;
    overflow: hidden;
    border-radius: var(--r-lg);
    background: linear-gradient(
      115deg,
      hsl(var(--h) var(--s) 20%),
      hsl(var(--h) var(--s) 37%) 62%,
      hsl(var(--h) var(--s) 22%)
    );
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    /* White in every theme: it stands on the skin's colour, not on the page. */
    color: #fff;
  }
  .player {
    position: absolute;
    inset: 5% auto 0 48%;
    width: 40%;
  }
  .cape {
    position: absolute;
    top: 9%;
    right: 7%;
    width: clamp(4rem, 7%, 9rem);
    filter: drop-shadow(0 14px 26px rgb(0 0 0 / 0.5));
  }
  .cape :global(canvas) {
    transform: rotate(6deg);
  }
  .words {
    position: absolute;
    inset: 0 auto 0 0;
    display: flex;
    flex-direction: column;
    width: 52%;
    padding: 0 0 clamp(1rem, 5%, 2rem) clamp(1.2rem, 3%, 2.8rem);
    pointer-events: none;
  }
  h2 {
    display: -webkit-box;
    margin: auto 0;
    overflow: hidden;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    color: inherit;
    font-family: var(--font-display);
    font-weight: 800;
    line-height: 1.12;
    overflow-wrap: anywhere;
  }
  .line::first-letter {
    text-transform: uppercase;
  }
  .line {
    margin: 0 0 var(--sp-3);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    color: rgb(255 255 255 / 0.86);
  }
  /* One row, over the player's arm when it has to be. */
  .actions {
    display: flex;
    white-space: nowrap;
    align-items: center;
    gap: var(--sp-2);
    pointer-events: auto;
  }
  /* The quieter buttons have the theme's colours elsewhere; here they stand on the skin's. */
  .actions.actions.actions :global(:is(.btn.beside, .more > summary)) {
    border-color: rgb(255 255 255 / 0.28);
    background: rgb(0 0 0 / 0.28);
    color: #fff;
  }
  .actions.actions.actions :global(:is(.btn.beside, .more > summary):hover) {
    background: rgb(0 0 0 / 0.45);
  }
  .corner {
    position: absolute;
    right: var(--sp-4);
    bottom: var(--sp-4);
    max-width: 40%;
  }
</style>
