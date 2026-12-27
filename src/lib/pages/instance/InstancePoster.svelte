<script lang="ts">
  // An instance like a poster: how its last world looked (or the picture the player chose), its name
  // in big letters and Play. It lies over the page's top, or stands at its side (`tall`).
  import Icon from "../../components/Icon.svelte";
  import BigName from "../../components/BigName.svelte";
  import MoreMenu, { type MenuItem } from "../../components/MoreMenu.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import BannerPicker from "./BannerPicker.svelte";
  import InstanceArt from "./InstanceArt.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";

  let {
    inst,
    tall,
    newer,
    more,
    onupgrade,
    onfolder,
  }: {
    inst: Instance;
    /** At the page's side, as high as the page. */
    tall: boolean;
    /** A newer Minecraft release than the instance's, if there is one. */
    newer: string | null;
    /** What is under "⋯". */
    more: MenuItem[];
    onupgrade: () => void;
    onfolder: () => void;
  } = $props();

  let picking = $state(false);
  let [width, height] = $state([0, 0]);

  /** The name's room: beside Play on a wide poster, a part of the height on a tall one. */
  const room = $derived(
    tall
      ? { width: width - 2.8 * remPx(), height: height * 0.36 }
      : { width: width * 0.66 - 1.8 * remPx(), height },
  );

  const picture = $derived(places.picture(inst, null));
  // A picture deleted since it was found: the island.
  let broken = $state<string>();

  const about = $derived(
    [
      instanceVersionLabel(inst),
      inst.group,
      inst.lastPlayed ? formatRelative(inst.lastPlayed) : t("home.noPlayYet"),
      inst.playTimeSecs && t("home.playTime", { time: formatPlayTime(inst.playTimeSecs) }),
      inst.modpack && t("instances.modpack", { name: inst.modpack.name }),
    ]
      .filter(Boolean)
      .join(" · "),
  );
  const favorite = $derived(t(inst.favorite ? "instances.unfavorite" : "instances.favorite"));
</script>

{#snippet tool(icon: string, text: string, run: () => void)}
  <button class="icon-btn" title={text} aria-label={text} onclick={run}><Icon name={icon} size={18} /></button
  >
{/snippet}

<section class="poster" class:tall bind:clientWidth={width} bind:clientHeight={height} aria-label={inst.name}>
  {#if picture && picture !== broken}
    <img src={picture} alt="" decoding="async" onerror={() => (broken = picture)} />
  {:else}
    <InstanceArt {inst} scale={tall ? 2.6 : 2.2} tinted />
  {/if}
  <div class="shade"></div>
  <div class="tools back">{@render tool("arrowLeft", t("common.back"), () => router.back())}</div>
  <div class="tools">
    <button
      class="icon-btn"
      class:on={inst.favorite}
      title={favorite}
      aria-label={favorite}
      aria-pressed={inst.favorite}
      onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
    >
    {@render tool("folder", t("common.openFolder"), onfolder)}
    {@render tool("image", t("instance.banner.change"), () => (picking = true))}
    <MoreMenu items={more} down />
  </div>
  <div class="foot">
    <div class="words" {@attach enter({ of: inst.id, x: -24, y: 0 })}>
      <BigName name={inst.name} {...room} level={1} />
      <div class="facts">
        <p class="about" title={about}>{about}</p>
        {#if newer}
          <button class="newer" onclick={onupgrade}
            ><Icon name="arrowUp" size={14} />{t("instance.upgrade.available", { version: newer })}</button
          >
        {/if}
      </div>
    </div>
    <PlayButton id={inst.id} />
  </div>
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .poster {
    --edge: clamp(0.9rem, 3.2vh, 1.8rem);
    --play-h: clamp(2.8rem, 6.4vh, 4.4rem);
    --play-fs: clamp(1.05rem, 2.2vh, 1.5rem);
    --island-top: 6%;
    --island-right: 24%;
    /* Its menu opens over what is under it. */
    position: relative;
    z-index: 3;
    flex: none;
    height: clamp(7.5rem, 27vh, 30rem);
    border-radius: var(--r-lg);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    /* White in every theme: it stands on a shaded picture, not on the page. */
    color: #fff;
  }
  .tall {
    --island-top: 14%;
    --island-right: 8%;
    height: auto;
  }
  img,
  .shade {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    border-radius: inherit;
  }
  img {
    object-fit: cover;
  }
  .shade {
    background:
      linear-gradient(90deg, rgb(0 0 0 / 0.6), transparent 70%),
      linear-gradient(transparent 25%, rgb(0 0 0 / 0.6));
  }
  .tall .shade {
    background: linear-gradient(rgb(0 0 0 / 0.3), transparent 22%, transparent 38%, rgb(0 0 0 / 0.85) 82%);
  }
  .tools {
    position: absolute;
    top: 0.8rem;
    right: 0.8rem;
    z-index: 2;
    display: flex;
    gap: 0.35rem;
  }
  .back {
    right: auto;
    left: 0.8rem;
  }
  /* The looks colour these buttons for the page; here they stand on a picture. */
  .tools.tools.tools :global(.icon-btn) {
    border-color: transparent;
    background: rgb(0 0 0 / 0.5);
    color: #fff;
  }
  .tools.tools.tools :global(.icon-btn:hover) {
    background: rgb(0 0 0 / 0.72);
  }
  .tools :global(.menu) {
    color: var(--c-text);
  }
  .tools.tools.tools .on {
    color: #ffc53d;
  }
  .on :global(svg) {
    fill: currentColor;
  }
  .foot {
    position: absolute;
    inset: auto var(--edge) var(--edge);
    display: flex;
    align-items: flex-end;
    justify-content: space-between;
    gap: var(--sp-4);
  }
  .foot > :global(.play) {
    min-width: clamp(9rem, 14%, 18rem);
  }
  .tall .foot {
    flex-direction: column;
    align-items: stretch;
  }
  .words {
    min-width: 0;
  }
  .facts {
    display: flex;
    align-items: baseline;
    gap: 0.2rem 0.9rem;
    margin-top: 0.3rem;
  }
  .tall .facts {
    flex-direction: column;
  }
  .about {
    display: -webkit-box;
    margin: 0;
    overflow: hidden;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 1;
    line-clamp: 1;
    color: rgb(255 255 255 / 0.86);
  }
  .tall .about {
    -webkit-line-clamp: 3;
    line-clamp: 3;
  }
  .newer {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    flex: none;
    padding: 0;
    border: 0;
    background: none;
    color: #6ee7a0;
    font: inherit;
    font-weight: 650;
    cursor: pointer;
  }
  .newer:hover {
    text-decoration: underline;
  }
  /* A low window: the rows need the height more, and the name stands beside the arrow. */
  @media (max-height: 680px) {
    .poster:not(.tall) {
      height: 7.6rem;
    }
    .poster:not(.tall) .foot {
      left: 4rem;
    }
  }
</style>
