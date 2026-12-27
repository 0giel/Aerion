// Which instances stand as cards on Start: only as many as fit whole in one row.

/** The gap between two cards (as in CardShelf), and the least a card needs for its text, in rem. */
const GAP = 0.75;
const LEAST = 12;
/** A card is at least so many times wider than tall. */
const WIDER = 1.04;

/** How many cards of this height fit whole in a row; sizes in px, `rem` is the page's. */
export function cardsInRow(room: { width: number; height: number }, rem: number): number {
  const least = Math.max(LEAST * rem, room.height * WIDER);
  return Math.max(1, Math.floor((room.width + GAP * rem) / (least + GAP * rem)));
}

/** The width in CSS with which `count` cards fill the row. */
export const cardWidth = (count: number) => `calc((100% - ${(count - 1) * GAP}rem) / ${count})`;

/** The first `count` of the list. The chosen one is always there: when it stands further on, it
 *  takes the last spot. */
export function withChosen<T extends { key: string }>(list: T[], count: number, chosen?: string): T[] {
  const at = list.findIndex((x) => x.key === chosen);
  return at < count ? list.slice(0, count) : [...list.slice(0, count - 1), list[at]];
}
