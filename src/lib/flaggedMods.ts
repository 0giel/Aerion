// Mods that cause trouble, with what to use instead. Only what the mods' own authors say
// (their pages, checked 2026-12-19); add a mod here only with such a source.
import type { Provider } from "./api";

export interface Alternative {
  slug: string;
  name: string;
}

export interface Flag {
  /** Slugs on Modrinth and CurseForge (the same here). */
  slugs: string[];
  /** Modrinth project ids, for mods already installed (they carry no slug). */
  ids: string[];
  /** Names, for installed mods identified by neither. */
  names: string[];
  /** Text key under `flagged.reasons`. */
  reason: string;
  alternatives: Alternative[];
  /** Only from this game version on (the trouble starts there). */
  from?: string;
}

const SODIUM = { slug: "sodium", name: "Sodium" };
const IRIS = { slug: "iris", name: "Iris" };

export const FLAGGED: Flag[] = [
  // OptiFine run inside Fabric through patches: breaks many mods, months behind new versions.
  {
    slugs: ["optifabric"],
    ids: [],
    names: ["OptiFabric"],
    reason: "optifabric",
    alternatives: [SODIUM, IRIS],
  },
  // Its author: Sodium 0.6 (Minecraft 1.21.1+) has it built in, and Indium doesn't work with it.
  {
    slugs: ["indium"],
    ids: ["Orvt0mRa"],
    names: ["Indium"],
    reason: "indium",
    alternatives: [],
    from: "1.21.1",
  },
  // Its author: since 1.20 the game's own light engine is as fast.
  {
    slugs: ["starlight", "starlight-forge", "starlight-neoforge"],
    ids: ["H8CaAYZC", "iRfIGC1s"],
    names: ["Starlight", "Starlight (Fabric)", "Starlight (Forge)", "Starlight (NeoForge)"],
    reason: "starlight",
    alternatives: [],
    from: "1.20",
  },
  // Its author: no longer maintained.
  {
    slugs: ["phosphor"],
    ids: ["hEOCdOgW"],
    names: ["Phosphor"],
    reason: "phosphor",
    alternatives: [{ slug: "starlight", name: "Starlight" }],
  },
];

/** Leading numbers of a version ("1.21.1" → [1, 21, 1], "26.4" → [26, 4]). */
function nums(v: string): number[] {
  return (v.match(/^\d+(\.\d+)*/)?.[0] ?? "").split(".").filter(Boolean).map(Number);
}

/** a ≥ b, by release numbers; unknown versions count as new enough. */
export function atLeast(a: string, b: string): boolean {
  const x = nums(a);
  const y = nums(b);
  if (!x.length) return true;
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] ?? 0) - (y[i] ?? 0);
    if (d) return d > 0;
  }
  return true;
}

const applies = (f: Flag, gameVersion: string | null | undefined) =>
  !f.from || !gameVersion || atLeast(gameVersion, f.from);

/** The warning for a project about to be installed, if any. */
export function flagForProject(slug: string, gameVersion?: string | null): Flag | null {
  const s = slug.toLowerCase();
  return FLAGGED.find((f) => f.slugs.includes(s) && applies(f, gameVersion)) ?? null;
}

/** The warning for an installed mod (known by its project id or name). */
export function flagForInstalled(
  entry: { provider?: Provider | null; projectId?: string | null; title: string },
  gameVersion?: string | null,
): Flag | null {
  const name = entry.title.trim().toLowerCase();
  return (
    FLAGGED.find(
      (f) =>
        applies(f, gameVersion) &&
        ((entry.provider === "modrinth" && !!entry.projectId && f.ids.includes(entry.projectId)) ||
          f.names.some((n) => n.toLowerCase() === name)),
    ) ?? null
  );
}
