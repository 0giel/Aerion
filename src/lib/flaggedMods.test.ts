import { describe, expect, it } from "vitest";
import { atLeast, flagForInstalled, flagForProject } from "./flaggedMods";

describe("flagged mods", () => {
  it("compares game versions", () => {
    expect(atLeast("1.21.1", "1.21.1")).toBe(true);
    expect(atLeast("1.21", "1.21.1")).toBe(false);
    expect(atLeast("26.4", "1.21.1")).toBe(true);
    expect(atLeast("1.19.4", "1.20")).toBe(false);
    expect(atLeast("26w10a", "1.20")).toBe(true);
  });
  it("warns only where the trouble is", () => {
    expect(flagForProject("indium", "1.20.1")).toBeNull();
    expect(flagForProject("indium", "1.21.1")?.reason).toBe("indium");
    expect(flagForProject("Starlight", "1.20.4")?.reason).toBe("starlight");
    expect(flagForProject("starlight", "1.19.2")).toBeNull();
    expect(flagForProject("optifabric", "1.16.5")?.alternatives.map((a) => a.slug)).toEqual([
      "sodium",
      "iris",
    ]);
    expect(flagForProject("sodium", "26.4")).toBeNull();
  });
  it("finds installed ones by id or name", () => {
    expect(
      flagForInstalled({ provider: "modrinth", projectId: "Orvt0mRa", title: "x" }, "1.21.4")?.reason,
    ).toBe("indium");
    expect(flagForInstalled({ provider: null, projectId: null, title: "OptiFabric" }, "1.20.1")?.reason).toBe(
      "optifabric",
    );
    expect(
      flagForInstalled({ provider: "modrinth", projectId: "AANobbMI", title: "Sodium" }, "26.4"),
    ).toBeNull();
  });
});
