<script lang="ts">
  // A see-through panel cut off at a slant, with stripes in the accent colour along the cut. It lies
  // over a picture, in the box it is put in, and text stands on it. The box says where the cut meets
  // its upper edge (`--slant-top`) and how far it leans on the way down (`--slant-lean`).
  let { side = "left" }: { /** Where the panel is. */ side?: "left" | "right" } = $props();
</script>

<span class="slant {side} panel" aria-hidden="true"></span>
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
