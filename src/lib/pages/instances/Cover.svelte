<script lang="ts">
  // One instance as the cover of a game: how its last world looked, the game's version in big
  // letters, and below what tells it apart from the others. A click chooses it, another one opens it.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import { coverTitle } from "./covers";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import { instanceHue } from "../../instanceIcons";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let {
    inst,
    chosen,
    fill,
    onpick,
    onopen,
    onmenu,
  }: {
    inst: Instance;
    chosen: boolean;
    /** The size its picture has to fill; none for a small one, of many in rows. */
    fill: string | undefined;
    onpick: () => void;
    onopen: () => void;
    onmenu: (e: MouseEvent) => void;
  } = $props();

  const small = $derived(!fill);
  const last = $derived(places.of(inst.id)[0]);
  const title = $derived(coverTitle(inst, last));
  // The time the order of the covers goes by, not the world's own: that one may be older.
  const when = $derived(inst.lastPlayed ?? last?.lastPlayed);
  const running = $derived(!!app.running[inst.id]);
  const updates = $derived(app.contentUpdates[inst.id]);
  const play = $derived(`${t(running ? "common.stop" : "common.play")} · ${inst.name}`);

  /** The world under the player's own name for the instance, and when it was played. */
  const about = $derived(
    [!small && !title.place && last?.name, when ? formatRelative(when) : t("home.noPlayYet")]
      .filter(Boolean)
      .join(" · "),
  );

  const picture = $derived(places.picture(inst, null, fill ?? true));
  // A picture deleted since it was found: the cover without one.
  let broken = $state<string>();
</script>

<div class="game-cover" class:chosen class:small style:--h={instanceHue(inst.id)}>
  <button
    class="pick"
    title={chosen ? `${t("common.open")} · ${inst.name}` : inst.name}
    aria-pressed={chosen}
    onclick={chosen ? onopen : onpick}
    oncontextmenu={onmenu}
  >
    {#if picture && picture !== broken}
      <img src={picture} alt="" loading="lazy" decoding="async" onerror={() => (broken = picture)} />
    {:else}
      <span class="plain"
        ><InstanceIcon
          name={inst.name}
          loader={inst.loader}
          icon={inst.icon}
          id={inst.id}
          size={small ? 44 : 76}
        /></span
      >
    {/if}
    <span class="version truncate" style:--letters={inst.gameVersion.length}>{inst.gameVersion}</span>
    <span class="words">
      <span class="title">
        {#if title.place}<Icon
            name={last?.kind === "server" ? "monitor" : "globe"}
            size={small ? 14 : 17}
          />{/if}
        <span class="truncate">{title.text}</span>
        {#if inst.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
      </span>
      <span class="line">
        {#if running}<span class="truncate live">{t("instancePanel.inGame")}</span>
        {:else}<span class="truncate">{about}</span>{/if}
        {#if updates}<span class="live updates" title={t("instances.modUpdates", { n: updates })}
            ><Icon name="arrowUp" size={13} /><span class="long"
              >{t("instances.updates", { n: updates })}</span
            ><span class="short">{updates}</span></span
          >{/if}
      </span>
    </span>
  </button>
  <!-- Says what a click on the chosen one does. -->
  {#if chosen}<span class="go" aria-hidden="true"><Icon name="arrowRight" size={17} /></span>{/if}
  <button
    class="go start"
    disabled={app.isBusy(inst.id) && !running}
    title={play}
    aria-label={play}
    onclick={() => (running ? app.stop(inst.id) : app.launch(inst.id))}
    ><Icon name={running ? "stop" : "play"} size={16} /></button
  >
</div>

<style>
  .game-cover {
    position: relative;
    container-type: inline-size;
    height: 100%;
    overflow: hidden;
    border-radius: var(--r-lg);
    background: linear-gradient(150deg, hsl(var(--h) 34% 34%), hsl(var(--h) 42% 14%));
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    transition: transform var(--dur-slow) var(--ease);
  }
  /* In the row the chosen one stands in front: the others are a little smaller. */
  .game-cover:not(.small, .chosen) {
    transform: scale(0.93);
    transform-origin: bottom;
  }
  .game-cover:not(.small, .chosen):hover {
    transform: scale(0.96);
  }
  .chosen {
    box-shadow: 0 0 0 3px var(--c-accent);
  }
  .pick {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    background: none;
    color: #fff;
    text-align: left;
    cursor: pointer;
  }
  .pick:focus-visible {
    outline-offset: -4px;
  }
  img,
  .plain {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
  }
  img {
    object-fit: cover;
  }
  .plain {
    display: grid;
    place-items: center;
  }
  /* White on a shade in every theme: they stand on a picture, not on the page. */
  .version {
    position: absolute;
    inset: 0 0 auto;
    padding: 0.7rem 0.9rem 2.4rem;
    background: linear-gradient(rgb(0 0 0 / 0.5), transparent);
    font-family: var(--font-display);
    font-size: clamp(1.2rem, calc(var(--card-w) * min(0.2, 1.05 / var(--letters))), 3.6rem);
    font-weight: 800;
    letter-spacing: -0.05em;
    line-height: 1.1;
  }
  .words {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    gap: 0.1rem;
    padding: 3.4rem 0.95rem 0.8rem;
    background: linear-gradient(transparent, rgb(0 0 0 / 0.82) 72%);
  }
  .title,
  .line {
    display: flex;
    align-items: center;
    gap: 0.35rem;
    min-width: 0;
  }
  .title {
    font-size: 1.25rem;
    font-weight: 680;
  }
  .title > :global(.icon) {
    flex: none;
    opacity: 0.85;
  }
  .line {
    justify-content: space-between;
    font-size: 0.92rem;
    color: rgb(255 255 255 / 0.82);
  }
  .live {
    font-weight: 650;
    color: #5ee08a;
  }
  /* A narrow cover has room for the number only. */
  .short {
    display: none;
  }
  @container (max-width: 15rem) {
    .long {
      display: none;
    }
    .short {
      display: inline;
    }
  }
  .updates {
    display: inline-flex;
    flex: none;
    align-items: center;
    gap: 0.15rem;
  }
  .fav {
    display: inline-flex;
    color: #ffc53d;
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  .small .version {
    padding: 0.5rem 0.7rem 1.8rem;
    font-size: 1.5rem;
  }
  .small .words {
    padding: 2.4rem 0.7rem 0.55rem;
  }
  .small .title {
    font-size: 0.96rem;
  }
  .small .line {
    font-size: 0.8rem;
  }
  /* Play under the mouse; the chosen one has its big Play below and opens. */
  .go {
    position: absolute;
    top: 0.6rem;
    right: 0.6rem;
    display: grid;
    place-items: center;
    width: 2.2rem;
    height: 2.2rem;
    border: 0;
    border-radius: var(--r-md);
    background: var(--c-accent);
    color: var(--c-accent-text);
    opacity: 0;
    cursor: pointer;
    transition: opacity var(--dur) var(--ease);
  }
  span.go {
    opacity: 1;
    pointer-events: none;
  }
  .chosen .start {
    display: none;
  }
  .game-cover:hover .start,
  .go:focus-visible {
    opacity: 1;
  }
  .go:disabled {
    cursor: default;
  }
</style>
