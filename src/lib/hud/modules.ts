// What the launcher knows about the Aerion mod's HUD modules: options per module (stored as
// strings in hud.json), sample text for the preview, and the ready-made layouts.
import type { HudConfig } from "../api";

export type Field =
  | { key: string; type: "text"; def: string }
  | { key: string; type: "toggle"; def: "1" | "0" }
  | { key: string; type: "select"; def: string; choices: string[]; labels?: string[] }
  | { key: string; type: "number"; def: string; min: number; max: number }
  | { key: string; type: "color"; def: string };

/** The custom text module's text until one is typed (the same as the mod's). */
export const TEXT_DEFAULT = "{fps} FPS  {ping} ms";

/** Placeholders the custom text module fills in. */
export const TEXT_PLACEHOLDERS =
  "{fps} {low} {ping} {cps} {rcps} {x} {y} {z} {dir} {biome} {speed} {time} {date} {day} {health} {food} {armor} {mem} {light} {server} {players} {totems} {combo} {reach}";

const TEXT_SAMPLE: Record<string, string | number> = {
  fps: 144,
  low: 97,
  ping: 42,
  cps: 9,
  rcps: 4,
  x: 128,
  y: 64,
  z: -33,
  dir: "N",
  biome: "Plains",
  speed: "4.32",
  time: "21:37",
  date: "01.11.2026",
  day: 12,
  health: 20,
  food: 18,
  armor: 15,
  mem: 30,
  light: 12,
  server: "play.example.net",
  players: 24,
  totems: 2,
  combo: 3,
  reach: "3.12",
};

/** The HUD modules by the groups of the game's own menu (the mod's list is mod/…/hud/Modules.java;
 *  modules.test.ts checks they match). */
export const MODULE_GROUPS = {
  perf: ["fps", "fpsGraph", "ping", "memory"],
  time: ["clock", "day", "session", "stopwatch"],
  combat: ["keystrokes", "cps", "combo", "reach", "cooldowns"],
  gear: ["armor", "armorWarn", "potions", "items", "totems", "totemWarn"],
  world: ["coords", "direction", "minimap", "speed", "death", "light", "blockInfo", "horseStats"],
  screen: [
    "text",
    "server",
    "playerList",
    "packs",
    "toggles",
    "bossbar",
    "scoreboard",
    "chatbox",
    "title",
    "actionbar",
  ],
};
export const MODULE_IDS = Object.values(MODULE_GROUPS).flat();

/** The clock's date formats (Java patterns, as the mod reads them). */
const DATE_FORMATS = [
  "dd.MM.yyyy",
  "dd-MM-yyyy",
  "dd/MM/yyyy",
  "MM/dd/yyyy",
  "yyyy-MM-dd",
  "d MMM yyyy",
  "EEE d MMM",
];
/** A date pattern written out for an example day (31 December 2026). */
function dateSample(pattern: string): string {
  return pattern
    .replace("yyyy", "2026")
    .replace("MMM", "Dec")
    .replace("MM", "12")
    .replace("dd", "31")
    .replace(/\bd\b/, "31")
    .replace("EEE", "Thu");
}

