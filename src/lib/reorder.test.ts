import { describe, expect, it } from "vitest";
import { moved } from "./reorder";

describe("moved", () => {
  it("puts an item in another's place", () => {
    expect(moved(["a", "b", "c", "d"], 2, 0)).toEqual(["c", "a", "b", "d"]);
    expect(moved(["a", "b", "c", "d"], 0, 2)).toEqual(["b", "c", "a", "d"]);
  });
  it("leaves the list alone for unknown or equal places", () => {
    expect(moved(["a", "b"], -1, 1)).toEqual(["a", "b"]);
    expect(moved(["a", "b"], 1, 1)).toEqual(["a", "b"]);
  });
});
