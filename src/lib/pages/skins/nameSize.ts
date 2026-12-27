// How big the poster's name can be: as big as fits in one line or two.

/** The biggest letters: a share of the poster's height, for one line and for two. */
const [ONE_LINE, TWO_LINES] = [0.34, 0.23];

/** How wide a text is, in the size of its letters. */
export type Measure = (text: string) => number;

/** How many lines a name takes when a line has room for so much, broken only between words. */
function linesOf(words: string[], room: number, measure: Measure): number {
  let lines = 1;
  let line = "";
  for (const word of words) {
    const longer = line ? `${line} ${word}` : word;
    if (line && measure(longer) > room) [lines, line] = [lines + 1, word];
    else line = longer;
  }
  return lines;
}

/** The size of the letters in pixels, for a name in `width` x `height` pixels, never under `least`. */
export function nameSize(
  name: string,
  width: number,
  height: number,
  least: number,
  measure: Measure,
): number {
  const words = name.trim().split(/\s+/);
  const one = Math.min(height * ONE_LINE, width / measure(words.join(" ")));
  let two = Math.min(height * TWO_LINES, width / Math.max(...words.map(measure)));
  while (two > least && linesOf(words, width / two, measure) > 2) two *= 0.94;
  return Math.max(least, one, two);
}
