<script lang="ts">
  // A picture that fills the box it is put in. The next one fades in once it is loaded, so the box
  // never flashes empty. It stands still: a big moving picture would repaint the whole window on
  // computers that draw without a graphics card.
  import { untrack } from "svelte";
  import { fade } from "svelte/transition";
  import { themes } from "../theme/engine.svelte";

  let {
    src,
    onshown,
  }: {
    src: string | undefined;
    /** Whether a picture is on screen (it exists and could be read). */
    onshown?: (shown: boolean) => void;
  } = $props();

  const FADE_MS = 450;
  const still = $derived(!themes.active.motion.enabled || themes.reducedMotion || themes.lite);
  /** At most two: the picture before, and the one fading in over it. */
  let layers = $state.raw<string[]>([]);

  $effect(() => {
    const url = src;
    let stale = false;
    let timer: ReturnType<typeof setTimeout> | undefined;
    const show = (next: string[]) => {
      layers = next;
      onshown?.(next.length > 0);
    };
    untrack(() => {
      if (!url) return show([]);
      if (layers.at(-1) === url) return;
      const img = new Image();
      img.src = url;
      img
        .decode()
        .then(() => {
          if (stale) return;
          show([...layers.slice(-1), url]);
          timer = setTimeout(() => (layers = [url]), FADE_MS + 50);
        })
        .catch(() => !stale && show([]));
    });
    return () => {
      stale = true;
      if (!timer) return;
      clearTimeout(timer);
      layers = layers.slice(-1);
    };
  });
</script>

{#each layers as url (url)}
  <img src={url} alt="" in:fade={{ duration: still ? 0 : FADE_MS }} />
{/each}

<style>
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
</style>
