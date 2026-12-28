// How a HUD module looks on the game's picture, in CSS: the colours, border and place that the mod
// gives it. The theme's own colours stand for "theme" and "accent".
import type { HudModule, HudStyle } from "../api";
import type { Hud } from "./hud.svelte";

/** The look of the game's menu; the modules' "theme" background follows it. */
type MenuLook = "lookTheme" | "lookGlass" | "lookSolid" | "lookBlocky" | "lookNeon";

function menuLook(hud: Hud): MenuLook {
  const o = hud.cfg?.features.menus.options ?? {};
  return (o.look as MenuLook) || (o.buttons === "0" ? "lookBlocky" : "lookTheme");
}

/** A sample stands in for chroma, which only moves in the game. */
const CHROMA = "hsl(290 90% 70%)";
const ACCENT = "var(--c-accent)";
const NOTHING = ["none", "", null, undefined];
const unset = (v: string | null | undefined) => NOTHING.includes(v);
const named = (v: string) => (v === "accent" ? ACCENT : v === "chroma" ? CHROMA : v);
const seeThrough = (color: string, alpha: number) =>
  `color-mix(in srgb, ${color} ${alpha * 100}%, transparent)`;

function background(s: HudStyle, look: MenuLook): string {
  if (s.background === "none") return "transparent";
  const alpha = look === "lookSolid" ? 1 : look === "lookBlocky" ? 0.47 : (s.opacity ?? 55) / 100;
  const theme = look === "lookNeon" ? "color-mix(in srgb, var(--c-surface) 55%, #000)" : "var(--c-surface)";
  const color =
    look === "lookBlocky" ? "#000" : s.background === "theme" ? theme : named(s.background ?? theme);
  const top = seeThrough(color, alpha);
  return unset(s.gradient) ? top : `linear-gradient(${top}, ${seeThrough(named(s.gradient!), alpha)})`;
}

function textColor(s: HudStyle, look: MenuLook): string {
  if (s.text === "chroma" || s.text?.startsWith("#")) return named(s.text);
  return s.background === "none" || look === "lookBlocky" ? "#fff" : "var(--c-text)";
}

function borderColor(s: HudStyle, look: MenuLook): string {
  if (!unset(s.border)) return named(s.border!);
  if (look === "lookGlass")
    return seeThrough("color-mix(in srgb, var(--c-surface) 65%, var(--c-text))", 0.56);
  return look === "lookNeon" ? seeThrough(ACCENT, 0.69) : "transparent";
}

/** The accent bar along one side. */
function bar(s: HudStyle, border: string, px: number): string {
  const color = unset(s.border) ? ACCENT : border;
  const [x, y] = { left: [px, 0], right: [-px, 0], top: [0, px], bottom: [0, -px] }[s.bar ?? "none"] ?? [
    0, 0,
  ];
  return x || y ? `inset ${x}px ${y}px 0 ${color}` : "none";
}

function textShadow(s: HudStyle, px: number): string {
  if (s.outline) {
    const color = unset(s.outlineColor) ? "#000" : named(s.outlineColor!);
    return [
      [px, 0],
      [-px, 0],
      [0, px],
      [0, -px],
    ]
      .map(([x, y]) => `${x}px ${y}px 0 ${color}`)
      .join(", ");
  }
  return s.shadow === false ? "none" : `${px}px ${px}px 0 rgb(0 0 0 / 0.55)`;
}

/** Where it stands: kept at an edge, or by its share of the free room. */
function spot(m: HudModule, k: number): string[] {
  const anchor = m.options.anchor ?? "free";
  const free = anchor === "free";
  const x = free ? m.x / 10 : anchor.includes("l") ? 0 : anchor.includes("r") ? 100 : 50;
  const y = free ? m.y / 10 : anchor.includes("t") ? 0 : anchor.includes("b") ? 100 : 50;
  const margin = Number(m.options.margin ?? 4) * k;
  const away = (at: number) => (free || at === 50 ? 0 : at === 0 ? margin : -margin);
  return [
    `left:calc(${x}% + ${away(x)}px)`,
    `top:calc(${y}% + ${away(y)}px)`,
    `transform:translate(${-x}%, ${-y}%)`,
  ];
}

/** CSS for a module's box; `k` is how many pixels of the picture make one of the game's, `column` where
 *  it stands in a column. */
export function boxStyle(hud: Hud, m: HudModule, k: number, column?: { left: number; top: number }): string {
  const s = hud.styleOf(m);
  const look = s.background === "theme" ? menuLook(hud) : "lookTheme";
  const px = k * (m.scale / 100);
  const border = borderColor(s, look);
  // A round map has only its own edge.
  const boxless = m.options.shape === "round";
  const radius = s.radius || (look === "lookTheme" || look === "lookBlocky" ? 0 : 3);
  return [
    ...(column ? [`left:${column.left}px`, `top:${column.top}px`] : spot(m, k)),
    `--px:${px}px`,
    `--box-r:${radius * px}px`,
    `background:${boxless ? "none" : background(s, look)}`,
    `box-shadow:${boxless ? "none" : bar(s, border, 2 * px)}`,
    `border:${px * (s.borderWidth ?? 1)}px solid ${boxless ? "transparent" : border}`,
    `padding:${(s.padding ?? 3) * px}px`,
    `color:${textColor(s, look)}`,
    `font-family:${s.font === "game" ? "monospace" : "var(--font)"}`,
    `text-align:${s.align ?? "left"}`,
    `text-shadow:${textShadow(s, px)}`,
  ].join(";");
}
