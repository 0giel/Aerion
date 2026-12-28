import { describe, expect, it } from "vitest";
import { columns, screenWidth, share, snap, type Stood } from "./place";

const box = (x: number, y: number, w = 40, h = 10, leader: string | null = null): Stood => ({
  leader,
  gap: 2,
  rect: { x, y, w, h },
  at: { x, y },
});

describe("snap", () => {
  it("goes to the nearest line by its start, middle or end", () => {
    expect(snap(3, 20, [0, 100])).toEqual([0, 0]);
    expect(snap(83, 20, [0, 100])).toEqual([80, 100]);
    expect(snap(88, 20, [0, 100])).toEqual([90, 100]);
  });
  it("stays when no line is close", () => {
    expect(snap(40, 20, [0, 100])).toEqual([40, null]);
  });
});

describe("share", () => {
  it("is a part of the free room, never outside it", () => {
    expect([share(50, 200), share(-5, 200), share(900, 200), share(5, 0)]).toEqual([250, 0, 1000, 1000]);
  });
});

describe("columns", () => {
  it("puts a module under its leader, at the side the leader stands at", () => {
    expect(columns({ a: box(0, 0), b: box(0, 0, 20, 10, "a") }, 300, 150)).toEqual({
      b: { left: 0, top: 12 },
    });
    expect(columns({ a: box(260, 0), b: box(0, 0, 20, 10, "a") }, 300, 150).b).toEqual({
      left: 280,
      top: 12,
    });
  });
  it("grows upwards low on the screen", () => {
    expect(columns({ a: box(0, 140), b: box(0, 0, 20, 10, "a") }, 300, 150).b).toEqual({ left: 0, top: 128 });
  });
  it("moves up when the module above is switched off", () => {
    const off: Stood = { ...box(0, 0), rect: undefined };
    expect(columns({ a: off, b: box(9, 9, 20, 10, "a") }, 300, 150).b).toEqual({ left: 0, top: 0 });
  });
  it("ends on a loop", () => {
    const loop = { a: box(0, 0, 40, 10, "b"), b: box(0, 0, 40, 10, "a") };
    expect(Object.keys(columns(loop, 300, 150)).length).toBeGreaterThan(0);
  });
});

describe("screenWidth", () => {
  it("is held by the height in a wide window and by the settings in a narrow one", () => {
    expect(screenWidth({ w: 3000, h: 600 }, 100, 400, 10)).toBeCloseTo((490 * 16) / 9);
    expect(screenWidth({ w: 1000, h: 900 }, 100, 400, 10)).toBe(590);
  });
});
