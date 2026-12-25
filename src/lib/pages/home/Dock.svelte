<script lang="ts">
  // The new home screen's dock: the instances side by side (a click chooses, a double click opens)
  // and the one loud button. With the instance strip hidden in "Customize home", a list to pick
  // from takes its place.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import { Launch } from "./launch.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceTitle, instanceVersionLabel } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  const launch = new Launch();
  const current = $derived(launch.current);
  // Favourites first, then the most recently played (the list is already in that order).
  const ordered = $derived([...app.instances].sort((a, b) => Number(b.favorite) - Number(a.favorite)));
  const ids = $derived(layout.home.filter((b) => b.visible).map((b) => b.id));
  const strip = $derived(ids.includes("recent"));
  // "Customize home" can put the instances after the Play button.
  const stripLast = $derived(strip && ids.indexOf("recent") > ids.indexOf("play"));

  // The chosen instance is what Play starts, so it is kept in sight in a long strip. Only the
  // strip is moved: `scrollIntoView` would scroll the whole window with it.
  let stripEl = $state<HTMLElement>();
  // Its width, so this runs again once the strip has its real size and after a resize.
  let stripWidth = $state(0);
  $effect(() => {
    void current?.id;
    const chosen = stripEl?.querySelector('[aria-pressed="true"]');
    if (!stripEl || !chosen || !stripWidth) return;
    const a = chosen.getBoundingClientRect();
    const b = stripEl.getBoundingClientRect();
    // Past the right edge it moves just enough, but never so far that its left side is lost.
    if (a.left < b.left) stripEl.scrollLeft += a.left - b.left;
    else if (a.right > b.right) stripEl.scrollLeft += Math.min(a.right - b.right, a.left - b.left);
  });

  /** The wheel moves the strip sideways, so no one has to hunt for its scrollbar. */
  function wheel(e: WheelEvent) {
    const el = e.currentTarget as HTMLElement;
    if (el.scrollWidth <= el.clientWidth || Math.abs(e.deltaY) <= Math.abs(e.deltaX)) return;
    el.scrollLeft += e.deltaY;
    e.preventDefault();
  }
</script>

<div class="dock card" class:bare={!ordered.length}>
  {#if strip && ordered.length}
    <div
      class="strip"
      class:last={stripLast}
      onwheel={wheel}
      bind:this={stripEl}
      bind:clientWidth={stripWidth}
    >
      {#each ordered as i (i.id)}
        <button
          class="pick"
          aria-pressed={i.id === current?.id}
          title={i.name}
          onclick={() => launch.choose(i)}
          ondblclick={() => router.go("instance", { id: i.id })}
        >
          <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={36} />
          <span class="text">
            <span class="truncate name">{i.name}</span>
            <span class="truncate version">{instanceVersionLabel(i)}</span>
          </span>
          {#if app.running[i.id]}<span class="live"></span>
          {:else if i.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
        </button>
      {/each}
    </div>
  {:else if ordered.length}
    <select
      class="select chooser"
      aria-label={t("home.chooseInstance")}
      value={current?.id}
      onchange={(e) => {
        const i = ordered.find((x) => x.id === e.currentTarget.value);
        if (i) launch.choose(i);
      }}
    >
      {#each ordered as i (i.id)}<option value={i.id}>{instanceTitle(i)}</option>{/each}
    </select>
  {/if}

  <div class="go" data-tour="play">
    <button
      class="play"
      class:running={launch.running}
      class:launching={launch.starting}
      onclick={launch.play}
      disabled={launch.starting}
    >
      <span class="row-one">
        {#if launch.starting}
          <span class="fill" style:width="{(launch.progress() ?? 0) * 100}%" aria-hidden="true"></span>
          <span class="spinner sm"></span><span class="what">{t("home.starting")}</span>
        {:else}
          <Icon name={launch.running ? "stop" : current ? "play" : "plus"} size={22} />
          <span class="what"
            >{launch.running ? t("common.stop") : current ? t("common.play") : t("home.createFirst")}</span
          >
        {/if}
      </span>
      {#if current}<span class="target truncate">{current.name}</span>{/if}
    </button>
    <p class="status" aria-live="polite">
      {#if launch.starting}
        {launch.stage()}
      {:else if launch.running}
        <span class="live"></span>{t("home.running")}
      {:else if current}
        {formatRelative(current.lastPlayed)}{#if current.playTimeSecs > 0}&nbsp;· {formatPlayTime(
            current.playTimeSecs,
          )}{/if}
      {/if}
    </p>
  </div>
</div>

<style>
  .dock {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: var(--sp-3);
    padding: var(--sp-3);
  }
  /* Nothing to choose from yet: just the button, in the middle. */
  .dock.bare {
    justify-content: center;
  }
  .bare .go {
    width: min(24rem, 100%);
  }
  .strip {
    display: flex;
    flex: 1;
    gap: var(--sp-2);
    min-width: 0;
    overflow-x: auto;
    padding-bottom: 0.3rem;
    scrollbar-width: thin;
  }
  .strip.last {
    order: 1;
  }
  .pick {
    display: flex;
    flex: none;
    align-items: center;
    gap: 0.6rem;
    width: 13rem;
    padding: 0.55rem 0.7rem;
    border: 1px solid transparent;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 5%, transparent);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
    transition:
      border-color var(--dur) var(--ease),
      background var(--dur) var(--ease);
  }
  .pick:hover {
    background: var(--c-hover);
  }
  .pick[aria-pressed="true"] {
    border-color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 14%, transparent);
    box-shadow: inset 0 -3px 0 var(--c-accent);
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
  }
  .name {
    font-weight: 600;
    font-size: 0.9rem;
  }
  .version {
    font-size: 0.74rem;
    color: var(--c-text-muted);
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  .chooser {
    width: min(22rem, 100%);
    margin-right: auto;
  }
  .go {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: 0.3rem;
    width: 16rem;
  }
  .play {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    overflow: hidden;
    min-height: 3.6rem;
    padding: 0.6rem 1rem;
    border: 0;
    border-radius: var(--r-md);
    background: var(--c-accent);
    box-shadow: inset 0 -4px 0 rgb(0 0 0 / 0.2);
    color: var(--c-accent-text);
    font-size: 1.32rem;
    font-weight: 700;
    cursor: pointer;
  }
  .row-one {
    display: flex;
    align-items: center;
    gap: 0.6rem;
  }
  .target {
    position: relative;
    max-width: 100%;
    font-size: 0.8rem;
    font-weight: 500;
    opacity: 0.8;
  }
  .play:hover:not(:disabled) {
    background: var(--c-accent-hover);
  }
  .play :global(.icon) {
    color: inherit;
  }
  .play.launching {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
    color: var(--c-text);
    cursor: default;
  }
  .play.running,
  .play.running:hover {
    background: color-mix(in srgb, var(--c-danger) 22%, transparent);
    color: var(--c-text);
  }
  .fill {
    position: absolute;
    inset: 0 auto 0 0;
    background: color-mix(in srgb, var(--c-accent) 40%, transparent);
    transition: width var(--dur-slow) var(--ease);
  }
  .row-one > :not(.fill) {
    position: relative;
  }
  .status {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 0.4rem;
    min-height: 1.3em;
    margin: 0;
    font-size: 0.78rem;
    color: var(--c-text-muted);
    text-align: center;
  }
  .live {
    display: inline-block;
    flex: none;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  @container (max-width: 600px) {
    .dock {
      flex-direction: column;
      align-items: stretch;
    }
    .go {
      width: auto;
    }
  }
</style>
