// Which instances the Instances page shows, and in what order.
import type { Instance } from "../../api";

export const SORTS = ["recent", "name", "version", "created"] as const;
export type Sort = (typeof SORTS)[number];

export interface Filter {
  query: string;
  sort: Sort;
  group: string | null;
  favoritesOnly: boolean;
}

/** Letters without their marks, so "swiat" finds "Świat". */
const fold = (s: string) =>
  s.normalize("NFD").replace(/\p{M}/gu, "").replace(/ł/g, "l").replace(/Ł/g, "L").toLowerCase();

const BY: Record<Sort, (a: Instance, b: Instance) => number> = {
  recent: (a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0) || a.name.localeCompare(b.name),
  name: (a, b) => a.name.localeCompare(b.name, undefined, { numeric: true }),
  version: (a, b) => b.gameVersion.localeCompare(a.gameVersion, undefined, { numeric: true }),
  created: (a, b) => b.createdAt - a.createdAt,
};

/** Favourites stay in front whatever the order. `more`: other words that find an instance, e.g.
 *  the names of its last worlds. */
export function arrange(
  instances: Instance[],
  { query, sort, group, favoritesOnly }: Filter,
  more: (id: string) => string = () => "",
): Instance[] {
  const q = fold(query.trim());
  const words = (i: Instance) =>
    fold([i.name, i.gameVersion, i.loader, i.group ?? "", ...i.tags, more(i.id)].join(" "));
  return instances
    .filter((i) => (!favoritesOnly || i.favorite) && (!group || i.group === group))
    .filter((i) => !q || words(i).includes(q))
    .sort((a, b) => Number(b.favorite) - Number(a.favorite) || BY[sort](a, b));
}

/** The groups in use, for the buttons over the list. */
export const groupsOf = (instances: Instance[]): string[] =>
  [...new Set(instances.flatMap((i) => i.group ?? []))].sort();
