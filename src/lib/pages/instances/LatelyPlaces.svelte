<script lang="ts">
  // The worlds played last in an instance and its servers, as pictures side by side: a click starts
  // the game right there. Only as many as fit whole; "All" leads to the others.
  import Icon from "../../components/Icon.svelte";
  import type { Lately, Row } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceTabs.svelte";
  import { enter } from "../../motion";

  let { inst, found, onopen }: { inst: Instance; found: Lately; onopen: (tab: Tab) => void } = $props();

  /** A tile's shape, and the gap between two in px. */
  const WIDE = 16 / 9;
  const GAP = 8;
  let width = $state(0);
  let height = $state(0);
  const fits = $derived(Math.max(1, Math.floor((width + GAP) / (height * WIDE + GAP))));

  const rows = $derived([...found.worlds, ...found.servers]);
  const title = $derived.by(() => {
    if (!found.servers.length) return t("instancePanel.lastWorlds");
    return t(found.worlds.length ? "instancePanel.lastPlaces" : "instance.tabServers");
  });
  const kind = (row: Row) => ("world" in row.into ? "world" : "server");
  const seen = (row: Row) => places.of(inst.id).find((p) => p.kind === kind(row) && p.key === row.key);

  /** How it looked last, taken by the mod. Without it there is only the game's own small icon. */
  function view(row: Row): string | undefined {
    const place = seen(row);
    return place?.view ? places.picture(inst, place, true) : undefined;
  }
  function about(row: Row): string {
    const when = row.lastPlayed || seen(row)?.lastPlayed;
    return [row.apart, when && formatRelative(when)].filter(Boolean).join(" · ");
  }
</script>

<div class="lately" bind:clientWidth={width}>
  {#if rows.length}
    <div class="shown">
      <header {@attach enter({ of: inst.id, x: 18, y: 0 })}>
        <h3>{title}</h3>
        <button class="more" onclick={() => onopen(found.worlds.length ? "worlds" : "servers")}
          >{t("instancePanel.all")}<Icon name="arrowRight" size={14} /></button
        >
      </header>
      <ul bind:clientHeight={height} style:--wide={WIDE} style:gap="{GAP}px">
        {#each rows.slice(0, fits) as row, i (row.key)}
          {@const picture = view(row)}
          <li {@attach enter({ of: inst.id, at: i + 1, x: 18, y: 0 })}>
            <button
              class="place"
              disabled={app.isBusy(inst.id)}
              title={t("instancePanel.playHere", { name: row.name })}
              onclick={() => app.launch(inst.id, row.into)}
            >
              {#if picture ?? row.icon}<img
                  class:tiny={!picture}
                  src={picture ?? row.icon}
                  alt=""
                  decoding="async"
                />{/if}
              <span class="words">
                <span class="name"
                  ><Icon name={kind(row) === "world" ? "globe" : "monitor"} size={14} /><span class="truncate"
                    >{row.name}</span
                  ></span
                >
                <small class="truncate">{about(row)}</small>
              </span>
              <span class="go"><Icon name="play" size={14} /></span>
            </button>
          </li>
        {/each}
      </ul>
    </div>
  {:else}
    <p class="muted">{t("instancePanel.nothing")}</p>
  {/if}
</div>

<style>
  .lately {
    flex: 1;
    min-width: 0;
  }
  /* At the right edge of the page, as wide as its tiles. */
  .shown {
    width: fit-content;
    margin-left: auto;
  }
  header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-4);
    margin-bottom: var(--sp-2);
  }
  h3 {
    margin: 0;
    font-size: 0.98rem;
    font-weight: 650;
    color: var(--c-text-muted);
    white-space: nowrap;
  }
  .more {
    display: inline-flex;
    align-items: center;
    gap: 0.35rem;
    padding: 0.2rem 0;
    border: 0;
    background: none;
    color: var(--c-accent);
    font: 650 0.98rem var(--font);
    white-space: nowrap;
    cursor: pointer;
  }
  .more:hover {
    text-decoration: underline;
    text-underline-offset: 0.2em;
  }
  ul {
    display: flex;
    height: var(--tile-h);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  /* Only one tile may be narrower than the words over it: then it fills their width. */
  li {
    flex: 1 0 auto;
    width: calc(var(--tile-h) * var(--wide));
  }
  .place {
    position: relative;
    display: block;
    width: 100%;
    height: 100%;
    padding: 0;
    overflow: hidden;
    border: 0;
    border-radius: var(--r-md);
    background: linear-gradient(
      140deg,
      color-mix(in srgb, var(--c-accent) 34%, #16181f),
      color-mix(in srgb, var(--c-accent) 8%, #16181f)
    );
    /* White on a shade in every theme: it stands on a picture, not on the page. */
    color: #fff;
    text-align: left;
    cursor: pointer;
  }
  .place:disabled {
    opacity: 0.6;
    cursor: default;
  }
  .place:focus-visible {
    outline-offset: -3px;
  }
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur-slow) var(--ease);
  }
  /* The icon has 64 pixels: shown as blocks, not as a blur. */
  .tiny {
    image-rendering: pixelated;
  }
  .place:hover:not(:disabled) img {
    transform: scale(1.05);
  }
  .words {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    padding: 1.6rem 0.7rem 0.45rem;
    background: linear-gradient(transparent, rgb(0 0 0 / 0.8) 70%);
    line-height: 1.3;
  }
  .name {
    display: flex;
    align-items: center;
    gap: 0.35rem;
    min-width: 0;
    font-weight: 620;
  }
  .name > :global(.icon) {
    flex: none;
  }
  small {
    font-size: 0.8rem;
    color: rgb(255 255 255 / 0.82);
  }
  .go {
    position: absolute;
    top: 0.4rem;
    right: 0.4rem;
    display: grid;
    place-items: center;
    width: 1.8rem;
    height: 1.8rem;
    border-radius: var(--r-sm);
    background: rgb(0 0 0 / 0.55);
  }
  .place:hover:not(:disabled) .go,
  .place:focus-visible .go {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  p {
    max-width: 30rem;
    margin: 0 0 0 auto;
  }
</style>
