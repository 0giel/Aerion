// Colours for the theme editor: reading what a theme may hold (#rgb, #rrggbb, #rrggbbaa, rgb()),
// hue/saturation/value for the picker, and which letters can be read on a colour.

/** Red, green and blue 0–255, alpha 0–1. */
export type Rgba = { r: number; g: number; b: number; a: number };
/** Hue 0–360, the rest 0–1. */
export type Hsva = { h: number; s: number; v: number; a: number };

const BLACK: Rgba = { r: 0, g: 0, b: 0, a: 1 };

/** A colour as numbers; what it can't read is black. */
export function parseColor(text: string): Rgba {
  const v = text.trim();
  const short = /^#([0-9a-f]{3,4})$/i.exec(v)?.[1];
  const long = short
    ? [...short].map((c) => c + c).join("")
    : /^#([0-9a-f]{6}(?:[0-9a-f]{2})?)$/i.exec(v)?.[1];
  if (long) {
    const at = (i: number) => parseInt(long.slice(i, i + 2), 16);
    return { r: at(0), g: at(2), b: at(4), a: long.length === 8 ? at(6) / 255 : 1 };
  }
  const parts = /^rgba?\(([^)]+)\)$/i
    .exec(v)?.[1]
    ?.split(/[\s,/]+/)
    .filter(Boolean);
  if (!parts || parts.length < 3) return BLACK;
  const n = parts.map((p) => (p.endsWith("%") ? parseFloat(p) / 100 : parseFloat(p)));
  if (n.some(Number.isNaN)) return BLACK;
  return { r: n[0]!, g: n[1]!, b: n[2]!, a: n[3] ?? 1 };
}

const two = (n: number) =>
  Math.round(Math.min(255, Math.max(0, n)))
    .toString(16)
    .padStart(2, "0");

/** #rrggbb, or #rrggbbaa when it is see-through. */
export const toHex = ({ r, g, b, a }: Rgba) => `#${two(r)}${two(g)}${two(b)}${a < 1 ? two(a * 255) : ""}`;

export function toHsva({ r, g, b, a }: Rgba): Hsva {
  const max = Math.max(r, g, b);
  const d = max - Math.min(r, g, b);
  let h = 0;
  if (d) {
    if (max === r) h = ((g - b) / d + 6) % 6;
    else if (max === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
  }
  return { h: h * 60, s: max ? d / max : 0, v: max / 255, a };
}

export function fromHsva({ h, s, v, a }: Hsva): Rgba {
  const f = (n: number) => {
    const k = (n + h / 60) % 6;
    return 255 * (v - v * s * Math.max(0, Math.min(k, 4 - k, 1)));
  };
  return { r: f(5), g: f(3), b: f(1), a };
}

/** Black or white letters for a colour lying on `under` (the page), whichever is easier to read. */
export function lettersOn(color: string, under: string): "#000000" | "#ffffff" {
  const c = parseColor(color);
  const u = parseColor(under);
  const light = (["r", "g", "b"] as const).map((k) => {
    const x = (c[k] * c.a + u[k] * (1 - c.a)) / 255;
    return x <= 0.04045 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * light[0]! + 0.7152 * light[1]! + 0.0722 * light[2]! > 0.179 ? "#000000" : "#ffffff";
}
