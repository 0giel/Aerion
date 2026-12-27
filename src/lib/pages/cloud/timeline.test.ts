import { describe, expect, it } from "vitest";
import { labelled, spots } from "./timeline";

describe("copies on the time line", () => {
  it("stand as far apart as their times", () => {
    expect(spots([0, 50, 100], 0.1)).toEqual([0, 0.5, 1]);
    expect(spots([7], 0.1)).toEqual([0.5]);
    expect(spots([], 0.1)).toEqual([]);
  });

  it("are never closer than the gap, and stay on the line", () => {
    const at = spots([0, 1, 2, 1000], 0.1);
    expect(at[1] - at[0]).toBeGreaterThanOrEqual(0.1);
    expect(at[0]).toBe(0);
    expect(at[3]).toBeCloseTo(1);
    // Too many for the gap: evenly.
    const many = spots(Array(21).fill(5) as number[], 0.2);
    expect(many[1] - many[0]).toBeCloseTo(0.05);
    expect(many[20]).toBeCloseTo(1);
  });

  it("have labels where they fit, the chosen one always", () => {
    expect(labelled([0, 0.1, 0.2, 0.3], 0.2, 0)).toEqual([true, false, false, true]);
    expect(labelled([0, 0.5, 1], 0.2, 1)).toEqual([true, true, true]);
  });
});
