import { describe, expect, it } from "vitest";
import { against } from "./drift";

describe("against", () => {
  const window = { w: 1000, h: 500 };

  it("rests in the middle", () => {
    expect(against({ x: 500, y: 250 }, window)).toEqual({ x: 0, y: 0 });
  });

  it("goes the other way than the mouse", () => {
    expect(against({ x: 0, y: 500 }, window)).toEqual({ x: 1, y: -1 });
  });

  it("goes no further when the mouse is dragged out of the window", () => {
    expect(against({ x: 5000, y: -900 }, window)).toEqual({ x: -1, y: 1 });
  });
});
