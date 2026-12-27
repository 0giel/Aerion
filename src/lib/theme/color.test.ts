import { describe, expect, it } from "vitest";
import { fromHsva, lettersOn, parseColor, toHex, toHsva } from "./color";

describe("theme editor colours", () => {
  it("reads every way a theme may write a colour", () => {
    expect(toHex(parseColor("#fbbf24"))).toBe("#fbbf24");
    expect(toHex(parseColor("#FFF"))).toBe("#ffffff");
    expect(toHex(parseColor("#ffffff17"))).toBe("#ffffff17");
    expect(toHex(parseColor("rgb(255 0 128 / 50%)"))).toBe("#ff008080");
    expect(toHex(parseColor("rgba(1, 2, 3, 1)"))).toBe("#010203");
    expect(toHex(parseColor("nonsense"))).toBe("#000000");
  });

  it("comes back the same through hue, saturation and value", () => {
    for (const c of ["#fbbf24", "#16171b", "#60a5fa", "#4ade80", "#f87171", "#000000", "#ffffff17"])
      expect(toHex(fromHsva(toHsva(parseColor(c))))).toBe(c);
  });

  it("picks letters that can be read", () => {
    expect(lettersOn("#fbbf24", "#16171b")).toBe("#000000");
    expect(lettersOn("#1f2026", "#16171b")).toBe("#ffffff");
    // A see-through white is as dark as the page under it.
    expect(lettersOn("#ffffff17", "#16171b")).toBe("#ffffff");
  });
});
