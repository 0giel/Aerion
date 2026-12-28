import { describe, expect, it } from "vitest";
import { gaugeEnd, verdictOf } from "./verdict";

const hint = (kind: string, level: string) => ({ kind, level, params: {} });

describe("what the page says about a game", () => {
  it("knows a good game, also with something to know", () => {
    expect(verdictOf({ fpsAvg: 140, hints: [hint("allGood", "ok")] })).toBe("good");
    expect(verdictOf({ fpsAvg: 165, hints: [hint("fpsCapped", "info")] })).toBe("good");
  });

  it("knows what could be better and what is slow", () => {
    expect(verdictOf({ fpsAvg: 140, hints: [hint("stutter", "warn")] })).toBe("better");
    expect(verdictOf({ fpsAvg: null, hints: [hint("systemMemory", "warn")] })).toBe("better");
    expect(verdictOf({ fpsAvg: 22, hints: [hint("allGood", "ok")] })).toBe("slow");
  });

  it("does not judge what it could not measure", () => {
    expect(verdictOf({ fpsAvg: null, hints: [] })).toBe("unknown");
    expect(verdictOf({ fpsAvg: 12, hints: [hint("tooShort", "info")] })).toBe("short");
  });

  it("ends the gauge at a round number", () => {
    expect(gaugeEnd([])).toBe(60);
    expect(gaugeEnd([58, null, 142])).toBe(240);
    expect(gaugeEnd([5000])).toBe(5000);
  });
});
