<script lang="ts">
  // The front of a cape: 10×16 pixels at 1,1 of its picture.
  import { imgUrl } from "../../api";

  let { url }: { url: string } = $props();
  let canvas: HTMLCanvasElement | undefined = $state();

  $effect(() => {
    const ctx = canvas?.getContext("2d");
    const src = imgUrl(url);
    if (!ctx) return;
    let stale = false;
    ctx.clearRect(0, 0, 10, 16);
    if (!src) return;
    const img = new Image();
    img.onload = () => {
      if (stale) return;
      ctx.imageSmoothingEnabled = false;
      // Cape pictures are 64×32 or multiples of it.
      const k = img.naturalWidth / 64;
      ctx.drawImage(img, k, k, 10 * k, 16 * k, 0, 0, 10, 16);
    };
    img.src = src;
    return () => (stale = true);
  });
</script>

<canvas bind:this={canvas} width="10" height="16" aria-hidden="true"></canvas>

<style>
  canvas {
    display: block;
    width: 100%;
    aspect-ratio: 10 / 16;
    border-radius: 6%;
    image-rendering: pixelated;
  }
</style>
