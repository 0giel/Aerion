// The ready looks of HUD modules, and what a look means where nothing is set (the same as in the mod).
import type { HudStyle } from "../api";

export const BASE: HudStyle = {
  text: "theme",
  background: "theme",
  opacity: 55,
  border: "none",
  borderWidth: 1,
  radius: 0,
  padding: 3,
  shadow: true,
  align: "left",
  font: "smooth",
  outline: false,
  gradient: "none",
  bar: "none",
  chromaWave: false,
};

/** Whole looks in one click; each replaces every look field. */
export const LOOKS: Record<string, HudStyle> = {
  default: {},
  minimal: { background: "none", border: "none", outline: true, shadow: false, padding: 2 },
  glass: {
    background: "theme",
    opacity: 40,
    gradient: "#000000",
    radius: 4,
    padding: 4,
    border: "#ffffff",
    shadow: true,
  },
  neon: { background: "theme", opacity: 75, border: "accent", radius: 2, bar: "left" },
  retro: { font: "game", background: "#000000", opacity: 60, border: "#ffffff", shadow: true, padding: 3 },
};

/** The ready look a style exactly is, or null when it was changed by hand. */
export function lookOf(style: HudStyle): string | null {
  const keys = (Object.keys(BASE) as (keyof HudStyle)[]).filter((k) => k !== "align");
  const is = (look: HudStyle) => keys.every((k) => (style[k] ?? BASE[k]) === (look[k] ?? BASE[k]));
  return Object.keys(LOOKS).find((name) => is(LOOKS[name])) ?? null;
}

export const withLook = (style: HudStyle, name: string): HudStyle => ({
  ...BASE,
  chromaSpeed: style.chromaSpeed,
  ...LOOKS[name],
});
