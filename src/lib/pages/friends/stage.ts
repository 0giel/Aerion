// Who stands on the stage of the Friends page, and where: the chosen person and those who
// matter most right now. The rest are tiles under it (FriendTiles.svelte).

/** With more friends than this there is a field to search them. */
export const MANY = 16;

/** How many find room beside each other: an odd number, so that one is in the middle. */
export function stageSize(width: number, rem: number): 1 | 3 | 5 {
  if (width >= 62 * rem) return 5;
  return width >= 34 * rem ? 3 : 1;
}

/**
 * The keys on the stage from left to right. `everyone` comes with the most important first; `urgent`
 * are those who must be seen now (an invitation, a new message, a hosted world).
 * Whoever stood there (`before`) stays, and in the same place: choosing someone moves nobody. Someone
 * new takes the place of one who leaves.
 */
export function onStage(
  everyone: string[],
  chosen: string,
  size: number,
  urgent: string[] = [],
  before: string[] = [],
): string[] {
  const here = before.filter((key) => everyone.includes(key));
  const wanted = [...new Set([chosen, ...urgent, ...here, ...everyone])].slice(0, size);
  const middle = Math.floor(wanted.length / 2);

  const old = before.length === wanted.length ? before : [];
  const places = wanted.map((_, i) => (wanted.includes(old[i]) ? old[i] : undefined));
  // The free places, the nearest to the middle first.
  const free = [...places.keys()]
    .filter((i) => !places[i])
    .sort((a, b) => Math.abs(a - middle) - Math.abs(b - middle));
  wanted.filter((key) => !places.includes(key)).forEach((key, i) => (places[free[i]] = key));
  return places as string[];
}
