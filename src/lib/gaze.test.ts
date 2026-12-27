import { describe, expect, it } from "vitest";
import { aimAt, gaze } from "./gaze";

describe("gaze", () => {
  const head = { x: 1000, y: 300 };
  /** Which way the face points in the end. */
  const faces = (cursor: { x: number; y: number }, yaw: number, turned = false) => {
    const g = gaze(aimAt(cursor, head), yaw, 0, turned);
    return yaw + g.lean + g.yaw;
  };

  it("faces the cursor as far as the neck goes", () => {
    const left = { x: 700, y: 300 };
    expect(faces(left, -32)).toBeCloseTo(aimAt(left, head).x);
    expect(faces(left, 28)).toBeLessThan(-20);
  });

  it("looks up and down", () => {
    expect(gaze(aimAt({ x: 1000, y: 0 }, head), 0, 0, false).pitch).toBeGreaterThan(0);
    expect(gaze(aimAt({ x: 1000, y: 900 }, head), 0, 0, false).pitch).toBeLessThan(0);
  });

  it("turns to a cursor far to the side instead of giving up", () => {
    expect(faces({ x: 3000, y: 300 }, -32)).toBeGreaterThan(30);
  });

  it("leaves a model turned by hand as it stands", () => {
    expect(gaze({ x: 40, y: 0 }, 10, 0, true).lean).toBe(0);
    expect(gaze({ x: 0, y: 0 }, 170, 0, true)).toEqual({ yaw: 0, pitch: 0, lean: 0 });
  });

  it("looks straight ahead without a cursor", () => {
    expect(gaze(null, -32, -8, false)).toEqual({ yaw: 0, pitch: 0, lean: 0 });
  });
});
