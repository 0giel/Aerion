<script lang="ts">
  // The worlds played last in an instance and its servers, as small pictures side by side: a click
  // starts the game right there. Only as many as fit whole; "All" leads to the others.
  import Icon from "../../components/Icon.svelte";
  import type { Lately, Row } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, found, onopen }: { inst: Instance; found: Lately; onopen: (tab: Tab) => void } = $props();

  /** The least a tile needs for its text, and the room of "All", in rem. */
  const LEAST = 10.5;
  const ALL = 7;
  let width = $state(0);
  const fits = $derived.by(() => {
    const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
    return Math.max(1, Math.floor((width / rem - ALL) / LEAST));
  });

  const rows = $derived([...found.worlds, ...found.servers]);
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

{#if rows.length}
  <ul bind:clientWidth={width}>
    {#each rows.slice(0, fits) as row (row.key)}
      {@const picture = view(row)}
      <li>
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
    <li class="all">
      <button class="place" onclick={() => onopen(found.worlds.length ? "worlds" : "servers")}
        >{t("instancePanel.all")}<Icon name="arrowRight" size={14} /></button
      >
    </li>
  </ul>
{:else}
  <p class="muted">{t("instancePanel.nothing")}</p>
{/if}

<style>
  ul {
    display: flex;
    gap: var(--sp-2);
    height: var(--tile-h);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    flex: 0 1 14rem;
    min-width: 0;
  }
  .all {
    flex: none;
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
  .all .place {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    padding: 0 1rem;
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
    color: var(--c-text);
    font-weight: 600;
    white-space: nowrap;
  }
  .all .place:hover {
    background: color-mix(in srgb, var(--c-accent) 24%, transparent);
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
    margin: 0;
  }
</style>
