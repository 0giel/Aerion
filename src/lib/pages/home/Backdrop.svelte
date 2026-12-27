<script lang="ts">
  // The picture of the chosen place over the whole window, under the menu and the page, darkened
  // where text stands on it.
  import FadePicture from "../../components/FadePicture.svelte";
  import { ambient } from "../../stores/ambient.svelte";
  import { layout } from "../../stores/layout.svelte";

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

  let shown = $state(false);
  // The launcher's own background is hidden under the picture: it doesn't have to move.
  $effect(() => {
    ambient.covered = shown;
    return () => (ambient.covered = false);
  });
  /** The side whose menu the text's shade doesn't reach. */
  const bare = $derived(
    (["top", "right", "left"] as const).find(
      (side) => side === layout.side && (side !== "left" || shade === "right-corner"),
    ),
  );
</script>

<div class="backdrop" class:shown aria-hidden="true">
  <FadePicture {src} onshown={(on) => ((shown = on), onshown?.(on))} />
  {#if shown}
    <span class="shade {shade}"></span>
    <!-- A menu without a panel of its own has to read on the picture too. -->
    {#if bare}<span class="shade menu-{bare}"></span>{/if}
  {/if}
</div>

<style>
  .backdrop {
    position: fixed;
    inset: 0;
    /* Over the launcher's own background, under the menu and the page. */
    z-index: -1;
    overflow: hidden;
    pointer-events: none;
  }
  .shown {
    background: var(--c-bg);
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
      linear-gradient(var(--from), color-mix(in srgb, var(--c-bg) 70%, transparent), transparent 62%),
      linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 92%, transparent) 4%, transparent 52%);
  }
  .right-corner {
    --from: 270deg;
  }
  .menu-top {
    background: linear-gradient(180deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 9rem);
  }
  .menu-left {
    background: linear-gradient(90deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 19rem);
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
