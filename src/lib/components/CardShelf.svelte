<script lang="ts" generics="T">
  // A row of cards, or two, that goes on past its edge: the wheel, the arrow keys and two round buttons move
  // along it, and it fades out where there is more. The size of a card comes from outside:
  // `--card-w` and `--card-h`.
  import { tick, type Snippet } from "svelte";
  import Icon from "./Icon.svelte";
  import { t } from "../i18n/index.svelte";
  import { enter } from "../motion";

  let {
    items,
    keyOf,
    chosen,
    onchoose,
    card,
    end,
    perRow = Infinity,
  }: {
    items: T[];
    keyOf: (item: T) => string;
    /** The key of the chosen one; its card has the class `chosen`. */
    chosen: string | undefined;
    /** The arrow keys went to another card. */
    onchoose: (item: T) => void;
    card: Snippet<[T]>;
    /** Something after the last card. */
    end?: Snippet;
    /** After so many cards the next row begins. */
    perRow?: number;
  } = $props();

  let row = $state<HTMLElement>();
  let width = $state(0);
  let height = $state(0);
  /** Whether there is more of the row to the left and to the right. */
  let moves = $state({ back: false, on: false });

  const place = (n: number) =>
    perRow === Infinity ? "" : `grid-area: ${Math.floor(n / perRow) + 1} / ${(n % perRow) + 1}`;

  function look() {
    if (!row) return;
    const last = row.scrollWidth - row.clientWidth;
    moves = { back: row.scrollLeft > 4, on: row.scrollLeft < last - 4 };
  }
  $effect(() => {
    // Cards of another size stand elsewhere.
    void [width, height, perRow];
    void [chosen, ...items];
    // The chosen card stays in sight, also after a search or another order.
    void tick().then(() => {
      reveal(row?.querySelector(".chosen")?.closest("li"));
      look();
    });
  });

  /** Brings a card into sight, clear of the faded ends. Not `scrollIntoView`: that goes by where the
   *  card is drawn, and a card that is just coming in is drawn beside its place. */
  function reveal(card: HTMLElement | null | undefined) {
    if (!row || !card) return;
    const clear = parseFloat(getComputedStyle(row).scrollPaddingInlineStart) || 0;
    const most = card.offsetLeft - clear;
    const least = card.offsetLeft + card.offsetWidth + clear - row.clientWidth;
    if (row.scrollLeft > most) row.scrollLeft = most;
    else if (row.scrollLeft < least) row.scrollLeft = least;
  }

  /** Moves by almost a whole view, so the last card seen stays as a hold for the eye. */
  function move(way: 1 | -1) {
    row?.scrollBy({ left: way * row.clientWidth * 0.8, behavior: "smooth" });
  }
  function onwheel(e: WheelEvent) {
    if (!row || !e.deltaY || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return;
    row.scrollLeft += e.deltaMode === WheelEvent.DOM_DELTA_PIXEL ? e.deltaY : e.deltaY * 40;
  }
  async function onkeydown(e: KeyboardEvent) {
    const way = e.key === "ArrowRight" ? 1 : e.key === "ArrowLeft" ? -1 : 0;
    const next = way && items[items.findIndex((i) => keyOf(i) === chosen) + way];
    if (!next) return;
    e.preventDefault();
    onchoose(next);
    await tick();
    row?.querySelector<HTMLElement>(".chosen .pick")?.focus({ preventScroll: true });
  }
</script>

<div class="shelf">
  <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
  <ul
    class:back={moves.back}
    class:on={moves.on}
    bind:this={row}
    bind:clientWidth={width}
    bind:clientHeight={height}
    onscroll={look}
    {onwheel}
    {onkeydown}
  >
    {#each items as item, n (keyOf(item))}
      <li style={place(n)} {@attach enter({ at: n + 1, y: 18 })}>{@render card(item)}</li>
    {/each}
    {#if end}<li style={place(items.length)}>{@render end()}</li>{/if}
  </ul>
  {#if moves.back}
    <button class="arrow left" aria-label={t("common.back")} onclick={() => move(-1)}
      ><Icon name="chevronLeft" size={18} /></button
    >
  {/if}
  {#if moves.on}
    <button class="arrow right" aria-label={t("common.next")} onclick={() => move(1)}
      ><Icon name="chevronRight" size={18} /></button
    >
  {/if}
</div>

<style>
  .shelf {
    position: relative;
    min-width: 0;
  }
  ul {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: var(--card-w);
    grid-auto-rows: var(--card-h);
    gap: 0.75rem;
    margin: 0;
    /* Room for the chosen card's frame, which the row would cut off. */
    padding: 3px;
    overflow: auto hidden;
    /* Clear of the faded ends. */
    scroll-padding-inline: 4rem;
    list-style: none;
    scrollbar-width: none;
  }
  li {
    min-width: 0;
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
  .arrow {
    position: absolute;
    top: 50%;
    display: grid;
    place-items: center;
    width: 2.4rem;
    height: 2.4rem;
    border: 0;
    border-radius: 999px;
    background: var(--c-surface);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 16%, transparent);
    color: var(--c-text);
    cursor: pointer;
    transform: translateY(-50%);
  }
  :global(:root[data-cards="block"]) .arrow {
    border-radius: var(--r-md);
  }
  .arrow:hover {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .left {
    left: 0;
  }
  .right {
    right: 0;
  }
</style>
