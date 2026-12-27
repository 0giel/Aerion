<script lang="ts">
  import { themes } from "../theme/engine.svelte";
  import { commands, IS_WINDOWS, themeAssetUrl } from "../api";
  import { media } from "../stores/media.svelte";
  import Particles from "./Particles.svelte";
  import { ambient } from "../stores/ambient.svelte";
  import { layout } from "../stores/layout.svelte";
  import { painting } from "../stores/painting.svelte";
  import { drift } from "../drift";

  const bg = $derived(themes.active.background);
  const motion = $derived(themes.moves);
  // Animate only while someone is using the launcher and can see it (see stores/ambient).
  const animate = $derived(motion && ambient.active && !ambient.covered && !themes.lite && !painting.tooBig);
  const assetUrl = $derived(bg.asset ? themeAssetUrl(bg.asset) : null);

  // Linux and macOS play videos only from a local address the launcher opens on demand.
  $effect(() => {
    if (bg.type === "video" && !IS_WINDOWS && !media.base) {
      void commands
        .themeMediaBase()
        .then((b) => (media.base = b))
        .catch(() => {});
    }
  });

  // It answers the mouse, so it doesn't wait for `ambient.active`: stopping there would make it jump.
  const drifts = $derived(
    motion && layout.bgParallax && !ambient.covered && !themes.lite && !painting.tooBig,
  );

  let video: HTMLVideoElement | undefined = $state();
  // Don't decode video while nobody is looking (or when motion is off).
  $effect(() => {
    const v = video;
    if (!v) return;
    if (animate) void v.play().catch(() => {});
    else v.pause();
  });
</script>

<div class="background" aria-hidden="true">
  <div class="mover" class:on={drifts} {@attach drift({ on: drifts, by: "14px" })}>
    <div
      class="base"
      style:background-color={bg.color}
      style:background-image={bg.type === "gradient" && bg.gradient ? bg.gradient : undefined}
    ></div>
    {#if bg.type === "image" && assetUrl}
      <img
        class="media"
        src={assetUrl}
        alt=""
        style:filter={bg.blur && !themes.lite ? `blur(${bg.blur}px)` : undefined}
      />
    {:else if bg.type === "video" && assetUrl && (IS_WINDOWS || media.base)}
      <video
        bind:this={video}
        class="media"
        src={assetUrl}
        muted
        loop
        playsinline
        style:filter={bg.blur && !themes.lite ? `blur(${bg.blur}px)` : undefined}
      ></video>
    {/if}
    {#if bg.ribbons && !themes.lite}
      <svg class="ribbons" viewBox="0 0 400 1000" preserveAspectRatio="none">
        <defs>
          <linearGradient id="rib" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" stop-color="var(--c-text)" stop-opacity="0" />
            <stop offset="0.5" stop-color="var(--c-text)" stop-opacity="0.55" />
            <stop offset="1" stop-color="var(--c-text)" stop-opacity="0" />
          </linearGradient>
        </defs>
        <g class="r1"
          ><path
            d="M300 -50 C 200 200, 380 420, 260 640 S 300 900, 240 1080 L 300 1080 C 350 900, 330 760, 330 640 S 290 200, 360 -50 Z"
            fill="url(#rib)"
          /></g
        >
        <g class="r2"
          ><path
            d="M360 -50 C 280 180, 420 400, 320 620 S 370 880, 330 1080 L 380 1080 C 420 880, 390 740, 380 620 S 360 180, 410 -50 Z"
            fill="url(#rib)"
          /></g
        >
        <g class="r3"
          ><path
            d="M220 -50 C 150 260, 300 480, 200 700 S 250 920, 180 1080 L 215 1080 C 270 920, 240 780, 245 700 S 220 260, 260 -50 Z"
            fill="url(#rib)"
          /></g
        >
      </svg>
    {/if}
    {#if bg.particles !== "none" && !themes.lite}
      <Particles kind={bg.particles} {animate} />
    {/if}
  </div>
  <div class="dim" style:opacity={bg.dim}></div>
  <div class="vignette"></div>
</div>

<style>
  .background {
    position: fixed;
    inset: 0;
    z-index: 0;
    overflow: hidden;
    pointer-events: none;
  }
  /* Bigger than the window by the drift, so no edge ever shows. */
  .mover {
    position: absolute;
    inset: 0;
  }
  .mover.on {
    inset: -16px;
    will-change: transform;
  }
  .base,
  .media,
  .dim,
  .vignette {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
  }
  .base {
    background-size: cover;
  }
  .media {
    object-fit: cover;
    transform: scale(1.04);
  }
  .dim {
    background: #000;
  }
  .vignette {
    background: radial-gradient(
      120% 90% at 50% 40%,
      transparent 55%,
      rgb(0 0 0 / calc(var(--shadow-a) * 0.5)) 100%
    );
  }
  /* Static on purpose: a blurred, blended SVG repaints a third of the window per frame when
     WebKit has no GPU compositing (measured: ~45 % of a core). */
  .ribbons {
    position: absolute;
    right: -2%;
    top: 0;
    height: 100%;
    width: 42%;
    opacity: 0.11;
    filter: blur(14px);
    mix-blend-mode: screen;
  }
  :global([data-base="light"]) .ribbons {
    mix-blend-mode: multiply;
    opacity: 0.07;
  }
</style>
