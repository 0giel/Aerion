<script lang="ts">
  // All instances as a row of picture cards under the chosen one. The wheel, the arrows and the
  // arrow keys move along it; "All" lays them out in rows instead.
  import { tick } from "svelte";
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

  let row = $state<HTMLElement>();
  let width = $state(0);

  /** What tells instances of the same name apart: where the player was last in each. */
  function about(inst: Instance): string {
    if (app.running[inst.id]) return t("instancePanel.inGame");
    const last = places.of(inst.id)[0];
    if (last) return `${last.name} · ${formatRelative(last.lastPlayed)}`;
    return inst.lastPlayed ? `${inst.gameVersion} · ${formatRelative(inst.lastPlayed)}` : inst.gameVersion;
  }

  function look() {
    if (!row) return;
    const end = row.scrollWidth - row.clientWidth;
    moves = { back: row.scrollLeft > 4, on: row.scrollLeft < end - 4 };
  }
  $effect(() => {
    void [width, spread];
    void [chosen, ...list];
    // The chosen card stays in sight, also after a search or another order.
    void tick().then(() => {
      row?.querySelector(".chosen")?.scrollIntoView({ block: "nearest", inline: "nearest" });
      look();
    });
  });

  /** Moves by almost a whole view, so the last card seen stays as a hold for the eye. */
  export function move(way: 1 | -1) {
    row?.scrollBy({ left: way * row.clientWidth * 0.8, behavior: "smooth" });
  }
  function onwheel(e: WheelEvent) {
    if (!row || spread || !e.deltaY || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return;
    row.scrollLeft += e.deltaMode === WheelEvent.DOM_DELTA_PIXEL ? e.deltaY : e.deltaY * 40;
  }
  async function onkeydown(e: KeyboardEvent) {
    const way = e.key === "ArrowRight" ? 1 : e.key === "ArrowLeft" ? -1 : 0;
    const next = way && list[list.findIndex((i) => i.id === chosen) + way];
    if (!next) return;
    e.preventDefault();
    onchoose(next.id);
    await tick();
    row?.querySelector<HTMLElement>(".chosen .pick")?.focus({ preventScroll: true });
  }
</script>

{#if list.length}
  <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
  <ul
    class:spread
    class:back={moves.back && !spread}
    class:on={moves.on && !spread}
    bind:this={row}
    bind:clientWidth={width}
    onscroll={look}
    {onwheel}
    {onkeydown}
  >
    {#each list as inst (inst.id)}
      <li>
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
      </li>
    {/each}
  </ul>
{:else}
  <p class="none">{t("instances.noResults")}</p>
{/if}

<style>
  ul,
  .none {
    margin: 0;
    /* Room for the chosen card's frame, which the row would cut off. */
    padding: 3px;
  }
  ul {
    --card-h: clamp(5rem, 14vh, 8rem);
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 12.5rem;
    grid-template-rows: var(--card-h);
    gap: 0.75rem;
    overflow: auto hidden;
    /* Clear of the faded ends. */
    scroll-padding-inline: 4rem;
    list-style: none;
    scrollbar-width: none;
  }
  /* The row fades out where it goes on. */
  .back {
    mask-image: linear-gradient(90deg, transparent, #000 4rem);
  }
  .on {
    mask-image: linear-gradient(270deg, transparent, #000 4rem);
  }
  .back.on {
    mask-image: linear-gradient(90deg, transparent, #000 4rem calc(100% - 4rem), transparent);
  }
  .spread {
    grid-auto-flow: row;
    grid-template-columns: repeat(auto-fill, minmax(12.5rem, 1fr));
    grid-template-rows: none;
    grid-auto-rows: var(--card-h);
    overflow: visible;
  }
  .none {
    min-height: clamp(5rem, 14vh, 8rem);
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
