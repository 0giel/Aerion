// What the Start page can start: a place (a world or a server) or an instance by itself. The
// functions here only arrange lists; reading and choosing is in start.svelte.ts.
import type { Instance } from "../../api";
import type { Place, View } from "../../bindings";

export interface Target {
  /** Tells targets apart; the same after the list is read again. */
  key: string;
  instance: Instance;
  /** None: the game by itself, up to its title screen. */
  place: Place | null;
  /** The place's name, or the instance's. */
  name: string;
  /** Unix seconds; null when it was never played. */
  lastPlayed: number | null;
}

const ofPlace = (place: Place, instance: Instance): Target => ({
  key: `${place.instanceId}/${place.kind}/${place.key}`,
  instance,
  place,
  name: place.name,
  lastPlayed: place.lastPlayed || null,
});

export const ofInstance = (instance: Instance): Target => ({
  key: instance.id,
  instance,
  place: null,
  name: instance.name,
  lastPlayed: instance.lastPlayed ?? null,
});

const newestFirst = (a: Target, b: Target) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0);

/** Places played lately, and instances that were played but have no place (a pack only looked at). */
export function recentTargets(instances: Instance[], places: Place[], max: number): Target[] {
  const byId = new Map(instances.map((i) => [i.id, i]));
  const withPlace = new Set(places.map((p) => p.instanceId));
  const played = instances.filter((i) => i.lastPlayed && !withPlace.has(i.id));
  return [
    ...places.flatMap((p) => {
      const instance = byId.get(p.instanceId);
      return instance ? [ofPlace(p, instance)] : [];
    }),
    ...played.map(ofInstance),
  ]
    .sort(newestFirst)
    .slice(0, max);
}

/** Favourites first, then the order they came in (the last played first). */
export function instanceTargets(instances: Instance[]): Target[] {
  return [...instances].sort((a, b) => Number(b.favorite) - Number(a.favorite)).map(ofInstance);
}

/** Another one in the list has the same name ("New World" in two instances). */
export const hasTwin = (list: Target[], x: Target) =>
  list.some((other) => other.key !== x.key && other.name === x.name);

/** What the page starts with: the newest place of the last used instance, or that instance itself
 *  (a new one has no places yet). */
export function firstTarget(recent: Target[], last: Instance | null): Target | null {
  if (!last) return recent[0] ?? null;
  return recent.find((x) => x.instance.id === last.id) ?? ofInstance(last);
}

/** The picture behind a target: the player's own choice for the instance, how the place looked
 *  last, else the instance's best picture. */
export function pictureOf(
  target: Target | null,
  views: Partial<Record<string, View>>,
): { banner: string } | { view: View } | null {
  if (!target) return null;
  if (target.place?.view) return { view: target.place.view };
  if (target.instance.banner) return { banner: target.instance.banner };
  const view = views[target.instance.id];
  return view ? { view } : null;
}

/** The part of a long list that is shown: `size` entries with the chosen one near the middle. */
export function around<T>(list: T[], chosen: number, size: number): { from: number; items: T[] } {
  const from = Math.max(0, Math.min(chosen - Math.floor(size / 2), list.length - size));
  return { from, items: list.slice(from, from + size) };
}
