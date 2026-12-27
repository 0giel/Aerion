<script lang="ts">
  // All instances in one list as wide as the page. The chosen one is open: a big row with its
  // picture and everything that can be done with it (OpenRow). A click on another opens that one,
  // a double click goes to its own page, and the button at a row's end starts it at once.
  import { flip } from "svelte/animate";
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import OpenRow from "./OpenRow.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { enter, glide, moving } from "../../motion";

  let {
    list,
    chosen,
    onchoose,
    onmenu,
  }: {
    list: Instance[];
    chosen: string | undefined;
    onchoose: (id: string) => void;
    onmenu: (e: MouseEvent, inst: Instance) => void;
  } = $props();

  let rows = $state<HTMLElement>();
  /** There are rows above the ones in sight. */
  let scrolled = $state(false);
  /** The row the last click opened. */
  let opened: string | null = null;

  const show = () => rows?.querySelector(".open")?.scrollIntoView({ block: "nearest" });
  $effect(() => {
    if (rows) show();
  });

  function choose(id: string) {
    opened = id;
    if (rows) glide(rows, () => onchoose(id), show);
  }
  /** The first click of a double one opens its row, and the rows move: the second click lands
   *  somewhere else, so it is caught here before it gets there. */
  function onclickcapture(e: MouseEvent) {
    if (e.detail === 2 && opened) {
      e.stopPropagation();
      router.go("instance", { id: opened });
    }
    opened = null;
  }
</script>

{#if !list.length}<p class="none">{t("instances.noResults")}</p>{/if}
<ul
  class:scrolled
  bind:this={rows}
  onscroll={(e) => (scrolled = e.currentTarget.scrollTop > 4)}
  {onclickcapture}
>
  {#each list as i, n (i.id)}
    <li class:open={i.id === chosen} animate:flip={{ duration: moving }} {@attach enter({ at: n, y: 14 })}>
      {#if i.id === chosen}
        <OpenRow inst={i} {onmenu} />
      {:else}
        {@const running = !!app.running[i.id]}
        {@const updates = app.contentUpdates[i.id]}
        {@const play = `${t(running ? "common.stop" : "common.play")} · ${i.name}`}
        {@const last = places.of(i.id)[0]}
        {@const when = last?.lastPlayed ?? i.lastPlayed}
        <button class="entry" onclick={() => choose(i.id)} oncontextmenu={(e) => onmenu(e, i)}>
          <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={38} />
          <span class="cell name">
            <span class="truncate">{i.name}</span>
            {#if i.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
          </span>
          <!-- Where the player was last: it tells instances of the same name apart. -->
          <span class="cell place"
            >{#if last}<Icon name={last.kind === "world" ? "globe" : "monitor"} size={15} /><span
                class="truncate">{last.name}</span
              >{/if}</span
          >
          {#if running}<span class="cell live">{t("instancePanel.inGame")}</span>
          {:else}<span class="cell truncate">{when ? formatRelative(when) : t("home.noPlayYet")}</span>{/if}
          <span class="cell time" title={t("instances.playTime")}
            >{#if i.playTimeSecs}<Icon name="clock" size={15} />{formatPlayTime(i.playTimeSecs)}{/if}</span
          >
          <span class="cell version truncate">{instanceVersionLabel(i)}</span>
          <span class="cell updates" title={updates ? t("instances.modUpdates", { n: updates }) : undefined}
            >{#if updates}<Icon name="arrowUp" size={14} />{updates}{/if}</span
          >
        </button>
        <button
          class="icon-btn go"
          disabled={app.isBusy(i.id) && !running}
          title={play}
          aria-label={play}
          onclick={() => (running ? app.stop(i.id) : app.launch(i.id))}
          ><Icon name={running ? "stop" : "play"} size={17} /></button
        >
      {/if}
    </li>
  {/each}
</ul>

<style>
  .none {
    margin: 0;
    padding: var(--sp-3);
    color: var(--c-text-muted);
  }
  /* The list fades out at its edges instead of cutting a row in half. The room under the last row
     is as tall as the fade, so at the end of the list every row is clear. */
  ul {
    --fade: 2.5rem;
    --fade-top: 0rem;
    container-type: inline-size;
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.45rem;
    min-height: 0;
    margin: 0;
    /* Room for the open row's frame, which the list would cut off. */
    padding: 2px 2px var(--fade);
    mask-image: linear-gradient(transparent, #000 var(--fade-top) calc(100% - var(--fade)), transparent);
    overflow: hidden auto;
    scroll-padding-block: 2px var(--fade);
    list-style: none;
    scrollbar-width: none;
  }
  .scrolled {
    --fade-top: 1.5rem;
  }
  li {
    position: relative;
    flex: none;
    border-radius: var(--r-lg);
  }
  li:not(.open) {
    background: color-mix(in srgb, var(--c-surface) 62%, transparent);
    transition: background var(--dur) var(--ease);
  }
  li:not(.open):hover {
    background: color-mix(in srgb, var(--c-accent) 13%, var(--c-surface));
  }
  /* Over the rows that glide past it. */
  .open {
    z-index: 1;
  }
  .entry {
    display: grid;
    grid-template-columns: auto 1.25fr 1.4fr 1.1fr 1fr 1.2fr 3rem;
    align-items: center;
    gap: var(--sp-4);
    width: 100%;
    height: clamp(3.4rem, 6.6vh, 4.6rem);
    /* Room for the button at the end. */
    padding: 0 4.2rem 0 0.8rem;
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text-muted);
    font-size: 0.95rem;
    text-align: left;
    cursor: pointer;
  }
  .cell {
    min-width: 0;
  }
  .cell:not(.version) {
    display: flex;
    align-items: center;
    gap: 0.45rem;
  }
  .cell > :global(.icon) {
    flex: none;
  }
  .name {
    font-size: 1.08rem;
    font-weight: 640;
    color: var(--c-text);
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  .live,
  .updates {
    font-weight: 640;
    color: var(--c-success);
  }
  .cell.updates {
    justify-content: end;
    gap: 0.2rem;
  }
  .go {
    position: absolute;
    top: 50%;
    right: 0.75rem;
    transform: translateY(-50%);
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text);
  }
  .go:hover:not(:disabled),
  .go:focus-visible {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  @container (max-width: 72rem) {
    .entry {
      grid-template-columns: auto 1.25fr 1.3fr 1.1fr 1fr 3rem;
    }
    .version {
      display: none;
    }
  }
  @container (max-width: 54rem) {
    .entry {
      grid-template-columns: auto 1.2fr 1.2fr 1fr 2.4rem;
      gap: var(--sp-3);
    }
    .time {
      display: none !important;
    }
  }
</style>
