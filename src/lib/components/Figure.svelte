<script lang="ts">
  // A player like on a game's cover: big, in front of the picture, cut off at the knees by the
  // window's edge. It fills the height of the box it is put in, which reaches that edge.
  import SkinViewer from "./SkinViewer.svelte";
  import { app } from "../stores/app.svelte";

  let {
    skinUrl,
    capeUrl,
    slim = false,
    still = false,
    show = 0.74,
  }: {
    skinUrl: string;
    capeUrl?: string | null;
    slim?: boolean;
    /** It only stands: no swaying, no looking at the cursor. */
    still?: boolean;
    /** The share of the figure that is seen, from the top. */
    show?: number;
  } = $props();

  const PITCH = -8;
  /** The model's drawing in units: its height, and the width the body and arms take of it. */
  const [TALL, WIDE] = [36, 18];
  /** No bigger than this many pixels a unit: each redraw of the figure costs by its size. */
  const BIGGEST = 30;
  let room = $state({ w: 0, h: 0 });
  const scale = $derived(
    Math.floor(Math.max(4, Math.min(BIGGEST, room.h / (TALL * show), room.w / WIDE)) * 10) / 10,
  );
</script>

<div class="stand" bind:clientWidth={room.w} bind:clientHeight={room.h}>
  {#if room.h}
    <div class="figure">
      <SkinViewer
        {skinUrl}
        {capeUrl}
        follow={!still && (app.settings?.followCursor ?? true)}
        {still}
        {slim}
        {scale}
        pitch={PITCH}
        ground={false}
        {show}
      />
    </div>
  {/if}
</div>

<style>
  .stand {
    position: relative;
    height: 100%;
  }
  .figure {
    position: absolute;
    bottom: 0;
    left: 50%;
    transform: translateX(-50%);
  }
</style>
