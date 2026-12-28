// What the page says about a game, from the summary the launcher wrote when it ended.
import type { SessionSummary_Serialize as SessionSummary } from "../../bindings";

export type Verdict = "short" | "slow" | "better" | "unknown" | "good";

/** Fewer frames a second than this are hard to play with. */
const SLOW = 30;

export function verdictOf(s: Pick<SessionSummary, "fpsAvg" | "hints">): Verdict {
  if (s.hints.some((h) => h.kind === "tooShort")) return "short";
  if (s.fpsAvg !== null && s.fpsAvg < SLOW) return "slow";
  if (s.hints.some((h) => h.level === "warn")) return "better";
  return s.fpsAvg === null ? "unknown" : "good";
}

const SCALES = [60, 120, 240, 480, 960, 1920];

/** Where the FPS gauge ends: the first round number that holds everything seen so far. */
export function gaugeEnd(seen: (number | null)[]): number {
  const most = Math.max(0, ...seen.map((v) => v ?? 0));
  return SCALES.find((s) => s >= most) ?? most;
}
