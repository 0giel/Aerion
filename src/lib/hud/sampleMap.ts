// A made-up piece of land for the minimap's sample: water, sand, grass, trees and rock in blocks.

const SIZE = 40;
/** How high the land is at a block; a few waves over each other. */
const height = (x: number, y: number) =>
  Math.sin(x * 0.31 + 1.3) + Math.sin(y * 0.27 + 0.4) + 1.2 * Math.sin((x + y) * 0.17);

/** From the lowest: below this height it has this colour. */
const LAND: [below: number, rgb: [number, number, number]][] = [
  [-1.05, [46, 98, 190]],
  [-0.75, [214, 200, 140]],
  [1.1, [86, 142, 58]],
  [1.9, [54, 106, 42]],
  [Infinity, [128, 128, 128]],
];

let drawn: string | undefined;
export function sampleMap(): string {
  if (drawn) return drawn;
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = SIZE;
  const pen = canvas.getContext("2d")!;
  for (let x = 0; x < SIZE; x++)
    for (let y = 0; y < SIZE; y++) {
      const [, rgb] = LAND.find(([below]) => height(x, y) < below)!;
      // Blocks of one kind differ a little, as on the game's map.
      const lighter = ((x * 7 + y * 13) % 5) * 3;
      pen.fillStyle = `rgb(${rgb.map((c) => c + lighter).join(" ")})`;
      pen.fillRect(x, y, 1, 1);
    }
  return (drawn = canvas.toDataURL());
}
