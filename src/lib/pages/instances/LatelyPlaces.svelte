<script lang="ts">
  // The worlds played last in an instance and its servers, side by side: a click starts the game
  // right there. Those that don't fit are on the instance's own page.
  import Icon from "../../components/Icon.svelte";
  import type { Lately, Row } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, found, onopen }: { inst: Instance; found: Lately; onopen: (tab: Tab) => void } = $props();

  const rows = $derived([...found.worlds, ...found.servers]);
  const kind = (row: Row) => ("world" in row.into ? "world" : "server");
  const seen = (row: Row) => places.of(inst.id).find((p) => p.kind === kind(row) && p.key === row.key);

  /** How it looked last, taken by the mod; else the game's own small icon. */
  function picture(row: Row): string | undefined {
    const place = seen(row);
    return place?.view ? places.picture(inst, place, true) : row.icon;
  }
  function about(row: Row): string {
    const when = row.lastPlayed || seen(row)?.lastPlayed;
    return [row.apart, when && formatRelative(when)].filter(Boolean).join(" · ");
  }
</script>

{#if rows.length}
  <ul style:--across={Math.min(2, rows.length)}>
    {#each rows as row (row.key)}
      {@const src = picture(row)}
      <li>
        <button
          class="place"
          disabled={app.isBusy(inst.id)}
          title={t("instancePanel.playHere", { name: row.name })}
          onclick={() => app.launch(inst.id, row.into)}
        >
          {#if src}<img {src} alt="" decoding="async" />
          {:else}<span class="blank"
              ><Icon name={kind(row) === "world" ? "globe" : "monitor"} size={18} /></span
            >{/if}
          <span class="text">
            <span class="truncate">{row.name}</span>
            <small class="truncate">{about(row)}</small>
          </span>
          <Icon name="play" size={15} />
        </button>
      </li>
    {/each}
    <li class="more">
      <button class="place" onclick={() => onopen(found.worlds.length ? "worlds" : "servers")}
        >{t("instancePanel.all")}<Icon name="arrowRight" size={14} /></button
      >
    </li>
  </ul>
{:else}
  <p>{t("instancePanel.nothing")}</p>
{/if}

<style>
  /* Two by two beside the name; in a line under it where there is less room (see
     InstanceDetails). What doesn't fit isn't shown, but "All" stays. */
  ul {
    display: grid;
    grid-template-columns: repeat(var(--across), minmax(0, 24rem)) auto;
    justify-content: end;
    gap: var(--sp-2);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    min-width: 0;
  }
  li:nth-child(n + 5):not(.more) {
    display: none;
  }
  .more {
    grid-row: 1 / span 2;
    grid-column: calc(var(--across) + 1);
  }
  .place {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    width: 100%;
    height: 3.5rem;
    padding: 0 0.9rem 0 0.4rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 12%, transparent);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .place:hover:not(:disabled),
  .place:focus-visible {
    background: color-mix(in srgb, var(--c-accent) 26%, var(--c-surface));
  }
  .place:disabled {
    opacity: 0.6;
    cursor: default;
  }
  .place > :global(.icon) {
    flex: none;
  }
  .more .place {
    height: 100%;
    min-height: 3.5rem;
    padding: 0 1rem;
    white-space: nowrap;
  }
  img,
  .blank {
    flex: none;
    width: 4.4rem;
    height: 2.7rem;
    border-radius: var(--r-sm);
    object-fit: cover;
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text-muted);
  }
  .text {
    display: grid;
    flex: 1;
    min-width: 0;
    font-weight: 600;
    line-height: 1.3;
  }
  small {
    font-size: 0.8rem;
    font-weight: 400;
    color: var(--c-text-muted);
  }
  p {
    margin: 0;
    color: var(--c-text-muted);
  }
  @media (max-width: 1240px), (max-height: 760px) {
    ul {
      display: flex;
      justify-content: start;
    }
    li:not(.more) {
      flex: 0 1 19rem;
    }
  }
  @media (max-width: 1240px) {
    li:nth-child(n + 4):not(.more) {
      display: none;
    }
  }
</style>
