// The computer, Aerion and running games, measured every second while the page is open. Only
// measured numbers; nothing is compared with other launchers.
import { commands, errorMessage, type PerfSnapshot } from "../../api";
import { num } from "./format";

/** Seconds kept for the graphs. */
const SLOTS = 60;
const push = <T>(list: T[], v: T) => [...list, v].slice(-SLOTS);

export class Live {
  snap = $state.raw<PerfSnapshot | null>(null);
  error = $state<string | null>(null);
  cpu = $state.raw<number[]>([]);
  memory = $state.raw<number[]>([]);
  gpu = $state.raw<(number | null)[]>([]);
  aerion = $state.raw<number[]>([]);
  /** Per running instance: FPS (null without the mod) and memory. */
  games = $state.raw<Record<string, { fps: (number | null)[]; memory: number[] }>>({});

  /** Measures until the returned function is called. */
  start(): () => void {
    void this.#sample();
    const timer = setInterval(() => void this.#sample(), 1000);
    return () => clearInterval(timer);
  }

  async #sample() {
    if (document.hidden) return;
    try {
      const s = await commands.perfSnapshot();
      this.snap = s;
      this.error = null;
      this.cpu = push(this.cpu, num(s.cpu.usage));
      this.memory = push(this.memory, s.memoryUsedMb);
      this.gpu = push(this.gpu, s.gpu?.usage ?? null);
      this.aerion = push(this.aerion, s.launcher.memoryMb);
      this.games = Object.fromEntries(
        s.games.map((g) => {
          const before = this.games[g.instanceId] ?? { fps: [], memory: [] };
          return [
            g.instanceId,
            { fps: push(before.fps, g.fps ?? null), memory: push(before.memory, g.usage.memoryMb) },
          ];
        }),
      );
    } catch (e) {
      this.error = errorMessage(e);
    }
  }
}
