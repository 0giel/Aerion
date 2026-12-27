import { describe, expect, it } from "vitest";
import { onStage, stageSize } from "./stage";

describe("stageSize", () => {
  it("is odd and follows the width", () => {
    expect([400, 700, 1400].map((w) => stageSize(w, 16))).toEqual([1, 3, 5]);
  });
});

describe("onStage", () => {
  const all = ["a", "b", "c", "d", "e", "f", "g"];

  it("puts the chosen one in the middle and the most important nearest", () => {
    expect(onStage(all, "a", 5)).toEqual(["d", "b", "a", "c", "e"]);
  });
  it("trades places when someone on the stage is chosen", () => {
    expect(onStage(all, "e", 5, ["d", "b", "a", "c", "e"])).toEqual(["d", "b", "e", "c", "a"]);
  });
  it("brings someone from below and keeps the others where they stand", () => {
    expect(onStage(all, "g", 5, ["d", "b", "a", "c", "e"])).toEqual(["d", "b", "g", "c", "a"]);
  });
  it("keeps places when only the order of importance changes", () => {
    const before = ["d", "b", "a", "c", "e"];
    expect(onStage(["e", "d", "c", "b", "a", "f"], "a", 5, before)).toEqual(before);
  });
  it("works with few people and one place", () => {
    expect(onStage(["a"], "a", 5)).toEqual(["a"]);
    expect(onStage(["a", "b"], "a", 5)).toEqual(["b", "a"]);
    expect(onStage(all, "c", 1, ["d", "b", "a", "c", "e"])).toEqual(["c"]);
  });
});
