import { describe, expect, it } from "vitest";
import { autoZoom } from "./uiZoom";

describe("autoZoom", () => {
  it("leaves windows up to the base size alone", () => {
    expect(autoZoom(1200, 760)).toBe(1);
    expect(autoZoom(900, 600)).toBe(1);
  });
  it("grows with the smaller side, in 1 % steps", () => {
    expect(autoZoom(1920, 1050)).toBe(1.23);
    expect(autoZoom(1930, 1060)).toBe(1.24);
    expect(autoZoom(2560, 800)).toBe(1);
  });
  it("stops at 150 %", () => {
    expect(autoZoom(3440, 1388)).toBe(1.5);
    expect(autoZoom(5120, 2880)).toBe(1.5);
  });
});
