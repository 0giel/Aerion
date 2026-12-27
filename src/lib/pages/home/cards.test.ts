import { describe, expect, it } from "vitest";
import { arrangeCards } from "./cards";

describe("arrangeCards", () => {
  const room = { width: 840, height: 430 };

  it("puts many cards in two rows", () => {
    const g = arrangeCards(6, room, 16);
    expect(g).toMatchObject({ perRow: 3, seen: 6 });
    expect(g.height).toBeCloseTo((430 - 6 - 12) / 2);
  });

  it("lets both rows go on when there are more", () => {
    const g = arrangeCards(8, room, 16);
    expect(g.perRow).toBe(4);
    expect(g.width).toContain("3.25");
  });

  it("keeps one row for a few cards and in a low window", () => {
    expect(arrangeCards(1, room, 16).perRow).toBe(1);
    expect(arrangeCards(8, { width: 500, height: 150 }, 16).perRow).toBe(8);
  });
});
