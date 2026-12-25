<script lang="ts">
  // The chosen instance on the "sky" instances page: its island over its own patch of sky, its
  // name, Play, and the places the player was last (one click starts the game right there).
  import Icon from "../../components/Icon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { ISLAND } from "../../components/SkyIsland.svelte";
  import { commands, errorMessage, instanceVersionLabel, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { lastPlaces, type Place } from "./places";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  let picking = $state(false);
  let height = $state(0);
  // The island is a little taller than the stage, so its rock runs out of the picture.
  const scale = $derived(Math.max(2, Math.round(((height * 1.22) / ISLAND.height) * 4) / 4));

  const running = $derived(!!app.running[inst.id]);
  let places = $state.raw<Place[]>([]);
  // Read again for another instance, and when its game ends (a new world may be there).
  $effect(() => {
    void running;
    let stale = false;
    places = [];
    void lastPlaces(inst.id, 3).then((p) => {
      if (!stale) places = p;
    });
    return () => {
      stale = true;
    };
  });

  const facts = $derived(
    [
      instanceVersionLabel(inst),
      inst.lastPlayed ? t("home.lastPlayed", { when: formatRelative(inst.lastPlayed) }) : t("home.noPlayYet"),
      inst.playTimeSecs ? formatPlayTime(inst.playTimeSecs) : "",
    ].filter(Boolean),
  );
</script>

<section class="stage" class:picture={!!inst.banner} aria-label={inst.name} bind:clientHeight={height}>
  <InstanceArt {inst} {scale} tinted />
  <div class="info">
    <h2>{inst.name}</h2>
    <p class="facts">
      {#each facts as f (f)}<span>{f}</span>{/each}
    </p>
    <div class="actions">
      <PlayButton id={inst.id} />
      <button class="btn" onclick={() => router.go("instance", { id: inst.id })}
        >{t("common.open")}<Icon name="arrowRight" size={16} /></button
      >
      <button
        class="icon-btn"
        class:on={inst.favorite}
        aria-pressed={inst.favorite}
        title={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        aria-label={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("common.openFolder")}
        aria-label={t("common.openFolder")}
        onclick={() =>
          commands.openFolder({ kind: "gameDir", id: inst.id }).catch((e) => toasts.error(errorMessage(e)))}
        ><Icon name="folder" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("instance.banner.change")}
        aria-label={t("instance.banner.change")}
        onclick={() => (picking = true)}><Icon name="image" size={18} /></button
      >
      <button
        class="icon-btn"
        aria-haspopup="menu"
        title={t("common.more")}
        aria-label={t("common.more")}
        onclick={(e) => onmenu(e, inst)}><Icon name="more" size={18} /></button
      >
    </div>
    {#if places.length}
      <div class="places" aria-label={t("sky.jumpIn")}>
        {#each places as p (p.key)}
          <button
            class="place"
            disabled={app.isBusy(inst.id)}
            title={t("sky.playHere", { name: p.name })}
            onclick={() => app.launch(inst.id, p.into)}
          >
            {#if p.icon}<img src={p.icon} alt="" />
            {:else}<span class="blank"><Icon name={p.into.world ? "globe" : "monitor"} size={16} /></span
              >{/if}
            <span class="text">
              <span class="truncate name">{p.name}</span>
              <span class="truncate sub">{p.lastPlayed ? formatRelative(p.lastPlayed) : t("sky.server")}</span
              >
            </span>
            <span class="go"><Icon name="play" size={14} /></span>
          </button>
        {/each}
      </div>
    {/if}
  </div>
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .stage {
    container-type: inline-size;
    position: relative;
    flex: none;
    height: clamp(14.5rem, 36vh, 21rem);
    border-radius: var(--r-xl);
    --glow-x: 80%;
    --island-top: -7%;
    --island-right: 7%;
  }
  /* The words stand on the page's own colour, whatever picture is behind them. */
  .stage::before {
    content: "";
    position: absolute;
    inset: 0;
    z-index: 1;
    border-radius: inherit;
    background: linear-gradient(90deg, var(--c-surface) 18%, transparent 72%);
    opacity: 0.8;
  }
  .stage.picture::before {
    opacity: 0.94;
  }
  .info {
    position: relative;
    z-index: 2;
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: var(--sp-3);
    height: 100%;
    max-width: 68%;
    padding: var(--sp-4) var(--sp-5);
  }
  h2 {
    overflow: hidden;
    font-family: var(--font-display);
    font-size: clamp(1.5rem, 3.2cqw, 2.2rem);
    font-weight: 750;
    letter-spacing: -0.02em;
    line-height: 1.15;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .facts {
    display: flex;
    flex-wrap: wrap;
    margin: calc(-1 * var(--sp-2)) 0 0;
    font-size: 0.9rem;
    color: var(--c-text-muted);
  }
  .facts span:not(:last-child)::after {
    content: "·";
    margin: 0 0.45rem;
  }
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-1);
  }
  .actions > :global(.play) {
    min-width: 11rem;
  }
  .actions > .btn {
    height: 3rem;
    margin: 0 var(--sp-1);
  }
  .icon-btn.on {
    color: var(--c-warning);
  }
  .icon-btn.on :global(svg) {
    fill: currentColor;
  }
  .places {
    display: flex;
    gap: var(--sp-2);
  }
  .place {
    display: flex;
    flex: 0 1 13rem;
    align-items: center;
    gap: 0.6rem;
    min-width: 0;
    padding: 0.35rem 0.6rem 0.35rem 0.4rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .place:hover:not(:disabled),
  .place:focus-visible {
    background: color-mix(in srgb, var(--c-accent) 22%, transparent);
  }
  .place:disabled {
    opacity: 0.6;
    cursor: default;
  }
  .place img,
  .blank {
    flex: none;
    width: 2rem;
    height: 2rem;
    border-radius: var(--r-sm);
    image-rendering: pixelated;
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 10%, transparent);
    color: var(--c-text-muted);
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.25;
  }
  .name {
    font-size: 0.86rem;
    font-weight: 600;
  }
  .sub {
    font-size: 0.74rem;
    color: var(--c-text-muted);
  }
  .go {
    display: grid;
    color: var(--c-text-faint);
  }
  .place:hover:not(:disabled) .go {
    color: var(--c-accent);
  }
  @container (max-width: 760px) {
    .info {
      max-width: none;
    }
    .places .place:nth-child(n + 3) {
      display: none;
    }
  }
</style>
