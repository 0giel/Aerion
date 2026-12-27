// What happened lately in an instance, for its panel beside the list: the newest worlds and the
// saved servers (the game can be started straight into both), the newest screenshots, mods. And how
// many of them get a card.
import { commands, worldIconUrl } from "../../api";
import type { SavedServer_Serialize, Screenshot, WorldInfo } from "../../bindings";
import type { Destination } from "../../stores/app.svelte";

export interface Row {
  /** The world's folder or the server's address. */
  key: string;
  name: string;
  /** The key again, when another row has the same name: it tells them apart. */
  apart?: string;
  icon: string | undefined;
  /** Unix seconds; 0 for a server (the game doesn't note when it was joined). */
  lastPlayed: number;
  into: Destination;
}

export interface Lately {
  /** Whose it is. */
  id: string;
  worlds: Row[];
  servers: Row[];
  shots: Screenshot[];
  /** How many mods are switched on. */
  mods: number;
}

/** What to show beside a name that others have too; nothing when it would only repeat the name. */
function apart(key: string, name: string, all: { name: string }[]): string | undefined {
  return key !== name && all.filter((x) => x.name === name).length > 1 ? key : undefined;
}

/** The newest worlds first. */
export function worldPlaces(id: string, worlds: WorldInfo[], max: number): Row[] {
  return [...worlds]
    .sort((a, b) => b.lastPlayed - a.lastPlayed)
    .slice(0, max)
    .map((w) => ({
      key: w.folder,
      name: w.name,
      apart: apart(w.folder, w.name, worlds),
      icon: w.hasIcon ? worldIconUrl(id, w.folder) : undefined,
      lastPlayed: w.lastPlayed,
      into: { world: w.folder },
    }));
}

/** In the order of the game's own server list. */
export function serverPlaces(servers: SavedServer_Serialize[], max: number): Row[] {
  return servers.slice(0, max).map((s) => ({
    key: s.address,
    name: s.name,
    apart: apart(s.address, s.name, servers),
    icon: s.icon ? `data:image/png;base64,${s.icon}` : undefined,
    lastPlayed: 0,
    into: { server: s.address },
  }));
}

/** A part that can't be read stays empty; the others still show. */
export async function lately(id: string, places = 4, pictures = 4): Promise<Lately> {
  const [worlds, servers, shots, content] = await Promise.all([
    commands.listWorlds(id).catch(() => []),
    commands.listServers(id).catch(() => []),
    commands.listScreenshots(id).catch(() => []),
    commands.listContent(id).catch(() => []),
  ]);
  return {
    id,
    worlds: worldPlaces(id, worlds, places),
    servers: serverPlaces(servers, places),
    shots: [...shots].sort((a, b) => b.taken - a.taken).slice(0, pictures),
    mods: content.filter((c) => c.kind === "mod" && c.enabled).length,
  };
}

/** How many cards stand beside each other in a panel this wide (in rem). */
export function columnsFor(width: number): number {
  return width < 50 ? 2 : width < 80 ? 3 : 4;
}

/** How many worlds and screenshots get a card. All servers share one card, and the first row takes
 *  one part after another: worlds first, because the game can be started into them. What doesn't
 *  fit goes to a row below. */
export function cardsFor(columns: number, found: Lately): { worlds: number; shots: number } {
  const servers = found.servers.length ? 1 : 0;
  const kept = servers + (found.shots.length ? 1 : 0);
  const worlds = Math.min(found.worlds.length, columns, Math.max(2, columns - kept));
  const taken = worlds + servers;
  const left = taken > columns ? columns - servers : columns - taken;
  return { worlds, shots: Math.min(found.shots.length, left || columns) };
}
