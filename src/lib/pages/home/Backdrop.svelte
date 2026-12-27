<script lang="ts">
  // The picture of the chosen place over the whole window, under the menu and the page. Text stands
  // on a panel cut off at a slant, or on a side of the picture that is darkened.
  import FadePicture from "../../components/FadePicture.svelte";
  import Slant from "../../components/Slant.svelte";
  import { ambient } from "../../stores/ambient.svelte";
  import { layout } from "../../stores/layout.svelte";

  let {
    src,
    shade,
    onshown,
  }: {
    src: string | undefined;
    /** Where the text stands: on a slanted panel at the left or right, or on the darkened left. */
    shade: "cut-left" | "cut-right" | "side";
    /** Whether a picture is on screen (it exists and could be read). */
    onshown?: (shown: boolean) => void;
  } = $props();

  let shown = $state(false);
  // The launcher's own background is hidden under the picture: it doesn't have to move.
  $effect(() => {
    ambient.covered = shown;
    return () => (ambient.covered = false);
  });
  /** The side whose menu has only the picture under it. */
  const bare = $derived(
    (["top", "left", "right"] as const).find(
      (side) => side === layout.side && shade !== `cut-${side}` && !(shade === "side" && side === "left"),
    ),
  );
</script>

<div class="backdrop" class:shown aria-hidden="true">
  <FadePicture {src} onshown={(on) => ((shown = on), onshown?.(on))} />
  {#if shown}
    <span class="shade {shade}"></span>
    {#if shade !== "side"}
      <Slant side={shade === "cut-left" ? "left" : "right"} />
    {/if}
    <!-- A menu without a panel of its own has to read on the picture too. -->
    {#if bare}<span class="shade menu-{bare}"></span>{/if}
  {/if}
</div>

<style>
  .backdrop {
    --slant-top: 61%;
    --slant-lean: min(14%, 30vh);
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
  /* Under the cards and a menu at the bottom. */
  .shade:is(.cut-left, .cut-right) {
    background: linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 86%, transparent) 2%, transparent 36%);
  }
  /* A narrow window has no player: the text takes its whole width. */
  @media (max-width: 820px) {
    .backdrop {
      --slant-top: 104%;
    }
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
