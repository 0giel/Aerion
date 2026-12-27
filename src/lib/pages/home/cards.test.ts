import { describe, expect, it } from "vitest";
import { cardsInRow, withChosen } from "./cards";

describe("cardsInRow", () => {
  it("fits as many whole cards as there is room for", () => {
    expect(cardsInRow({ width: 840, height: 177 }, 16)).toBe(4);
    expect(cardsInRow({ width: 450, height: 126 }, 16)).toBe(2);
  });

  it("always has one", () => {
    expect(cardsInRow({ width: 0, height: 0 }, 16)).toBe(1);
  });
});

describe("withChosen", () => {
  const list = ["a", "b", "c", "d"].map((key) => ({ key }));
  const keys = (count: number, chosen?: string) => withChosen(list, count, chosen).map((x) => x.key);

  it("takes the first ones", () => {
    expect(keys(3, "b")).toEqual(["a", "b", "c"]);
    expect(keys(3)).toEqual(["a", "b", "c"]);
  });

  it("gives the last spot to a chosen one from further on", () => {
    expect(keys(2, "d")).toEqual(["a", "d"]);
  });

  it("shows all when they fit", () => {
    expect(keys(9, "d")).toEqual(["a", "b", "c", "d"]);
  });
});
