<script lang="ts">
  // The chosen instance's banner: its floating island, or the picture the player chose for it,
  // behind a slanted cut like on Start, with the icon and the name in front.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import Slant from "../../components/Slant.svelte";
  import { ISLAND } from "../../components/SkyIsland.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let { inst }: { inst: Instance } = $props();

  let picking = $state(false);
  let height = $state(0);
  // The island is a little taller than its banner, so its rock runs out of the picture.
  const scale = $derived(Math.max(2, Math.round(((height * 1.25) / ISLAND.height) * 4) / 4));
  const icon = $derived(Math.max(48, Math.round(height * 0.27)));
</script>

<div class="cover" bind:clientHeight={height} style:--slant-lean="{height * 0.3}px">
  <InstanceArt {inst} {scale} tinted />
  <Slant />
  <button
    class="icon-btn sm change"
    title={t("instance.banner.change")}
    aria-label={t("instance.banner.change")}
    onclick={() => (picking = true)}><Icon name="image" size={16} /></button
  >
  <div class="title">
    <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={icon} />
    <div class="names">
      <h2>{inst.name}</h2>
      <span class="muted">{instanceVersionLabel(inst)}{inst.group ? ` · ${inst.group}` : ""}</span>
    </div>
  </div>
</div>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .cover {
    position: relative;
    flex: none;
    /* A tall window has room for more of the island; a low one keeps its rows in sight. */
    height: clamp(9.5rem, calc(46vh - 9rem), 30rem);
    overflow: hidden;
    border-radius: var(--r-lg);
    --slant-top: 64%;
    --glow-x: 80%;
    --island-top: -8%;
    --island-right: 7%;
  }
  .change {
    position: absolute;
    top: var(--sp-2);
    right: var(--sp-2);
    z-index: 2;
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
  }
  .title {
    position: absolute;
    left: var(--sp-5);
    right: 42%;
    bottom: var(--sp-5);
    z-index: 1;
    display: flex;
    align-items: center;
    gap: var(--sp-4);
  }
  .names {
    min-width: 0;
  }
  h2 {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
    font-family: var(--font-display);
    font-size: clamp(1.4rem, 4.6vh, 4.2rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.15;
  }
  .muted {
    font-size: max(0.95rem, calc(var(--xl) * 0.84));
  }
</style>
