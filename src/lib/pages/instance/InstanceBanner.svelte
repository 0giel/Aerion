<script lang="ts">
  // An instance's banner: its island, a screenshot or the player's own picture, with the button
  // that changes it. Used by the preview beside the list and by the instance page's side column;
  // each places it and says how tall it is.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import SkyIsland, { biomeFor, type Biome } from "../../components/SkyIsland.svelte";
  import BannerPicker from "./BannerPicker.svelte";
  import { bannerUrl, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let {
    inst,
    scale = 2.5,
    corner = "left",
    children,
  }: {
    inst: Instance;
    /** The island's size (see SkyIsland). */
    scale?: number;
    /** Where the "change" button sits. */
    corner?: "left" | "right";
    /** Anything laid over the picture. */
    children?: Snippet;
  } = $props();

  const biome = $derived<Biome>((inst.island as Biome | null) ?? biomeFor(inst.name));
  let picking = $state(false);
  // A screenshot deleted since it was chosen: back to the island.
  let broken = $state<string>();
  const picture = $derived.by(() => {
    const url = bannerUrl(inst.id, inst.banner);
    return url === broken ? undefined : url;
  });
</script>

<div class="banner" class:picture={!!picture}>
  {#if picture}
    <img class="art" src={picture} alt="" onerror={() => (broken = picture)} />
  {:else}
    <div class="island" aria-hidden="true"><SkyIsland {scale} {biome} /></div>
  {/if}
  <button
    class="icon-btn sm change {corner}"
    title={t("instance.banner.change")}
    aria-label={t("instance.banner.change")}
    onclick={() => (picking = true)}><Icon name="image" size={16} /></button
  >
  {@render children?.()}
</div>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  /* A patch of the home screen's sky. The height is the parent's `--banner-h`. */
  .banner {
    position: relative;
    height: var(--banner-h, 14rem);
    overflow: hidden;
    border-radius: var(--r-md);
    background:
      radial-gradient(
        closest-side at var(--glow-x, 72%) 50%,
        color-mix(in srgb, var(--c-accent) 30%, transparent),
        transparent
      ),
      linear-gradient(color-mix(in srgb, var(--c-accent) 16%, var(--c-surface-2)), var(--c-surface-2));
  }
  .island {
    position: absolute;
    top: var(--island-top, -1.1rem);
    right: var(--island-right, var(--sp-4));
  }
  .art {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .change {
    position: absolute;
    top: var(--sp-2);
    z-index: 2;
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
  }
  .change.left {
    left: var(--sp-2);
  }
  .change.right {
    right: var(--sp-2);
  }
</style>
