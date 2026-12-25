<script lang="ts">
  // An instance's banner: its island, a screenshot or the player's own picture, with the button
  // that changes it. Used by the preview beside the list and by the instance page's side column;
  // each places it and says how tall it is.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import BannerPicker from "./BannerPicker.svelte";
  import InstanceArt from "./InstanceArt.svelte";
  import type { Instance } from "../../api";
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

  let picking = $state(false);
</script>

<div class="banner">
  <InstanceArt {inst} {scale} />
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
