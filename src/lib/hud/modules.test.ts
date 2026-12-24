import { describe, expect, it } from "vitest";
import { MODULE_IDS } from "./modules";
import java from "../../../mod/common/src/main/java/pl/aerion/mod/hud/Modules.java?raw";

// The mod describes every HUD module once, in hud/Modules.java; this list must name the same ones.
describe("MODULE_IDS", () => {
  it("names the same modules as the mod's Modules.java", () => {
    const theirs = [...java.matchAll(/hud\("(\w+)", "\w+", (?:true|false), \d+, \d+/g)].map((m) => m[1]);
    expect(theirs.length).toBeGreaterThan(0);
    expect([...MODULE_IDS].sort()).toEqual(theirs.sort());
  });
});
