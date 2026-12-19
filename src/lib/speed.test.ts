import { describe, expect, it } from "vitest";
import { Meter, formatLeft, secondsLeft } from "./speed";

const t = (key: string, vars?: Record<string, number>) => `${key}${vars ? JSON.stringify(vars) : ""}`;

describe("speed", () => {
  it("measures over the last seconds, only once long enough", () => {
    const m = new Meter();
    m.push(0, 0);
    m.push(1000, 1_000_000);
    expect(m.rate(1000)).toBeNull();
    m.push(2000, 2_000_000);
    expect(m.rate(2000)).toBeCloseTo(1_000_000);
    // A slow start is forgotten after the window.
    for (let s = 3; s <= 12; s++) m.push(s * 1000, 2_000_000 + (s - 2) * 4_000_000);
    expect(m.rate(12_000)).toBeCloseTo(4_000_000, -3);
  });

  it("falls while nothing comes, then stops, and starts again after bytes are taken back", () => {
    const m = new Meter();
    m.push(0, 0);
    m.push(2000, 2_000_000);
    expect(m.rate(4000)!).toBeLessThan(1_000_000);
    expect(m.rate(20_000)).toBeNull();
    m.push(21_000, 500_000);
    expect(m.rate(21_500)).toBeNull();
  });

  it("tells the time left", () => {
    expect(secondsLeft(0, 100, 10)).toBe(10);
    expect(secondsLeft(100, 100, 10)).toBeNull();
    expect(secondsLeft(0, 100, null)).toBeNull();
    expect(formatLeft(5, t)).toBe("tasks.left.moment");
    expect(formatLeft(42, t)).toBe('tasks.left.secs{"n":40}');
    expect(formatLeft(61, t)).toBe('tasks.left.mins{"n":2}');
    expect(formatLeft(3600 + 125, t)).toBe('tasks.left.hours{"h":1,"m":3}');
    expect(formatLeft(7190, t)).toBe('tasks.left.hours{"h":2,"m":0}');
  });
});
