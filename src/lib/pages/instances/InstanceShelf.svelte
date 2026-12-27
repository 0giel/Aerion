<script lang="ts">
  // All instances as a row of picture cards under the chosen one; "All" lays them out in rows.
  import CardShelf from "../../components/CardShelf.svelte";
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import type { Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let {
    list,
    chosen,
    spread,
    moves = $bindable(),
    onchoose,
    onmenu,
  }: {
    list: Instance[];
    chosen: string | undefined;
    /** In rows, all of them, instead of one row that moves. */
    spread: boolean;
    /** Whether there is more of the row to the left and to the right. */
    moves: { back: boolean; on: boolean };
    onchoose: (id: string) => void;
    onmenu: (e: MouseEvent, inst: Instance) => void;
  } = $props();

  let row = $state<CardShelf<Instance>>();

  /** What tells instances of the same name apart: where the player was last in each. */
  function about(inst: Instance): string {
    if (app.running[inst.id]) return t("instancePanel.inGame");
    const last = places.of(inst.id)[0];
    if (last) return `${last.name} · ${formatRelative(last.lastPlayed)}`;
    return inst.lastPlayed ? `${inst.gameVersion} · ${formatRelative(inst.lastPlayed)}` : inst.gameVersion;
  }

  /** Moves the row by almost a whole view. */
  export const move = (way: 1 | -1) => row?.move(way);
</script>

{#if list.length}
  <div class="cards">
    <CardShelf
      bind:this={row}
      bind:moves
      items={list}
      keyOf={(inst) => inst.id}
      {chosen}
      {spread}
      onchoose={(inst) => onchoose(inst.id)}
    >
      {#snippet card(inst)}
        <PictureCard
          {inst}
          picture={places.picture(inst, null, true)}
          name={inst.name}
          about={about(inst)}
          chosen={inst.id === chosen}
          running={!!app.running[inst.id]}
          busy={app.isBusy(inst.id) && !app.running[inst.id]}
          onpick={() => onchoose(inst.id)}
          onopen={() => router.go("instance", { id: inst.id })}
          onplay={() => (app.running[inst.id] ? app.stop(inst.id) : app.launch(inst.id))}
          oncontextmenu={(e) => (onchoose(inst.id), onmenu(e, inst))}
        >
          {#snippet mark()}
            <span class="marks">
              {#if inst.icon}<InstanceIcon
                  name={inst.name}
                  loader={inst.loader}
                  icon={inst.icon}
                  id={inst.id}
                  size={28}
                />{/if}
              {#if inst.favorite}<span class="chip-s star"><Icon name="star" size={12} /></span>{/if}
              {#if app.contentUpdates[inst.id]}<span
                  class="chip-s updates"
                  title={t("instances.modUpdates", { n: app.contentUpdates[inst.id] })}
                  ><Icon name="arrowUp" size={12} />{app.contentUpdates[inst.id]}</span
                >{/if}
            </span>
          {/snippet}
        </PictureCard>
      {/snippet}
    </CardShelf>
  </div>
{:else}
  <p class="none">{t("instances.noResults")}</p>
{/if}

<style>
  .cards {
    min-width: 0;
    --card-w: 12.5rem;
    --card-h: clamp(5rem, 14vh, 8rem);
  }
  .none {
    min-height: clamp(5rem, 14vh, 8rem);
    margin: 0;
    padding: 3px;
    color: var(--c-text-muted);
  }
  .marks {
    display: flex;
    align-items: center;
    gap: 0.35rem;
  }
  .chip-s {
    display: inline-flex;
    align-items: center;
    gap: 0.15rem;
    height: 1.5rem;
    padding: 0 0.45rem;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-bg) 80%, transparent);
    font-size: 0.8rem;
    font-weight: 600;
  }
  .updates {
    color: var(--c-success);
  }
  .star {
    color: var(--c-warning);
  }
  .star :global(svg) {
    fill: currentColor;
  }
</style>
