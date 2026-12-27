// How the cards of the last places share the room they have on Start.

/** The gap between two cards and the room around them (as in CardShelf), in rem and px. */
const GAP = 0.75;
const AROUND = 6;
/** About how many times wider than tall a card is, and the least it needs for its text, in rem. */
const WIDER = 1.45;
const LEAST = 14;
/** From this height a card shows its picture well enough for two rows; and the tallest, in rem. */
const LOW = 8.5;
const TALL = 24;
/** How much of the next card shows that a row goes on. */
const PEEK = 0.25;

export interface Cards {
  /** A card's width in CSS and its height in px. */
  width: string;
  height: number;
  /** Cards in one row, those out of sight too. */
  perRow: number;
  /** How many are seen whole. */
  seen: number;
}

/** For `count` cards in this room (px); `rem` is the page's in px. */
export function arrangeCards(count: number, room: { width: number; height: number }, rem: number): Cards {
  const gap = GAP * rem;
  const inside = room.height - AROUND;
  const tall = (rows: number) => Math.min(TALL * rem, Math.max(0, (inside - (rows - 1) * gap) / rows));
  const across = (rows: number) => {
    const nice = Math.round((room.width + gap) / (tall(rows) * WIDER + gap));
    const most = Math.floor((room.width - PEEK * LEAST * rem) / (LEAST * rem + gap));
    return Math.max(1, Math.min(nice, most));
  };
  // Two rows only when one can't show them all.
  const rows = tall(2) >= LOW * rem && count > across(1) ? 2 : 1;
  const fits = across(rows);
  const seen = fits * rows;
  const more = count > seen;
  return {
    width: more
      ? `calc((100% - ${fits * GAP}rem) / ${fits + PEEK})`
      : `calc((100% - ${(fits - 1) * GAP}rem) / ${fits})`,
    height: tall(rows),
    perRow: more ? Math.ceil(count / rows) : fits,
    seen,
  };
}
