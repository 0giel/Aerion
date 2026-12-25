// Where a player was last in an instance: its newest worlds and its saved servers, as one list
// of places the game can be started straight into.
import { commands, worldIconUrl } from "../../api";
import type { SavedServer_Serialize, WorldInfo } from "../../bindings";
import type { Destination } from "../../stores/app.svelte";

export interface Place {
  key: string;
  name: string;
  icon: string | undefined;
  /** Unix seconds; 0 for a server (the game doesn't note when it was joined). */
  lastPlayed: number;
  into: Destination;
}

/** Newest worlds first, then servers; at least one server keeps a place when there are any. */
export function pickPlaces(
  id: string,
  worlds: WorldInfo[],
  servers: SavedServer_Serialize[],
  max: number,
): Place[] {
  const w = [...worlds]
    .sort((a, b) => b.lastPlayed - a.lastPlayed)
    .map((x) => ({
      key: `w:${x.folder}`,
      name: x.name,
      icon: x.hasIcon ? worldIconUrl(id, x.folder) : undefined,
      lastPlayed: x.lastPlayed,
      into: { world: x.folder },
    }));
  const s = servers.map((x) => ({
    key: `s:${x.address}`,
    name: x.name,
    icon: x.icon ? `data:image/png;base64,${x.icon}` : undefined,
    lastPlayed: 0,
    into: { server: x.address },
  }));
  const room = max - Math.min(1, s.length);
  return [...w.slice(0, room), ...s].slice(0, max);
}

export async function lastPlaces(id: string, max: number): Promise<Place[]> {
  const [worlds, servers] = await Promise.all([
    commands.listWorlds(id).catch(() => []),
    commands.listServers(id).catch(() => []),
  ]);
  return pickPlaces(id, worlds, servers, max);
}
