// Where the copies of a world stand on its time line.

/** A place from 0 to 1 for each time (the earliest first), as far apart as the times are, but never
 *  closer than `gap`, so each can be hit and read. */
export function spots(times: number[], gap: number): number[] {
  const n = times.length;
  if (n < 2) return times.map(() => 0.5);
  const least = Math.min(gap, 1 / (n - 1));
  const [first, last] = [times[0], times[n - 1]];
  const left = 1 - (n - 1) * least;
  return times.map((time, i) => {
    const at = last > first ? (time - first) / (last - first) : i / (n - 1);
    return i * least + at * left;
  });
}

/** Which of `spots` have room for a label of this width (in the same measure): the chosen one
 *  always, then the newest and as many before it as fit. */
export function labelled(at: number[], width: number, chosen: number): boolean[] {
  const shown = at.map((_, i) => i === chosen);
  const free = (i: number) => at.every((x, j) => !shown[j] || Math.abs(x - at[i]) >= width * 0.98);
  for (let i = at.length - 1; i >= 0; i--) if (!shown[i] && free(i)) shown[i] = true;
  return shown;
}
