import { describe, expect, it } from "vitest";
import { frontParts, type SkinPart } from "./skinTexture";

const inside = (p: SkinPart, w: number, h: number) =>
  p.to[0] >= 0 && p.to[1] >= 0 && p.to[0] + p.size[0] <= w && p.to[1] + p.size[1] <= h;

describe("frontParts", () => {
  it("keeps every part on the 16×32 picture", () => {
    for (const slim of [true, false])
      for (const old of [true, false])
        expect(frontParts(slim, old, true).every((p) => inside(p, 16, 32))).toBe(true);
  });

  it("reads an old skin only from its upper half and mirrors the left limbs", () => {
    const parts = frontParts(false, true, false);
    expect(parts.every((p) => p.from[1] + p.size[1] <= 32)).toBe(true);
    expect(parts.filter((p) => p.flip)).toHaveLength(2);
  });

  it("draws slim arms a pixel narrower, touching the body on both sides", () => {
    const arms = frontParts(true, false, false).filter((p) => p.size[0] === 3);
    expect(arms).toHaveLength(4);
    expect(new Set(arms.map((p) => p.to[0]))).toEqual(new Set([1, 12]));
  });
});
