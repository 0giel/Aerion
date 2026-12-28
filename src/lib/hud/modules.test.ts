import { describe, expect, it } from "vitest";
import { FEATURE_GROUPS } from "./features";
import { MODULE_GROUPS } from "./modules";
import java from "../../../mod/common/src/main/java/pl/aerion/mod/hud/Modules.java?raw";

/** What the mod describes, in hud/Modules.java: the group of every id. */
const theirs = (pattern: RegExp) =>
  Object.fromEntries([...java.matchAll(pattern)].map(([, id, group]) => [id, group]));
const ours = (groups: Record<string, readonly string[]>) =>
  Object.fromEntries(Object.entries(groups).flatMap(([group, ids]) => ids.map((id) => [id, group])));

describe("the lists of the launcher and the mod", () => {
  it("name the same HUD modules in the same groups", () => {
    const mod = theirs(/hud\("(\w+)", "(\w+)", (?:true|false), \d+, \d+/g);
    expect(Object.keys(mod).length).toBeGreaterThan(0);
    expect(ours(MODULE_GROUPS)).toEqual(mod);
  });

  it("name the same game features in the same groups", () => {
    // One without defaults (`null`) isn't a switch. What the mod keeps as a setting of its own has no
    // group there (sounds, waypoints…).
    const mod = theirs(/\bfeature\("(\w+)", "(\w+)", (?!null)/g);
    expect(Object.keys(mod).length).toBeGreaterThan(0);
    expect(ours(FEATURE_GROUPS)).toMatchObject(mod);
  });
});
