import { describe, expect, it, vi } from "vitest";
import type { SavedServer_Serialize, WorldInfo } from "../../bindings";

const commands = vi.hoisted(() => ({
  listWorlds: vi.fn(),
  listServers: vi.fn(),
  listScreenshots: vi.fn(),
  listContent: vi.fn(),
}));
vi.mock("../../api", () => ({ commands, worldIconUrl: (id: string, f: string) => `icon:${id}/${f}` }));
import { cardsFor, columnsFor, lately, serverPlaces, worldPlaces, type Lately } from "./lately";

const world = (folder: string, lastPlayed: number) =>
  ({ folder, name: folder.toUpperCase(), lastPlayed, hasIcon: folder === "a" }) as WorldInfo;
const server = (address: string) => ({ address, name: address, icon: null }) as SavedServer_Serialize;

/** So many of each. */
const some = (worlds: number, servers: number, shots: number) =>
  ({ id: "i", worlds: Array(worlds), servers: Array(servers), shots: Array(shots), mods: 0 }) as Lately;

describe("cardsFor", () => {
  it("gives every part a place in one row of a wide window", () => {
    expect(columnsFor(130)).toBe(4);
    expect(cardsFor(4, some(2, 3, 1))).toEqual({ worlds: 2, shots: 1 });
    expect(cardsFor(4, some(4, 1, 4))).toEqual({ worlds: 2, shots: 1 });
    expect(cardsFor(4, some(4, 0, 0))).toEqual({ worlds: 4, shots: 0 });
  });

  it("fills the places nothing else needs with pictures", () => {
    expect(cardsFor(4, some(1, 1, 4))).toEqual({ worlds: 1, shots: 2 });
    expect(cardsFor(4, some(0, 0, 4))).toEqual({ worlds: 0, shots: 4 });
  });

  it("keeps two worlds in a narrow window and puts the rest below", () => {
    expect(columnsFor(67)).toBe(3);
    expect(cardsFor(3, some(4, 1, 4))).toEqual({ worlds: 2, shots: 3 });
    expect(columnsFor(43)).toBe(2);
    expect(cardsFor(2, some(4, 1, 4))).toEqual({ worlds: 2, shots: 1 });
    expect(cardsFor(2, some(1, 1, 4))).toEqual({ worlds: 1, shots: 2 });
  });
});

describe("lately", () => {
  it("lists the newest worlds first and starts the game in the world's folder, not its name", () => {
    const list = worldPlaces("i", [world("a", 1), world("b", 9), world("c", 5)], 2);
    expect(list.map((p) => p.into)).toEqual([{ world: "b" }, { world: "c" }]);
    expect(worldPlaces("i", [world("a", 1)], 2)[0].icon).toBe("icon:i/a");
  });

  it("shows the folder of worlds with the same name", () => {
    const twin = (folder: string) => ({ ...world(folder, 1), name: "New World" });
    const list = worldPlaces("i", [twin("New World"), twin("New World (1)"), world("a", 1)], 3);
    expect(list.map((p) => p.apart)).toEqual([undefined, "New World (1)", undefined]);
  });

  it("keeps the servers in the game's order", () => {
    expect(serverPlaces([server("x"), server("y"), server("z")], 2).map((p) => p.key)).toEqual(["x", "y"]);
  });

  it("shows the address of servers with the same name", () => {
    const twin = (address: string) => ({ ...server(address), name: "Minecraft Server" });
    const list = serverPlaces([twin("x"), twin("y"), server("z")], 3);
    expect(list.map((p) => p.apart)).toEqual(["x", "y", undefined]);
  });

  it("shows the rest when one part can't be read", async () => {
    commands.listWorlds.mockRejectedValue(new Error("no folder"));
    commands.listServers.mockResolvedValue([server("x")]);
    commands.listScreenshots.mockResolvedValue([
      { name: "old", taken: 1 },
      { name: "new", taken: 2 },
    ]);
    commands.listContent.mockResolvedValue([
      { kind: "mod", enabled: true },
      { kind: "mod", enabled: false },
      { kind: "shader", enabled: true },
    ]);
    const l = await lately("i", 4, 1);
    expect(l.worlds).toEqual([]);
    expect(l.servers).toHaveLength(1);
    expect(l.shots.map((s) => s.name)).toEqual(["new"]);
    expect(l.mods).toBe(1);
  });
});
