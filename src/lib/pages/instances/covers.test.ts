import { describe, expect, it } from "vitest";
import type { Place } from "../../bindings";
import { coverSize, coverTitle } from "./covers";

describe("coverSize", () => {
  const room = { width: 2000, height: 600, window: 900 };

  it("keeps the shape of a few covers", () => {
    const { width, height } = coverSize(3, room, 16);
    expect(height).toBe(522);
    expect(width).toBeCloseTo(522 / 1.62);
  });

  it("shows a part of the next one when there are more", () => {
    const { width } = coverSize(50, room, 16);
    const seen = (2000 + 12) / (width + 12);
    expect(seen % 1).toBeGreaterThan(0.2);
    expect(seen % 1).toBeLessThan(0.5);
  });

  it("leaves room for the text in a low window", () => {
    expect(coverSize(5, { width: 860, height: 160, window: 600 }, 16)).toEqual({ width: 152, height: 160 });
  });
});

describe("coverTitle", () => {
  const world = { name: "New World" } as Place;

  it("is the last world when the name only repeats the version", () => {
    expect(coverTitle({ name: "Aerion 26.3", gameVersion: "26.3" }, world)).toEqual({
      text: "New World",
      place: true,
    });
    expect(coverTitle({ name: "Horizon 26.3", gameVersion: "26.3" }, undefined).text).toBe("Horizon");
    expect(coverTitle({ name: "26.4.1", gameVersion: "26.4.1" }, undefined).text).toBe("26.4.1");
  });

  it("is the player's own name for it", () => {
    expect(coverTitle({ name: "Survival", gameVersion: "26.3" }, world)).toEqual({
      text: "Survival",
      place: false,
    });
  });
});