export const FIELDS: Record<string, Field[]> = {
  fps: [
    { key: "format", type: "text", def: "{fps} FPS" },
    { key: "low", type: "toggle", def: "0" },
    { key: "colored", type: "toggle", def: "0" },
    { key: "good", type: "number", def: "60", min: 1, max: 360 },
    { key: "bad", type: "number", def: "30", min: 1, max: 360 },
    { key: "show", type: "select", def: "always", choices: ["always", "warn", "bad"] },
    { key: "goodColor", type: "color", def: "#55dd77" },
    { key: "fairColor", type: "color", def: "#ffe25a" },
    { key: "badColor", type: "color", def: "#ff5555" },
  ],
  cps: [{ key: "format", type: "text", def: "{left} | {right} CPS" }],
  coords: [
    { key: "direction", type: "toggle", def: "1" },
    { key: "decimals", type: "toggle", def: "0" },
    { key: "lines", type: "toggle", def: "0" },
    { key: "nether", type: "toggle", def: "0" },
    { key: "biome", type: "toggle", def: "0" },
  ],
  direction: [{ key: "degrees", type: "toggle", def: "1" }],
  ping: [
    { key: "format", type: "text", def: "{ping} ms" },
    { key: "colored", type: "toggle", def: "0" },
    { key: "good", type: "number", def: "80", min: 1, max: 1000 },
    { key: "bad", type: "number", def: "150", min: 1, max: 1000 },
    { key: "show", type: "select", def: "always", choices: ["always", "warn", "bad"] },
    { key: "goodColor", type: "color", def: "#55dd77" },
    { key: "fairColor", type: "color", def: "#ffe25a" },
    { key: "badColor", type: "color", def: "#ff5555" },
  ],
  clock: [
    { key: "h24", type: "toggle", def: "1" },
    { key: "seconds", type: "toggle", def: "0" },
    { key: "date", type: "toggle", def: "0" },
    {
      key: "dateFormat",
      type: "select",
      def: "dd.MM.yyyy",
      choices: DATE_FORMATS,
      labels: DATE_FORMATS.map(dateSample),
    },
  ],
  memory: [
    { key: "format", type: "text", def: "{used}/{max} MB" },
    { key: "colored", type: "toggle", def: "0" },
    { key: "good", type: "number", def: "70", min: 1, max: 100 },
    { key: "bad", type: "number", def: "90", min: 1, max: 100 },
    { key: "show", type: "select", def: "always", choices: ["always", "warn", "bad"] },
    { key: "goodColor", type: "color", def: "#55dd77" },
    { key: "fairColor", type: "color", def: "#ffe25a" },
    { key: "badColor", type: "color", def: "#ff5555" },
  ],
  potions: [
    { key: "icon", type: "toggle", def: "1" },
    { key: "iconSize", type: "number", def: "12", min: 9, max: 18 },
    { key: "name", type: "toggle", def: "1" },
    { key: "level", type: "toggle", def: "1" },
    { key: "duration", type: "toggle", def: "1" },
    { key: "colors", type: "toggle", def: "1" },
    { key: "tintText", type: "toggle", def: "0" },
    { key: "blink", type: "toggle", def: "0" },
    { key: "hideVanilla", type: "toggle", def: "1" },
  ],
  armor: [
    { key: "layout", type: "select", def: "vertical", choices: ["vertical", "horizontal"] },
    { key: "durability", type: "select", def: "percent", choices: ["percent", "value", "none"] },
    { key: "colored", type: "toggle", def: "1" },
    { key: "hand", type: "toggle", def: "1" },
    { key: "offhand", type: "toggle", def: "0" },
    { key: "look", type: "select", def: "plain", choices: ["plain", "vanilla"] },
    { key: "split", type: "toggle", def: "1" },
    { key: "bottles", type: "toggle", def: "1" },
  ],
  keystrokes: [
    { key: "wasd", type: "toggle", def: "1" },
    { key: "mouse", type: "toggle", def: "1" },
    { key: "space", type: "toggle", def: "1" },
    { key: "cps", type: "toggle", def: "1" },
    { key: "keySize", type: "number", def: "18", min: 12, max: 30 },
    { key: "pressed", type: "color", def: "accent" },
  ],
  minimap: [
    { key: "size", type: "number", def: "80", min: 48, max: 160 },
    { key: "zoom", type: "number", def: "1", min: 1, max: 4 },
    { key: "shape", type: "select", def: "square", choices: ["square", "round"] },
    { key: "rotate", type: "toggle", def: "0" },
    { key: "smooth", type: "toggle", def: "1" },
    { key: "coords", type: "toggle", def: "1" },
    { key: "north", type: "toggle", def: "1" },
    { key: "refresh", type: "number", def: "3", min: 1, max: 30 },
  ],
  speed: [
    { key: "format", type: "text", def: "{speed} m/s" },
    { key: "decimals", type: "toggle", def: "1" },
    { key: "vertical", type: "toggle", def: "0" },
  ],
  totems: [
    { key: "format", type: "text", def: "{count}" },
    { key: "icon", type: "toggle", def: "1" },
    { key: "hideZero", type: "toggle", def: "0" },
    { key: "warn", type: "toggle", def: "1" },
  ],
  items: [
    { key: "format", type: "text", def: "{count}" },
    { key: "arrow", type: "toggle", def: "1" },
    { key: "pearl", type: "toggle", def: "1" },
    { key: "gapple", type: "toggle", def: "1" },
    { key: "rocket", type: "toggle", def: "1" },
    { key: "xp", type: "toggle", def: "1" },
    { key: "icon", type: "toggle", def: "1" },
    { key: "hideZero", type: "toggle", def: "1" },
    { key: "warn", type: "toggle", def: "1" },
  ],
  death: [{ key: "distance", type: "toggle", def: "1" }],
  session: [{ key: "label", type: "toggle", def: "1" }],
  day: [{ key: "time", type: "toggle", def: "1" }],
  light: [
    { key: "colored", type: "toggle", def: "1" },
    { key: "sky", type: "toggle", def: "0" },
    { key: "goodColor", type: "color", def: "#55dd77" },
    { key: "fairColor", type: "color", def: "#ffe25a" },
    { key: "badColor", type: "color", def: "#ff5555" },
  ],
  armorWarn: [
    { key: "threshold", type: "number", def: "15", min: 1, max: 60 },
    { key: "held", type: "toggle", def: "1" },
    { key: "sound", type: "toggle", def: "1" },
    { key: "blink", type: "toggle", def: "1" },
  ],
  stopwatch: [
    { key: "mode", type: "select", def: "up", choices: ["up", "down"] },
    { key: "minutes", type: "number", def: "5", min: 0, max: 120 },
    { key: "seconds", type: "number", def: "0", min: 0, max: 59 },
    { key: "sound", type: "toggle", def: "1" },
  ],
  totemWarn: [
    { key: "seconds", type: "number", def: "30", min: 0, max: 300 },
    { key: "owned", type: "toggle", def: "1" },
    { key: "sound", type: "toggle", def: "1" },
    { key: "blink", type: "toggle", def: "1" },
    { key: "text", type: "text", def: "" },
  ],
  packs: [
    { key: "all", type: "toggle", def: "0" },
    { key: "hideEmpty", type: "toggle", def: "1" },
  ],
  bossbar: [{ key: "hide", type: "toggle", def: "0" }],
  scoreboard: [{ key: "hide", type: "toggle", def: "0" }],
  chatbox: [{ key: "hide", type: "toggle", def: "0" }],
  title: [{ key: "hide", type: "toggle", def: "0" }],
  actionbar: [{ key: "hide", type: "toggle", def: "0" }],
  blockInfo: [{ key: "state", type: "toggle", def: "0" }],
  horseStats: [
    { key: "name", type: "toggle", def: "1" },
    { key: "score", type: "toggle", def: "1" },
    { key: "speed", type: "toggle", def: "1" },
    { key: "jump", type: "toggle", def: "1" },
    { key: "health", type: "toggle", def: "1" },
    { key: "strength", type: "toggle", def: "1" },
    { key: "bars", type: "toggle", def: "1" },
    { key: "colored", type: "toggle", def: "1" },
    { key: "ridden", type: "toggle", def: "1" },
  ],
  cooldowns: [
    { key: "pearl", type: "toggle", def: "1" },
    { key: "chorus", type: "toggle", def: "1" },
    { key: "shield", type: "toggle", def: "1" },
    { key: "windCharge", type: "toggle", def: "1" },
    { key: "weapons", type: "toggle", def: "1" },
    { key: "other", type: "toggle", def: "1" },
    { key: "attack", type: "toggle", def: "0" },
  ],
  fpsGraph: [
    { key: "width", type: "number", def: "100", min: 50, max: 200 },
    { key: "height", type: "number", def: "40", min: 20, max: 80 },
    { key: "value", type: "toggle", def: "1" },
    { key: "low", type: "toggle", def: "0" },
    { key: "colored", type: "toggle", def: "1" },
    { key: "good", type: "number", def: "60", min: 1, max: 360 },
    { key: "bad", type: "number", def: "30", min: 1, max: 360 },
    { key: "goodColor", type: "color", def: "#55dd77" },
    { key: "fairColor", type: "color", def: "#ffe25a" },
    { key: "badColor", type: "color", def: "#ff5555" },
  ],
  reach: [
    { key: "format", type: "text", def: "{reach} m" },
    { key: "hideIdle", type: "toggle", def: "0" },
  ],
  combo: [
    { key: "format", type: "text", def: "{combo} Combo" },
    { key: "hideZero", type: "toggle", def: "1" },
  ],
  server: [{ key: "hideSingle", type: "toggle", def: "0" }],
  text: [{ key: "text", type: "text", def: TEXT_DEFAULT }],
  playerList: [
    { key: "max", type: "number", def: "10", min: 1, max: 50 },
    { key: "ping", type: "toggle", def: "1" },
    { key: "dimension", type: "toggle", def: "0" },
  ],
  toggles: [
    { key: "sprint", type: "toggle", def: "1" },
    { key: "sneak", type: "toggle", def: "1" },
    { key: "fullbright", type: "toggle", def: "1" },
    { key: "freelook", type: "toggle", def: "1" },
  ],
};

