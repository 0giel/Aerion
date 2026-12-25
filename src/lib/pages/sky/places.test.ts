import { describe, expect, it, vi } from "vitest";
import type { SavedServer_Serialize, WorldInfo } from "../../bindings";

vi.mock("../../api", () => ({ commands: {}, worldIconUrl: (id: string, f: string) => `icon:${id}/${f}` }));
import { pickPlaces } from "./places";

const world = (folder: string, lastPlayed: number) =>
  ({ folder, name: folder.toUpperCase(), lastPlayed, hasIcon: folder === "a" }) as WorldInfo;
const server = (address: string) => ({ address, name: address, icon: null }) as SavedServer_Serialize;
const keys = (w: WorldInfo[], s: SavedServer_Serialize[]) => pickPlaces("i", w, s, 3).map((p) => p.key);

describe("pickPlaces", () => {
  it("puts the newest worlds first and keeps a place for a server", () => {
    const worlds = [world("a", 1), world("b", 9), world("c", 5), world("d", 7)];
    expect(keys(worlds, [server("x"), server("y")])).toEqual(["w:b", "w:d", "s:x"]);
    expect(keys(worlds, [])).toEqual(["w:b", "w:d", "w:c"]);
  });

  it("fills up with servers when there are few worlds", () => {
    expect(keys([world("a", 1)], [server("x"), server("y"), server("z")])).toEqual(["w:a", "s:x", "s:y"]);
    expect(keys([], [])).toEqual([]);
  });

  it("says where the game goes: the world's folder, not its name", () => {
    const [a] = pickPlaces("i", [world("a", 1)], [], 3);
    expect(a.into).toEqual({ world: "a" });
    expect(a.icon).toBe("icon:i/a");
  });
});
