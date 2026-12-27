import { describe, expect, it } from "vitest";
import { onStage, stageSize } from "./stage";

describe("stageSize", () => {
  it("is odd and follows the width", () => {
    expect([400, 700, 1400].map((w) => stageSize(w, 16))).toEqual([1, 3, 5]);
  });
});

describe("onStage", () => {
  const all = ["a", "b", "c", "d", "e", "f", "g"];
  const before = ["d", "b", "a", "c", "e"];

  it("starts with the most important in the middle", () => {
    expect(onStage(all, "a", 5)).toEqual(before);
  });
  it("moves nobody when someone on the stage is chosen", () => {
    expect(onStage(all, "e", 5, ["a"], before)).toEqual(before);
  });
  it("gives someone from below the place of the one who leaves", () => {
    const next = onStage(all, "g", 5, ["a", "b"], before);
    expect(next).toEqual(["d", "b", "a", "c", "g"]);
    // And they stay when another is chosen.
    expect(onStage(all, "b", 5, ["a"], next)).toEqual(next);
  });
  it("brings in who matters now, never in place of the chosen one", () => {
    expect(onStage(["f", ...all.filter((k) => k !== "f")], "e", 5, ["f"], before)).toEqual([
      "d",
      "b",
      "a",
      "f",
      "e",
    ]);
  });
  it("works with few people, one place, and someone gone", () => {
    expect(onStage(["a"], "a", 5)).toEqual(["a"]);
    expect(onStage(["a", "b"], "a", 5)).toEqual(["b", "a"]);
    expect(onStage(all, "c", 1, ["a"], before)).toEqual(["c"]);
    expect(onStage(all.slice(1), "b", 5, [], before)).toEqual(["d", "b", "f", "c", "e"]);
  });
});
