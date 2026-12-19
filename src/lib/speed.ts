// Download speed and time left from a task's byte counters, measured over the last few
// seconds so one slow or fast moment doesn't jump the numbers around.

/** How far back the speed looks. */
export const WINDOW_MS = 6000;
/** Speed is only told once it has been measured this long. */
export const MIN_SPAN_MS = 1500;
/** Nothing new for this long: no speed to tell (a stalled download shows none). */
export const STALL_MS = 5000;

export class Meter {
  private samples: { t: number; b: number }[] = [];

  /** A new reading of the bytes done so far. */
  push(t: number, bytes: number) {
    const last = this.samples.at(-1);
    // Bytes taken back (a retried file): measure afresh.
    if (last && bytes < last.b) this.samples = [];
    if (last && last.b === bytes && this.samples.length > 1) return;
    this.samples.push({ t, b: bytes });
    this.prune(t);
  }

  private prune(now: number) {
    while (this.samples.length > 2 && now - this.samples[1].t > WINDOW_MS) this.samples.shift();
  }

  /** Bytes per second at `now`; `null` until measured long enough or while nothing comes. */
  rate(now: number): number | null {
    this.prune(now);
    const first = this.samples[0];
    const last = this.samples.at(-1);
    if (!first || !last || now - last.t > STALL_MS) return null;
    const span = now - first.t;
    if (span < MIN_SPAN_MS) return null;
    return ((last.b - first.b) * 1000) / span;
  }
}

/** Seconds left at `rate`, or `null` when it can't be told. */
export function secondsLeft(done: number, total: number, rate: number | null): number | null {
  if (!rate || rate <= 0 || total <= done) return null;
  return (total - done) / rate;
}

/** Time left in words: whole seconds under a minute, whole minutes under an hour. */
export function formatLeft(secs: number, t: (key: string, vars?: Record<string, number>) => string): string {
  if (secs < 10) return t("tasks.left.moment");
  if (secs < 60) return t("tasks.left.secs", { n: Math.round(secs / 5) * 5 });
  if (secs < 3600) return t("tasks.left.mins", { n: Math.ceil(secs / 60) });
  const mins = Math.ceil(secs / 60);
  return t("tasks.left.hours", { h: Math.floor(mins / 60), m: mins % 60 });
}
