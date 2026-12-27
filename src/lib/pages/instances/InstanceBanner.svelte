<script lang="ts">
  // The chosen instance's banner: its floating island, or the picture the player chose for it,
  // behind a slanted cut like on Start, with the icon, the name and a few numbers in front.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import Slant from "../../components/Slant.svelte";
  import { ISLAND } from "../../components/SkyIsland.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { enter } from "../../motion";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  let {
    inst,
    mods,
  }: {
    inst: Instance;
    /** How many mods are switched on; undefined while they are being counted. */
    mods: number | undefined;
  } = $props();

  let picking = $state(false);
  let width = $state(0);
  let height = $state(0);
  // The island is a little taller than its banner, so its rock runs out of the picture; in a narrow
  // one it is as wide as the room behind the cut.
  const scale = $derived(
    Math.max(2, Math.round(Math.min((height * 1.25) / ISLAND.height, (width * 0.28) / ISLAND.width) * 4) / 4),
  );
  const icon = $derived(Math.max(48, Math.round(height * 0.27)));

  const numbers = $derived([
    [t("instances.lastPlayed"), inst.lastPlayed && formatRelative(inst.lastPlayed)],
    [t("instances.playTime"), inst.playTimeSecs && formatPlayTime(inst.playTimeSecs)],
    [t("nav.mods"), mods],
  ]);
</script>

<div class="cover" bind:clientWidth={width} bind:clientHeight={height} style:--slant-lean="{height * 0.3}px">
  <InstanceArt {inst} {scale} tinted entering />
  <Slant />
  <button
    class="icon-btn sm change"
    title={t("instance.banner.change")}
    aria-label={t("instance.banner.change")}
    onclick={() => (picking = true)}><Icon name="image" size={16} /></button
  >
  <div class="title" {@attach enter({ of: inst.id, x: -18, y: 0 })}>
    <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={icon} />
    <div class="names">
      <h2>{inst.name}</h2>
      <p class="muted">{instanceVersionLabel(inst)}{inst.group ? ` · ${inst.group}` : ""}</p>
      <dl class="muted">
        {#each numbers as [what, value] (what)}
          {#if value}<div>
              <dt>{what}</dt>
              <dd>{value}</dd>
            </div>{/if}
        {/each}
      </dl>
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
    /* A tall window has room for more of the island; a low one keeps the cards in sight. */
    height: clamp(9.5rem, calc(46vh - 9rem), 30rem);
    overflow: hidden;
    border-radius: var(--r-lg);
    --slant-top: 64%;
    --glow-x: 80%;
    --island-top: -8%;
    --island-right: 7%;
  }
  /* The island floats up a little under the pointer. */
  .cover :global(.island) {
    transition: transform calc(var(--dur-slow) * 1.6) var(--ease);
  }
  .cover:hover :global(.island) {
    transform: translateY(-0.6rem);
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
    /* Up to where the cut meets the lower edge. */
    right: calc(100% - var(--slant-top) + var(--slant-lean));
    bottom: calc(var(--sp-5) + var(--banner-foot, 0px));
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
    font-size: clamp(1.4rem, 5.6vh, 5.4rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.15;
  }
  p,
  dl {
    margin: 0;
    font-size: max(0.95rem, calc(var(--xl) * 0.8));
  }
  dl {
    display: flex;
    flex-wrap: wrap;
    column-gap: 1.2em;
    margin-top: 0.15em;
  }
  dl > div {
    display: flex;
    gap: 0.35em;
    white-space: nowrap;
  }
  dd {
    margin: 0;
    font-weight: 650;
    color: var(--c-text);
  }
  /* The buttons stand on it too (see InstancePanel): higher, and the cut leaves them room. */
  @container (min-width: 66rem) {
    .cover {
      --slant-top: 70%;
      --island-right: 3%;
      height: clamp(14rem, calc(50vh - 4.5rem), 44rem);
    }
  }
  @container (min-width: 96rem) {
    .cover {
      --slant-top: 64%;
      --island-right: 7%;
    }
  }
</style>
