// Badges and charts from the play history (all on this computer; nothing is sent anywhere).
// Times are the player's local ones.

export interface Play {
  start: number; // unix seconds
  secs: number;
  servers: { host: string; secs: number }[];
}

export interface Badge {
  id: "earlyBird" | "nightOwl" | "explorer" | "loyal" | "marathon" | "gamer";
  icon: string;
  earned: boolean;
  /** 0–1 towards it. */
  progress: number;
  /** Numbers for its text. */
  params: Record<string, string | number>;
}

const H = 3600;
/** Too little play says nothing about habits. */
const MIN_GAMES = 5;

const hourOf = (p: Play) => new Date(p.start * 1000).getHours();
const dayKey = (p: Play) => {
  const d = new Date(p.start * 1000);
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
};
const clamp = (v: number) => Math.max(0, Math.min(1, v));

/** Play time per server, most first. */
export function servers(plays: Play[]): { host: string; secs: number }[] {
  const map = new Map<string, number>();
  for (const p of plays) for (const s of p.servers) map.set(s.host, (map.get(s.host) ?? 0) + s.secs);
  return [...map].map(([host, secs]) => ({ host, secs })).sort((a, b) => b.secs - a.secs);
}

export function badges(plays: Play[]): Badge[] {
  const total = plays.reduce((n, p) => n + p.secs, 0);
  const enough = plays.length >= MIN_GAMES && total > 0;
  const shareWhen = (f: (h: number) => boolean) =>
    total ? plays.filter((p) => f(hourOf(p))).reduce((n, p) => n + p.secs, 0) / total : 0;
  const early = shareWhen((h) => h >= 4 && h < 9);
  const late = shareWhen((h) => h >= 22 || h < 4);
  const list = servers(plays);
  const online = list.reduce((n, s) => n + s.secs, 0);
  const top = list[0];
  const topShare = top && online ? top.secs / online : 0;
  const longest = Math.max(0, ...plays.map((p) => p.secs));
  const days = new Map<string, number>();
  for (const p of plays) days.set(dayKey(p), (days.get(dayKey(p)) ?? 0) + p.secs);
  const bestDay = Math.max(0, ...days.values());
  const pct = (v: number) => Math.round(v * 100);
  return [
    {
      id: "earlyBird",
      icon: "sun",
      earned: enough && early >= 0.5,
      progress: enough ? clamp(early / 0.5) : clamp(plays.length / MIN_GAMES) * clamp(early / 0.5),
      params: { pct: pct(early) },
    },
    {
      id: "nightOwl",
      icon: "moon",
      earned: enough && late >= 0.5,
      progress: enough ? clamp(late / 0.5) : clamp(plays.length / MIN_GAMES) * clamp(late / 0.5),
      params: { pct: pct(late) },
    },
    {
      id: "explorer",
      icon: "globe",
      earned: list.length >= 10,
      progress: clamp(list.length / 10),
      params: { n: list.length },
    },
    {
      id: "loyal",
      icon: "star",
      earned: topShare >= 0.9 && online >= 10 * H,
      progress: clamp(topShare / 0.9) * clamp(online / (10 * H)),
      params: { host: top?.host ?? "", pct: pct(topShare), h: Math.floor(online / H) },
    },
    {
      id: "marathon",
      icon: "clock",
      earned: longest >= 8 * H,
      progress: clamp(longest / (8 * H)),
      params: { h: (longest / H).toFixed(1) },
    },
    {
      id: "gamer",
      icon: "play",
      earned: bestDay >= 5 * H,
      progress: clamp(bestDay / (5 * H)),
      params: { h: (bestDay / H).toFixed(1) },
    },
  ];
}

/** Play time per weekday, Monday first. */
export function weekdays(plays: Play[]): number[] {
  const out = [0, 0, 0, 0, 0, 0, 0];
  for (const p of plays) out[(new Date(p.start * 1000).getDay() + 6) % 7] += p.secs;
  return out;
}

/** Play time by the hour (0–23) in which each game started. */
export function dayHours(plays: Play[]): number[] {
  const out = new Array<number>(24).fill(0);
  for (const p of plays) out[hourOf(p)] += p.secs;
  return out;
}

/** Play time in each of the last 12 months, oldest first: [year, month (0–11), secs]. */
export function months(plays: Play[], now = new Date()): [number, number, number][] {
  const out: [number, number, number][] = [];
  for (let i = 11; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
    out.push([d.getFullYear(), d.getMonth(), 0]);
  }
  for (const p of plays) {
    const d = new Date(p.start * 1000);
    const m = out.find(([y, mo]) => y === d.getFullYear() && mo === d.getMonth());
    if (m) m[2] += p.secs;
  }
  return out;
}

export interface Records {
  /** The longest session: its length and start (unix seconds). */
  longest: { secs: number; start: number } | null;
  /** Average session length (seconds). */
  average: number;
  /** Most days in a row with at least one session. */
  streak: number;
  /** The hour (0–23) in which most play time started, or null without plays. */
  hour: number | null;
}

const dayNumber = (d: Date) => Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86_400_000;

/** Records for the Statistics page, in local time. */
export function records(plays: Play[]): Records {
  const real = plays.filter((p) => p.secs > 0);
  if (!real.length) return { longest: null, average: 0, streak: 0, hour: null };
  let longest = real[0];
  const hours = dayHours(real);
  const days = new Set<number>();
  let total = 0;
  for (const p of real) {
    if (p.secs > longest.secs) longest = p;
    total += p.secs;
    days.add(dayNumber(new Date(p.start * 1000)));
  }
  const sorted = [...days].sort((a, b) => a - b);
  let streak = 1;
  let run = 1;
  for (let i = 1; i < sorted.length; i++) {
    run = sorted[i] === sorted[i - 1] + 1 ? run + 1 : 1;
    streak = Math.max(streak, run);
  }
  return {
    longest: { secs: longest.secs, start: longest.start },
    average: Math.round(total / real.length),
    streak,
    hour: hours.indexOf(Math.max(...hours)),
  };
}
