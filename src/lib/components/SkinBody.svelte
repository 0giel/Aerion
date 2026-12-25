<script lang="ts">
  // The whole player from the front, drawn flat from the skin texture: cheap enough for a library
  // full of skins, where a 3D model for each would not be.
  import { imgUrl } from "../api";
  import { frontParts, hatShown, isOldSkin } from "../skinTexture";

  let {
    skinUrl,
    slim = false,
    height = 128,
  }: { skinUrl: string | null | undefined; slim?: boolean; height?: number } = $props();
  let canvas: HTMLCanvasElement | undefined = $state();

  $effect(() => {
    const ctx = canvas?.getContext("2d");
    const url = imgUrl(skinUrl);
    const thin = slim;
    if (!ctx) return;
    let stale = false;
    ctx.clearRect(0, 0, 16, 32);
    if (!url) return;
    const img = new Image();
    img.onload = () => {
      if (stale) return;
      ctx.imageSmoothingEnabled = false;
      // Large skins are 128 or more pixels wide, laid out the same.
      const k = img.naturalWidth / 64;
      for (const { from, size, to, flip } of frontParts(thin, isOldSkin(img), hatShown(img))) {
        ctx.save();
        ctx.translate(to[0] + (flip ? size[0] : 0), to[1]);
        if (flip) ctx.scale(-1, 1);
        ctx.drawImage(img, from[0] * k, from[1] * k, size[0] * k, size[1] * k, 0, 0, size[0], size[1]);
        ctx.restore();
      }
    };
    img.src = url;
    return () => {
      stale = true;
    };
  });
</script>

<canvas bind:this={canvas} width="16" height="32" style:height="{height}px" aria-hidden="true"></canvas>

<style>
  canvas {
    display: block;
    aspect-ratio: 1 / 2;
    image-rendering: pixelated;
  }
</style>
