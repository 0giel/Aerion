<script lang="ts">
  // A name in the biggest letters that fit its place, in one line or two, never broken inside a word.
  // The posters of the Skins page and of an instance have it.
  import { onMount } from "svelte";
  import { nameSize } from "../nameSize";
  import { remPx } from "../rem";

  let {
    name,
    width,
    height,
    level = 2,
    least = 1.7,
  }: {
    name: string;
    /** The room for it, in pixels: the letters are a share of the height. */
    width: number;
    height: number;
    /** Which heading of the page it is. */
    level?: 1 | 2;
    /** The smallest letters, in `rem`. */
    least?: number;
  } = $props();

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
    return nameSize(name, width * 0.97, height, least * remPx(), measure);
  });
</script>

<svelte:element
  this={`h${level}`}
  class="big-name"
  bind:this={heading}
  title={name}
  style:letter-spacing="{-CLOSER}em"
  style:font-size="{letters}px">{name}</svelte:element
>

<style>
  .big-name {
    display: -webkit-box;
    margin: 0;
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
</style>
