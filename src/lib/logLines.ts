// A game's log as rows to show: which levels, what is searched for, and how many of each there are.
import type { LogLine } from "./api";

/** The levels told apart on the screen; `raw` is what a program wrote without any. */
export type Level = "info" | "warn" | "error" | "debug" | "raw";

export interface LogRow {
  level: Level;
  text: string;
  /** The first row of its line: only that one says the time and the level. */
  head: boolean;
  time: number;
}

export function levelOf(l: LogLine): Level {
  if (l.level === "fatal") return "error";
  return l.level === "trace" ? "debug" : l.level;
}

/** How many lines of each level there are. */
export function countLevels(lines: LogLine[]): Record<Level, number> {
  const counts = { info: 0, warn: 0, error: 0, debug: 0, raw: 0 };
  for (const l of lines) counts[levelOf(l)]++;
  return counts;
}

/** `only` empty: everything but the debug lines, which are only for who asks for them. */
export function logRows(lines: LogLine[], only: ReadonlySet<Level>, search: string): LogRow[] {
  const needle = search.trim().toLowerCase();
  const out: LogRow[] = [];
  for (const l of lines) {
    const level = levelOf(l);
    if (only.size ? !only.has(level) : level === "debug") continue;
    if (needle && !`${l.text}\n${l.thread ?? ""}`.toLowerCase().includes(needle)) continue;
    l.text.split("\n").forEach((text, i) => out.push({ level, text, head: i === 0, time: l.time ?? 0 }));
  }
  return out;
}

/** The text cut where the searched words are: every second piece is a match. */
export function pieces(text: string, search: string): string[] {
  const needle = search.trim().toLowerCase();
  if (!needle) return [text];
  const low = text.toLowerCase();
  const out: string[] = [];
  let from = 0;
  for (let at = low.indexOf(needle); at >= 0; at = low.indexOf(needle, from)) {
    out.push(text.slice(from, at), text.slice(at, at + needle.length));
    from = at + needle.length;
  }
  return [...out, text.slice(from)];
}