const fill = (pattern: string, values: Record<string, string | number>) =>
  pattern.replace(/\{(\w+)\}/g, (m, k: string) => (k in values ? String(values[k]) : m));

/** Text lines the preview shows for a module (the game shows live values). */
export function sample(id: string, opt: (key: string, def: string) => string): string[] {
  switch (id) {
    case "fps":
      return [
        fill(opt("format", "{fps} FPS"), { fps: 144, low: 97 }) + (opt("low", "0") === "1" ? "  1% 97" : ""),
      ];
    case "cps":
      return [fill(opt("format", "{left} | {right} CPS"), { left: 9, right: 4 })];
    case "coords": {
      const dec = opt("decimals", "0") === "1";
      const lines =
        opt("lines", "0") === "1"
          ? dec
            ? ["X 128.4", "Y 64.0", "Z -32.5"]
            : ["X 128", "Y 64", "Z -33"]
          : [dec ? "XYZ 128.4 / 64.0 / -32.5" : "XYZ 128 / 64 / -33"];
      if (opt("biome", "0") === "1") lines.push("Plains");
      if (opt("direction", "1") === "1") lines.push("N");
      if (opt("nether", "0") === "1") lines.push("Nether 16 / -4");
      return lines;
    }
    case "direction":
      return [opt("degrees", "1") === "1" ? "NE  225°" : "NE"];
    case "ping":
      return [fill(opt("format", "{ping} ms"), { ping: 42 })];
    case "clock": {
      const time = opt("h24", "1") === "1" ? (opt("seconds", "0") === "1" ? "21:37:05" : "21:37") : "9:37 PM";
      return opt("date", "0") === "1" ? [time, dateSample(opt("dateFormat", "dd.MM.yyyy"))] : [time];
    }
    case "memory":
      // Several formats picked at once are kept as "a|b" and shown side by side.
      return [
        fill(opt("format", "{used}/{max} MB").split("|").join("  "), { used: 1840, max: 6144, percent: 30 }),
      ];
    case "potions":
      return [
        `${opt("name", "1") === "1" ? "Speed" : ""}${opt("level", "1") === "1" ? " II" : ""}${opt("duration", "1") === "1" ? "  1:30" : ""}`,
        `${opt("name", "1") === "1" ? "Night Vision" : ""}${opt("duration", "1") === "1" ? "  6:12" : ""}`,
      ];
    case "toggles":
      return ["Sprinting"];
    case "speed":
      return [fill(opt("format", "{speed} m/s"), { speed: opt("decimals", "1") === "1" ? "4.32" : "4" })];
    case "totems":
      return [fill(opt("format", "{count}"), { count: 2 })];
    case "items":
      return [fill(opt("format", "{count}"), { count: 16 }), fill(opt("format", "{count}"), { count: 4 })];
    case "death":
      return [`128 / 64 / -32${opt("distance", "1") === "1" ? "  58 m" : ""}`];
    case "session":
      return ["1:24:05"];
    case "day":
      return [opt("time", "1") === "1" ? "12  14:30" : "12"];
    case "armorWarn":
      return ["⚠ 12%"];
    case "totemWarn": {
      const own = opt("text", "").trim();
      return ["⚠ " + (own ? fill(own, TEXT_SAMPLE) : "Totem")];
    }
    case "packs":
      return ["Faithful 32x"];
    case "bossbar":
      return ["Boss"];
    case "scoreboard":
      return ["Scoreboard", "Steve 12", "Alex 8"];
    case "chatbox":
      return ["<Steve> Chat"];
    case "title":
      return ["Title", "Subtitle"];
    case "actionbar":
      return ["Action bar"];
    case "light":
      return [opt("sky", "0") === "1" ? "12  15" : "12"];
    case "blockInfo":
      return opt("state", "0") === "1" ? ["Diamond Ore", "0.75 s"] : ["Diamond Ore"];
    case "fpsGraph":
      return opt("value", "1") === "1"
        ? [opt("low", "0") === "1" ? "144 FPS  1% 97" : "144 FPS", "▁▃▅▇▆▅▇█"]
        : ["▁▃▅▇▆▅▇█"];
    case "playerList": {
      const ping = opt("ping", "1") === "1";
      const mode = opt("dimension", "0") === "1" ? "  S" : "";
      return [`Alex${ping ? "  32 ms" : ""}${mode}`, `Steve${ping ? "  45 ms" : ""}${mode}`];
    }
    case "reach":
      return [fill(opt("format", "{reach} m"), { reach: "3.12" })];
    case "combo":
      return [fill(opt("format", "{combo} Combo"), { combo: 3 })];
    case "stopwatch": {
      if (opt("mode", "up") !== "down") return ["1:23.4"];
      const m = Math.max(0, Math.min(120, Number(opt("minutes", "5")) || 0));
      const sec = Math.max(0, Math.min(59, Number(opt("seconds", "0")) || 0));
      return [`${m}:${String(sec).padStart(2, "0")}.0`];
    }
    case "server":
      return ["play.example.net"];
    case "cooldowns":
      return ["▰▰▰▰▱▱", "▰▰▱▱▱▱"];
    case "horseStats":
      return [
        ...(opt("name", "1") === "1" ? [opt("score", "1") === "1" ? "Horse  72%" : "Horse"] : []),
        ...(opt("speed", "1") === "1" ? ["Speed  10.7 m/s"] : []),
        ...(opt("jump", "1") === "1" ? ["Jump  4.1 blocks"] : []),
        ...(opt("health", "1") === "1" ? ["Health  13.0 ♥"] : []),
      ];
    case "text":
      // "\n" typed in the text starts a new line, as in the game.
      return opt("text", TEXT_DEFAULT)
        .split("\\n")
        .map((line) => fill(line, TEXT_SAMPLE));
    default:
      return [];
  }
}

