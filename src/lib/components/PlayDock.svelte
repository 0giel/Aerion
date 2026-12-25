<script lang="ts">
  // The game to play, beside the menu on every page ("sky" pages): which instance and what it is
  // doing on one side, Play on the other. Pages that are about one instance have their own Play
  // button, so there it steps aside. Where it sits is in sky.css, with the rest of the window.
  import Icon from "./Icon.svelte";
  import InstanceIcon from "./InstanceIcon.svelte";
  import PlayButton from "./PlayButton.svelte";
  import { app } from "../stores/app.svelte";
  import { dashboards } from "../stores/dashboards.svelte";
  import { router } from "../stores/router.svelte";
  import { playState } from "../playState";
  import { instanceVersionLabel, type Instance } from "../api";
  import { formatPlayTime, t } from "../i18n/index.svelte";

  const inst = $derived(app.lastInstance);
  const ownPlay = $derived(
    (router.page === "home" && !dashboards.homeActive) ||
      router.page === "instances" ||
      router.page === "instance",
  );
  const play = $derived(inst ? playState(inst.id) : null);
  let open = $state(false);
  let root = $state<HTMLElement>();
  // Favourites first, then as the launcher lists them (last played first).
  const choices = $derived([...app.instances].sort((a, b) => Number(b.favorite) - Number(a.favorite)));

  // The minutes in game: counted only while a game runs and this is on screen.
  let now = $state(Date.now());
  $effect(() => {
    if (!play?.running || ownPlay) return;
    now = Date.now();
    const timer = setInterval(() => (now = Date.now()), 30_000);
    return () => clearInterval(timer);
  });
  const doing = $derived.by(() => {
    if (!inst || !play) return "";
    if (play.starting) return play.stage;
    if (!play.running) return instanceVersionLabel(inst);
    const secs = Math.max(0, (now - app.running[inst.id]) / 1000);
    return secs < 60 ? t("sky.inGame") : t("sky.inGameFor", { time: formatPlayTime(secs) });
  });

  function choose(i: Instance) {
    open = false;
    void app.saveSettings({ lastInstance: i.id });
  }
</script>

<svelte:window
  onclick={(e) => {
    if (open && !root?.contains(e.target as Node)) open = false;
  }}
  onkeydown={(e) => e.key === "Escape" && (open = false)}
/>

{#if inst && !ownPlay}
  <div class="dock-now" bind:this={root}>
    {#if open}
      <div class="choices card raised" role="listbox" aria-label={t("home.chooseInstance")}>
        {#each choices as i (i.id)}
          <button class="choice" role="option" aria-selected={i.id === inst.id} onclick={() => choose(i)}>
            <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={30} />
            <span class="text">
              <span class="truncate name">{i.name}</span>
              <span class="truncate sub">{instanceVersionLabel(i)}</span>
            </span>
            {#if app.running[i.id]}<span class="live"></span>{/if}
          </button>
        {/each}
        <button
          class="choice open"
          onclick={() => {
            open = false;
            router.go("instance", { id: inst.id });
          }}><Icon name="arrowRight" size={16} />{t("sky.openInstance", { name: inst.name })}</button
        >
      </div>
    {/if}
    <button
      class="now"
      aria-haspopup="listbox"
      aria-expanded={open}
      title={t("home.chooseInstance")}
      onclick={() => (open = !open)}
    >
      <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={38} />
      <span class="text">
        <span class="truncate name">{inst.name}</span>
        <span class="truncate sub"
          >{#if play?.running}<span class="live"></span>{/if}{doing}</span
        >
      </span>
      <span class="chevron"><Icon name="chevronUp" size={15} /></span>
    </button>
  </div>
  <div class="dock-play"><PlayButton id={inst.id} quiet /></div>
{/if}

<style>
  /* Each side is as wide as the menu leaves it: with little room only the icon stays. */
  .dock-now,
  .dock-play {
    container-type: inline-size;
    position: relative;
    display: flex;
    align-items: center;
    min-width: 0;
  }
  .dock-play {
    justify-content: flex-end;
    --play-h: var(--dock-slot);
  }
  .now {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    max-width: min(100%, 19rem);
    height: var(--dock-slot);
    padding: 0 0.75rem 0 0.5rem;
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    background: var(--c-glass);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .now:hover,
  .now[aria-expanded="true"] {
    background: color-mix(in srgb, var(--c-text) 6%, var(--c-surface));
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.3;
  }
  .name {
    font-weight: 620;
  }
  .sub {
    font-size: 0.78rem;
    color: var(--c-text-muted);
  }
  .live {
    display: inline-block;
    flex: none;
    width: 0.5rem;
    height: 0.5rem;
    margin-right: 0.4rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .chevron {
    display: grid;
    color: var(--c-text-faint);
  }
  .choices {
    position: absolute;
    left: 0;
    bottom: calc(100% + 0.5rem);
    z-index: 60;
    display: flex;
    flex-direction: column;
    gap: 0.15rem;
    width: 19rem;
    max-height: min(24rem, 60vh);
    overflow: auto;
    padding: 0.35rem;
    background: var(--c-surface);
    animation: fade-up var(--dur) var(--ease);
  }
  .choice {
    display: flex;
    flex: none;
    align-items: center;
    gap: 0.65rem;
    padding: 0.4rem 0.55rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .choice:hover,
  .choice[aria-selected="true"] {
    background: var(--c-hover);
  }
  .choice.open {
    position: sticky;
    bottom: -0.35rem;
    padding-block: 0.6rem;
    border-radius: 0 0 var(--r-md) var(--r-md);
    border-top: 1px solid var(--c-border);
    background: var(--c-surface);
    color: var(--c-text-muted);
    font-size: 0.86rem;
  }
  .choice.open:hover {
    color: var(--c-text);
  }
  @container (max-width: 11rem) {
    .now {
      padding: 0 0.5rem;
    }
    .now .text,
    .now .chevron {
      display: none;
    }
  }
  @container (max-width: 7rem) {
    .dock-play :global(.word) {
      display: none;
    }
    .dock-play :global(.play) {
      padding: 0 1rem;
    }
  }
</style>
