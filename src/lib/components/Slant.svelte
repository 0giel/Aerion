<script lang="ts">
  // A slanted cut across a picture, with stripes in the accent colour along it, and a see-through
  // panel for text on one side of it. It fills the box it is put in. The box says where the cut meets
  // its upper edge (`--slant-top`) and how far it leans on the way down (`--slant-lean`).
  let {
    side = "left",
    panel = true,
  }: {
    /** Where the text is. */
    side?: "left" | "right";
    /** Without it only the stripes are drawn. */
    panel?: boolean;
  } = $props();
</script>

{#if panel}<span class="slant {side} panel" aria-hidden="true"></span>{/if}
<span class="slant {side} shine" aria-hidden="true"></span>
<span class="slant {side} stripe" aria-hidden="true"></span>

<style>
  /* A band runs from `--a` to `--b`, both measured from the cut. */
  .slant {
    --top: var(--slant-top, 61%);
    --lean: var(--slant-lean, 14%);
    position: absolute;
    inset: 0;
    pointer-events: none;
    clip-path: polygon(
      calc(var(--top) + var(--a)) 0,
      calc(var(--top) + var(--b)) 0,
      calc(var(--top) + var(--b) - var(--lean)) 100%,
      calc(var(--top) + var(--a) - var(--lean)) 100%
    );
  }
  .right {
    transform: scaleX(-1);
  }
  .panel {
    --a: -100%;
    --b: 0%;
    /* Dark where the small text stands, and thinner towards the cut: the picture shows through. */
    background: linear-gradient(
      90deg,
      color-mix(in srgb, var(--c-bg) 78%, transparent),
      color-mix(in srgb, var(--c-bg) 58%, transparent) 34%,
      color-mix(in srgb, color-mix(in srgb, var(--c-accent) 16%, var(--c-bg)) 25%, transparent) 61%
    );
  }
  .stripe {
    --a: 0%;
    --b: 0.7%;
    background: var(--c-accent);
  }
  .shine {
    --a: 1.5%;
    --b: 3.6%;
    background: color-mix(in srgb, var(--c-accent) 34%, transparent);
  }
</style>