/** A ready layout: changes the modules and the style of the profile made for it. */
type Preset = (cfg: HudConfig) => HudConfig;
const only =
  (ids: string[], extra?: (c: HudConfig) => void): Preset =>
  (cfg) => {
    const c: HudConfig = structuredClone(cfg);
    for (const [id, m] of Object.entries(c.modules)) if (m) m.enabled = ids.includes(id);
    extra?.(c);
    return c;
  };

export const PRESETS: Record<string, Preset> = {
  minimal: only(["fps", "coords"], (c) => {
    c.style.background = "none";
  }),
  pvp: only(["fps", "cps", "keystrokes", "armor", "potions", "ping", "toggles"], (c) => {
    c.style.background = "theme";
  }),
  survival: only(["fps", "coords", "direction", "armor", "potions", "minimap", "clock", "toggles"]),
  empty: only([]),
};

/** The game's own elements: they can't be in a column. */
export const ELEMENTS = ["bossbar", "scoreboard", "chatbox", "title", "actionbar"];

/** When a module can be shown or hidden (the mod's `Situations`). */
export const SITUATIONS = [
  "combat",
  "underground",
  "underwater",
  "lowHealth",
  "hungry",
  "lowArmor",
  "moving",
  "sprinting",
  "sneaking",
  "flying",
  "riding",
  "falling",
  "holdingSword",
  "holdingBow",
  "holdingFood",
  "inventory",
  "survival",
  "creative",
  "night",
  "raining",
  "overworld",
  "nether",
  "end",
  "multiplayer",
  "singleplayer",
];

/** How long a module takes to come and go. */
export const TIMING = [
  { key: "showFor", def: "0", min: 0, max: 60, step: 1, unit: "s" },
  { key: "delay", def: "0", min: 0, max: 10, step: 1, unit: "s" },
  { key: "linger", def: "0", min: 0, max: 30, step: 1, unit: "s" },
  { key: "fade", def: "170", min: 50, max: 1500, step: 50, unit: "ms" },
];
