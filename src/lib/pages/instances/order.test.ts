import { describe, expect, it } from "vitest";
import type { Instance } from "../../api";
import { arrange, groupsOf, type Filter } from "./order";

const instance = (id: string, more: Partial<Instance> = {}) =>
  ({
    id,
    name: id,
    gameVersion: "26.4",
    loader: "fabric",
    group: null,
    tags: [],
    favorite: false,
    lastPlayed: null,
    createdAt: 0,
    ...more,
  }) as unknown as Instance;
const all: Filter = { query: "", sort: "recent", group: null, favoritesOnly: false };
const names = (list: Instance[]) => list.map((i) => i.id);

describe("the instances' order", () => {
  const old = instance("Świat łąk", { lastPlayed: 1, gameVersion: "1.21.11", group: "Dom" });
  const fresh = instance("PvP", { lastPlayed: 9, gameVersion: "26.3" });
  const fav = instance("Budowa", { favorite: true, createdAt: 5 });
  const list = [old, fresh, fav];

  it("keeps favourites in front, then follows the chosen order", () => {
    expect(names(arrange(list, all))).toEqual(["Budowa", "PvP", "Świat łąk"]);
    expect(names(arrange(list, { ...all, sort: "version" }))).toEqual(["Budowa", "PvP", "Świat łąk"]);
    expect(names(list)).toEqual(["Świat łąk", "PvP", "Budowa"]);
  });

  it("finds by name without marks, by version and by other words", () => {
    expect(names(arrange(list, { ...all, query: "swiat lak" }))).toEqual(["Świat łąk"]);
    expect(names(arrange(list, { ...all, query: "1.21" }))).toEqual(["Świat łąk"]);
    const worlds = (id: string) => (id === "PvP" ? "Arena" : "");
    expect(names(arrange(list, { ...all, query: "arena" }, worlds))).toEqual(["PvP"]);
  });

  it("narrows to a group or to favourites", () => {
    expect(names(arrange(list, { ...all, group: "Dom" }))).toEqual(["Świat łąk"]);
    expect(names(arrange(list, { ...all, favoritesOnly: true }))).toEqual(["Budowa"]);
    expect(groupsOf(list)).toEqual(["Dom"]);
  });
});
