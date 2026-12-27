<script lang="ts">
  // The default instance icon is the plain cube (the logo before its wings), which reads better
  // at small sizes than the full mark.
  import cube from "../../assets/cube.svg?raw";
  import { instanceIconUrl, textureUrl, type LoaderKind } from "../api";
  import { iconTexture, instanceHue } from "../instanceIcons";

  let {
    name,
    loader = "vanilla",
    size = 48,
    icon = null,
    id = "",
  }: {
    name: string;
    loader?: LoaderKind;
    size?: number;
    /** `mc:<texture>`, `file:<name>` (needs `id`) or nothing for the launcher logo. */
    icon?: string | null;
    id?: string;
  } = $props();

  // A stable hue per instance, tinted towards the theme accent. From its id: two instances may
  // have the same name, and one keeps its colour when it is renamed.
  const hue = $derived(instanceHue(id || name));
  const file = $derived(id ? instanceIconUrl(id, icon) : undefined);
  const texture = $derived(iconTexture(icon));
  // A missing image (no client jar yet, offline) falls back to the logo.
  let broken = $state(false);
  $effect(() => {
    void [file, texture];
    broken = false;
  });
</script>

<div class="icon" style:width="{size}px" style:height="{size}px" style:--h={hue} data-loader={loader}>
  {#if file && !broken}
    <img src={file} alt="" onerror={() => (broken = true)} />
  {:else if texture && !broken}
    <img class="texture" src={textureUrl(texture)} alt="" onerror={() => (broken = true)} />
  {:else}
    <!-- eslint-disable-next-line svelte/no-at-html-tags -- static SVG bundled with the app, not user input -->
    <span class="glyph">{@html cube}</span>
  {/if}
</div>

<style>
  .icon {
    flex: none;
    position: relative;
    display: grid;
    place-items: center;
    border-radius: calc(var(--r-md) * 1.1);
    background: linear-gradient(
      150deg,
      color-mix(in oklab, hsl(var(--h) 70% 60%) 55%, var(--c-accent)),
      color-mix(in oklab, hsl(calc(var(--h) + 40) 60% 32%) 70%, var(--c-bg))
    );
    color: #fff;
    box-shadow: inset 0 1px 0 rgb(255 255 255 / 0.18);
    overflow: hidden;
  }
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  img.texture {
    width: 68%;
    height: 68%;
    object-fit: contain;
    /* Older WebKit ignores `pixelated` and keeps the first, crisp fallback. */
    image-rendering: -webkit-optimize-contrast;
    image-rendering: pixelated;
    filter: drop-shadow(0 2px 2px rgb(0 0 0 / 0.35));
  }
  .glyph {
    width: 58%;
    height: 58%;
    display: grid;
    filter: drop-shadow(0 2px 3px rgb(0 0 0 / 0.25));
  }
  .glyph :global(svg) {
    width: 100%;
    height: 100%;
  }
</style>
