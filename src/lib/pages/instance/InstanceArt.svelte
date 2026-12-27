<script lang="ts">
  // The picture of an instance: its floating island over a patch of sky, or the screenshot or
  // image the player chose. It fills the box it is put in; the box sets where the island stands
  // with `--island-top`, `--island-right` and `--glow-x`.
  import SkyIsland, { biomeFor, type Biome } from "../../components/SkyIsland.svelte";
  import { bannerUrl, type Instance } from "../../api";
  import { instanceHue } from "../../instanceIcons";
  import { enter } from "../../motion";

  let {
    inst,
    scale = 2.5,
    tinted = false,
    entering = false,
  }: {
    inst: Instance;
    /** The island's size (see SkyIsland). */
    scale?: number;
    /** The sky in the instance's own colour, so several beside each other differ. */
    tinted?: boolean;
    /** The island comes up from below, again for each other instance. */
    entering?: boolean;
  } = $props();

  const biome = $derived<Biome>((inst.island as Biome | null) ?? biomeFor(inst.name));
  // A screenshot deleted since it was chosen: back to the island.
  let broken = $state<string>();
  const picture = $derived.by(() => {
    const url = bannerUrl(inst.id, inst.banner);
    return url === broken ? undefined : url;
  });
</script>

<div class="art" class:tinted style:--h={instanceHue(inst.id)} aria-hidden="true">
  {#if picture}
    <img src={picture} alt="" loading="lazy" onerror={() => (broken = picture)} />
  {:else}
    <div class="island" {@attach entering && enter({ of: inst.id, y: 34 })}>
      <SkyIsland {scale} {biome} />
    </div>
  {/if}
</div>

<style>
  .art {
    --sky: var(--c-accent);
    position: absolute;
    inset: 0;
    overflow: hidden;
    border-radius: inherit;
    background:
      radial-gradient(
        closest-side at var(--glow-x, 72%) 50%,
        color-mix(in srgb, var(--sky) 30%, transparent),
        transparent
      ),
      linear-gradient(color-mix(in srgb, var(--sky) 16%, var(--c-surface-2)), var(--c-surface-2));
  }
  .tinted {
    --sky: color-mix(in oklab, hsl(var(--h) 70% 58%) 60%, var(--c-accent));
  }
  .island {
    position: absolute;
    top: var(--island-top, -1.1rem);
    right: var(--island-right, var(--sp-4));
  }
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
</style>
