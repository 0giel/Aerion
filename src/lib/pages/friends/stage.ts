// Who stands on the stage of the Friends page, and where: the chosen person in the middle, those
// who matter most right now beside them. The rest are tiles under it (FriendTiles.svelte).

/** With more friends than this there is a field to search them. */
export const MANY = 16;

/** How many find room beside each other: an odd number, so that one is in the middle. */
export function stageSize(width: number, rem: number): 1 | 3 | 5 {
  if (width >= 62 * rem) return 5;
  return width >= 34 * rem ? 3 : 1;
}

/**
 * The keys on the stage from left to right. `everyone` comes with the most important first.
 * Whoever stood there (`before`) keeps their place; only the chosen one trades theirs for the middle.
 */
export function onStage(everyone: string[], chosen: string, size: number, before: string[] = []): string[] {
  const others = everyone.filter((k) => k !== chosen).slice(0, size - 1);
  const wanted = [chosen, ...others];
  const count = wanted.length;
  const middle = Math.floor(count / 2);
  const places: (string | undefined)[] = Array.from({ length: count });

  // Someone chosen on the stage trades places with the one in the middle.
  const old = before.length === count ? [...before] : [];
  const from = old.indexOf(chosen);
  if (from >= 0) [old[from], old[middle]] = [old[middle], old[from]];
  old.forEach((key, i) => {
    if (i !== middle && others.includes(key)) places[i] = key;
  });
  places[middle] = chosen;

  // The free places go to the others, the nearest to the middle first.
  const free = [...places.keys()]
    .filter((i) => !places[i])
    .sort((a, b) => Math.abs(a - middle) - Math.abs(b - middle));
  others.filter((k) => !places.includes(k)).forEach((key, i) => (places[free[i]] = key));
  return places as string[];
}
