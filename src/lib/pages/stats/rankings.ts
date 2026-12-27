// What the podium can rank. Each ranking is one list, the best first; a new one needs only its entry
// here and a name in `stats.tabs`.
import { loaderLabel } from "../../api";
import type { GroupStat, Stats_Serialize as Stats } from "../../bindings";
import { t } from "../../i18n/index.svelte";
import { servers, type Play } from "../../playBadges";
import { hours } from "./format";

export interface Ranked {
  key: string;
  name: string;
  value: number;
  /** The value in words. */
  text: string;
  tip: string;
  /** The instance whose picture stands for it. */
  instance?: string;
  /** The host of a server: a picture taken there stands for it. */
  server?: string;
  /** The address of its own icon. */
  icon?: string | null;
}

interface Ranking {
  /** Its icon, also for what has no picture. */
  icon: string;
  /** What it says when there is nothing to rank. */
  empty: string;
  /** Its values are so small that bars would say nothing more. */
  plain?: boolean;
  /** A click opens the instance. */
  opens?: boolean;
  list: (stats: Stats, plays: Play[]) => Ranked[];
}

/** Versions or loaders, each with the picture of its most played instance. */
const groups = (
  list: GroupStat[],
  name: (key: string) => string,
  instance: (key: string) => string | undefined,
): Ranked[] =>
  list
    .filter((g) => g.playSecs > 0)
    .sort((a, b) => b.playSecs - a.playSecs)
    .map((g) => ({
      key: g.key,
      name: name(g.key),
      value: g.playSecs,
      text: hours(g.playSecs),
      tip: t("stats.groupTip", { name: name(g.key), time: hours(g.playSecs), n: g.instances }),
      instance: instance(g.key),
    }));

export const RANKINGS = {
  instances: {
    icon: "grid",
    empty: "stats.noPlayYet",
    opens: true,
    list: (stats) =>
      stats.instances
        .filter((i) => i.playSecs > 0)
        .map((i) => ({
          key: i.id,
          name: i.name,
          value: i.playSecs,
          text: hours(i.playSecs),
          tip: t("stats.instanceTip", { name: i.name, time: hours(i.playSecs), n: i.launches }),
          instance: i.id,
        })),
  },
  versions: {
    icon: "layers",
    empty: "stats.noPlayYet",
    list: (stats) =>
      groups(
        stats.versions,
        (key) => key,
        (key) => stats.instances.find((i) => i.gameVersion === key)?.id,
      ),
  },
  loaders: {
    icon: "sliders",
    empty: "stats.noPlayYet",
    list: (stats) =>
      groups(stats.loaders, loaderLabel, (key) => stats.instances.find((i) => i.loader === key)?.id),
  },
  servers: {
    icon: "globe",
    empty: "stats.noServers",
    list: (_, plays) =>
      servers(plays).map((s) => ({
        key: s.host,
        name: s.host,
        value: s.secs,
        text: hours(s.secs),
        tip: `${s.host}: ${hours(s.secs)}`,
        server: s.host,
      })),
  },
  mods: {
    icon: "package",
    empty: "stats.noMods",
    plain: true,
    list: (stats) =>
      stats.mods.map((m) => ({
        key: m.title,
        name: m.title,
        value: m.instances,
        text: t("stats.inInstances", { n: m.instances }),
        tip: t("stats.modTip", { name: m.title, n: m.instances }),
        icon: m.iconUrl,
      })),
  },
} satisfies Record<string, Ranking>;

export type RankingKey = keyof typeof RANKINGS;
export const rankingOf = (key: RankingKey): Ranking => RANKINGS[key];
