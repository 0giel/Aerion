<script lang="ts">
  // The picture of the chosen place over the whole window, under the menu and the page. The next
  // one fades in once it is loaded, so the window never flashes empty. It stands still: a big
  // moving picture would repaint the whole window on computers that draw without a graphics card.
  import { untrack } from "svelte";
  import { fade } from "svelte/transition";
  import { layout } from "../../stores/layout.svelte";
  import { themes } from "../../theme/engine.svelte";

  let {
    src,
    shade,
    onshown,
  }: {
    src: string | undefined;
    /** What is darkened for the text: one side and the bottom, or the left half. */
    shade: "corner" | "right-corner" | "side";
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

{#if layers.length}
  <div class="backdrop" aria-hidden="true">
    {#each layers as url (url)}
      <img src={url} alt="" in:fade={{ duration: still ? 0 : FADE_MS }} />
    {/each}
    <span class="shade {shade}"></span>
    <!-- A menu without a panel of its own has to read on the picture too. -->
    {#if layout.side === "top" || layout.side === "right"}<span class="shade menu-{layout.side}"></span>{/if}
  </div>
{/if}

<style>
  .backdrop {
    position: fixed;
    inset: 0;
    /* Over the launcher's own background, under the menu and the page. */
    z-index: -1;
    overflow: hidden;
    background: var(--c-bg);
    pointer-events: none;
  }
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  /* In the theme's background colour, so its text colour reads on any picture. */
  .shade {
    position: absolute;
    inset: 0;
  }
  .corner,
  .right-corner {
    --from: 90deg;
    background:
      linear-gradient(
        var(--from),
        color-mix(in srgb, var(--c-bg) 84%, transparent),
        color-mix(in srgb, var(--c-bg) 34%, transparent) 50%,
        transparent 76%
      ),
      linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 94%, transparent) 5%, transparent 46%);
  }
  .right-corner {
    --from: 270deg;
  }
  .menu-top {
    background: linear-gradient(180deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 9rem);
  }
  .menu-right {
    background: linear-gradient(270deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 19rem);
  }
  .side {
    background:
      linear-gradient(
        90deg,
        color-mix(in srgb, var(--c-bg) 90%, transparent) 14%,
        color-mix(in srgb, var(--c-bg) 42%, transparent) 66%,
        color-mix(in srgb, var(--c-bg) 16%, transparent)
      ),
      linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 80%, transparent), transparent 22%);
  }
</style>
