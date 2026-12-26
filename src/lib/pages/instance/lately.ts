// What happened lately in an instance, for its preview beside the list: the newest worlds and
// the saved servers (the game can be started straight into both), the newest screenshots, mods.
import { commands, worldIconUrl } from "../../api";
import type { SavedServer_Serialize, Screenshot, WorldInfo } from "../../bindings";
import type { Destination } from "../../stores/app.svelte";

export interface Place {
  key: string;
  name: string;
  icon: string | undefined;
  /** Unix seconds; 0 for a server (the game doesn't note when it was joined). */
  lastPlayed: number;
  into: Destination;
}

export interface Lately {
  worlds: Place[];
  servers: Place[];
  shots: Screenshot[];
  /** How many mods are switched on. */
  mods: number;
}

/** The newest worlds first. */
export function worldPlaces(id: string, worlds: WorldInfo[], max: number): Place[] {
  return [...worlds]
    .sort((a, b) => b.lastPlayed - a.lastPlayed)
    .slice(0, max)
    .map((w) => ({
      key: w.folder,
      name: w.name,
      icon: w.hasIcon ? worldIconUrl(id, w.folder) : undefined,
      lastPlayed: w.lastPlayed,
      into: { world: w.folder },
    }));
}

/** In the order of the game's own server list. */
export function serverPlaces(servers: SavedServer_Serialize[], max: number): Place[] {
  return servers.slice(0, max).map((s) => ({
    key: s.address,
    name: s.name,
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
    worlds: worldPlaces(id, worlds, places),
    servers: serverPlaces(servers, places),
    shots: [...shots].sort((a, b) => b.taken - a.taken).slice(0, pictures),
    mods: content.filter((c) => c.kind === "mod" && c.enabled).length,
  };
}
