import { describe, expect, it } from "vitest";
import { keyOf, PLAIN, tintOf } from "./look";
import { nameSize } from "../../nameSize";

/** A 64x64 skin painted by a function of the pixel. */
function skin(paint: (x: number, y: number) => [number, number, number, number]) {
  const px = new Uint8ClampedArray(64 * 64 * 4);
  for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) px.set(paint(x, y), (y * 64 + x) * 4);
  return px;
}

describe("a skin's colour", () => {
  it("is the colour of the clothes, not of the face", () => {
    const blue = skin((_, y) => (y < 16 ? [230, 170, 140, 255] : y < 32 ? [30, 60, 200, 255] : [0, 0, 0, 0]));
    const tint = tintOf(blue, 64);
    expect(tint.h).toBeGreaterThan(210);
    expect(tint.h).toBeLessThan(250);
    expect(tint.s).toBeGreaterThan(40);
  });
  it("is plain for black and grey clothes", () => {
    expect(
      tintOf(
        skin(() => [40, 40, 40, 255]),
        64,
      ),
    ).toEqual(PLAIN);
    expect(
      tintOf(
        skin(() => [0, 0, 0, 0]),
        64,
      ),
    ).toEqual(PLAIN);
  });
});

describe("a skin's key", () => {
  it("doesn't mind what is under see-through pixels", () => {
    const a = skin((x) => (x < 32 ? [10, 20, 30, 255] : [0, 0, 0, 0]));
    const b = skin((x) => (x < 32 ? [10, 20, 30, 255] : [255, 255, 255, 0]));
    const c = skin((x) => (x < 32 ? [10, 20, 31, 255] : [0, 0, 0, 0]));
    expect(keyOf(a, 64)).toBe(keyOf(b, 64));
    expect(keyOf(a, 64)).not.toBe(keyOf(c, 64));
  });
});

describe("the poster's name", () => {
  const measure = (text: string) => text.length * 0.7;
  it("is as big as the poster lets a short one be", () => {
    expect(nameSize("PvP", 1000, 500, 24, measure)).toBe(170);
  });
  it("gets smaller for a long one, so that no word is broken", () => {
    const size = nameSize("Czerwony kapitan", 500, 500, 24, measure);
    expect(size).toBeLessThan(170);
    expect(size * measure("Czerwony")).toBeLessThanOrEqual(500);
  });
  it("is never too small", () => {
    expect(nameSize("x".repeat(64), 300, 200, 24, measure)).toBe(24);
  });
});
