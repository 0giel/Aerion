<script lang="ts">
  // What was lately in an instance, as cards under its banner: its worlds with their pictures, its
  // servers, its newest screenshots. A click on a world or a server starts the game right there.
  import Icon from "../../components/Icon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import ServerRows from "./ServerRows.svelte";
  import { cardsFor, columnsFor, type Lately, type Row } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { screenshotCardUrl, type Instance } from "../../api";
  import { enter } from "../../motion";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, found, onopen }: { inst: Instance; found: Lately; onopen: (tab: Tab) => void } = $props();

  let width = $state(0);
  const columns = $derived(
    columnsFor(width / parseFloat(getComputedStyle(document.documentElement).fontSize)),
  );
  const cards = $derived(cardsFor(columns, found));
  const busy = $derived(app.isBusy(inst.id));

  /** How the world looked last, taken by the mod. Without it there is only the game's small icon. */
  function view(world: Row): string | undefined {
    const place = places.of(inst.id).find((p) => p.kind === "world" && p.key === world.key);
    return place?.view ? places.picture(inst, place, true) : undefined;
  }
</script>

{#snippet part(title: string, tab: Tab, across: number, content: () => ReturnType<typeof worlds>)}
  <section style:--across={across}>
    <button class="heading" onclick={() => onopen(tab)}
      >{title}<span class="all">{t("instancePanel.all")}<Icon name="arrowRight" size={13} /></span></button
    >
    <div class="tiles">{@render content()}</div>
  </section>
{/snippet}

{#snippet worlds()}
  {#each found.worlds.slice(0, cards.worlds) as world, n (world.key)}
    {@const seen = view(world)}
    <div class="tile" {@attach enter({ at: n + 1, y: 14 })}>
      <PictureCard
        {inst}
        picture={seen ?? world.icon}
        tiny={!seen}
        name={world.name}
        about={[world.apart, formatRelative(world.lastPlayed)].filter(Boolean).join(" · ")}
        {busy}
        onplay={() => app.launch(inst.id, world.into)}
      />
    </div>
  {/each}
{/snippet}

{#snippet servers()}
  <div class="servers" {@attach enter({ at: cards.worlds + 1, y: 14 })}>
    <ServerRows {inst} rows={found.servers} />
  </div>
{/snippet}

{#snippet shots()}
  {#each found.shots.slice(0, cards.shots) as shot, n (shot.name)}
    <button
      class="tile shot"
      title={formatRelative(shot.taken)}
      aria-label={shot.name}
      onclick={() => onopen("screenshots")}
      {@attach enter({ at: cards.worlds + (found.servers.length ? 1 : 0) + n + 1, y: 14 })}
      ><img src={screenshotCardUrl(inst.id, shot.name)} alt="" loading="lazy" decoding="async" /></button
    >
  {/each}
{/snippet}

<div class="parts" bind:clientWidth={width} style:--columns={columns}>
  {#if cards.worlds}{@render part(t("instance.tabWorlds"), "worlds", cards.worlds, worlds)}{/if}
  {#if found.servers.length}{@render part(t("instance.tabServers"), "servers", 1, servers)}{/if}
  {#if cards.shots}{@render part(t("instance.tabScreenshots"), "screenshots", cards.shots, shots)}{/if}
</div>

<style>
  .parts,
  .tiles {
    display: grid;
    gap: var(--sp-3);
  }
  .parts {
    grid-template-columns: repeat(var(--columns), minmax(0, 1fr));
  }
  section {
    display: flex;
    flex-direction: column;
    grid-column: span var(--across);
    min-width: 0;
  }
  .tiles {
    flex: 1;
    grid-template-columns: repeat(var(--across), minmax(0, 1fr));
  }
  .servers {
    display: grid;
  }
  .tile {
    aspect-ratio: 1.72;
  }
  .shot {
    padding: 0;
    overflow: hidden;
    border: 0;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
    cursor: pointer;
  }
  .shot img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur-slow) var(--ease);
  }
  .shot:hover img {
    transform: scale(1.04);
  }
  .heading {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    margin-bottom: var(--sp-2);
    padding: 0 0.2rem;
    border: 0;
    background: none;
    color: var(--c-text);
    font-size: max(0.95rem, calc(var(--xl) * 0.76));
    font-weight: 650;
    text-align: left;
    cursor: pointer;
  }
  .all {
    display: inline-flex;
    align-items: center;
    gap: 0.25rem;
    font-size: 0.85em;
    font-weight: 500;
    color: var(--c-text-muted);
  }
  .heading:hover .all {
    color: var(--c-accent);
  }
</style>
