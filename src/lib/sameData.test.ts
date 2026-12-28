import { expect, it } from "vitest";
import { sameData } from "./sameData";

it("compares what is said, not how it is written", () => {
  expect(sameData({ a: 1, b: { c: [1, 2] } }, { b: { c: [1, 2] }, a: 1 })).toBe(true);
  expect(sameData({ a: 1, b: null }, { a: 1 })).toBe(true);
  expect(sameData({ a: 1 }, { a: 2 })).toBe(false);
  expect(sameData([1, 2], [2, 1])).toBe(false);
  expect(sameData({ a: "1" }, { a: 1 })).toBe(false);
  expect(sameData([], {})).toBe(false);
});
