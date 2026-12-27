import { describe, expect, it } from "vitest";
import type { Instance } from "../../api";
import type { Place } from "../../bindings";
import { around, firstTarget, hasTwin, instanceTargets, recentTargets } from "./targets";

const instance = (id: string, lastPlayed: number | null = null, more: Partial<Instance> = {}) =>
  ({ id, name: id, lastPlayed, favorite: false, banner: null, ...more }) as Instance;
const place = (instanceId: string, name: string, lastPlayed: number): Place => ({
  instanceId,
  kind: "world",
  key: name,
  name,
  lastPlayed,
  view: null,
});

describe("start page targets", () => {
  const a = instance("A", 100);
  const b = instance("B", 300);
  const fresh = instance("Fresh");

  it("puts places and place-less instances in one list, the newest first", () => {
    const list = recentTargets([a, b, fresh], [place("A", "Las", 90), place("A", "Dom", 400)], 5);
    expect(list.map((x) => x.name)).toEqual(["Dom", "B", "Las"]);
    expect(recentTargets([a, b], [place("A", "Las", 90)], 1).map((x) => x.name)).toEqual(["B"]);
  });

  it("leaves out places of a deleted instance", () => {
    expect(recentTargets([a], [place("Gone", "Las", 90)], 5).map((x) => x.name)).toEqual(["A"]);
  });

  it("starts with the last used instance: its newest place, or itself when it is new", () => {
    const recent = recentTargets([a, b], [place("A", "Las", 90), place("B", "Dom", 400)], 5);
    expect(firstTarget(recent, a)?.name).toBe("Las");
    expect(firstTarget(recent, fresh)).toMatchObject({ name: "Fresh", place: null });
    expect(firstTarget(recent, null)?.name).toBe("Dom");
    expect(firstTarget([], null)).toBeNull();
  });

  it("shows favourites first among instances", () => {
    const list = instanceTargets([a, instance("Fav", 1, { favorite: true })]);
    expect(list.map((x) => x.name)).toEqual(["Fav", "A"]);
  });

  it("shows a server once, where it was played last", () => {
    const server = (id: string, at: number): Place => ({
      ...place(id, "Serwer", at),
      kind: "server",
      key: id === "A" ? "MC.example.org" : "mc.example.org",
    });
    const list = recentTargets([a, b], [server("A", 5), server("B", 7), place("A", "Las", 6)], 5);
    expect(list.map((x) => [x.name, x.instance.id])).toEqual([
      ["Serwer", "B"],
      ["Las", "A"],
    ]);
  });

  it("tells apart places of the same name", () => {
    const list = recentTargets([a, b], [place("A", "Las", 1), place("B", "Las", 2), place("B", "Dom", 3)], 5);
    expect(list.map((x) => hasTwin(list, x))).toEqual([false, true, true]);
  });

  it("shows the part of a long list around the chosen entry", () => {
    const n = [0, 1, 2, 3, 4, 5, 6, 7];
    expect(around(n, 0, 5)).toEqual({ from: 0, items: [0, 1, 2, 3, 4] });
    expect(around(n, 4, 5)).toEqual({ from: 2, items: [2, 3, 4, 5, 6] });
    expect(around(n, 7, 5)).toEqual({ from: 3, items: [3, 4, 5, 6, 7] });
    expect(around([1, 2], 1, 5)).toEqual({ from: 0, items: [1, 2] });
  });
});
