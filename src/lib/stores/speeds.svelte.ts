// Speed and time left of running tasks that download (see `speed.ts`). Fed by every task
// event; a one-second tick keeps the numbers honest when the events stop (a stalled download).
import type { TaskInfo } from "../api";
import { Meter, formatLeft, secondsLeft } from "../speed";
import { formatBytes, t } from "../i18n/index.svelte";

class Speeds {
  now = $state(Date.now());
  private meters = new Map<string, Meter>();
  private timer: ReturnType<typeof setInterval> | null = null;

  record(task: TaskInfo) {
    if (task.status !== "running" || task.progress.totalBytes <= 0) {
      this.meters.delete(task.id);
      if (!this.meters.size && this.timer) {
        clearInterval(this.timer);
        this.timer = null;
      }
      return;
    }
    let m = this.meters.get(task.id);
    if (!m) this.meters.set(task.id, (m = new Meter()));
    m.push(Date.now(), task.progress.doneBytes);
    this.timer ??= setInterval(() => (this.now = Date.now()), 1000);
  }

  /** "4,2 MB/s · ~1 min left", or "" when nothing is being downloaded or it's too early. */
  label(task: TaskInfo | null | undefined): string {
    if (!task) return "";
    const rate = this.meters.get(task.id)?.rate(this.now) ?? null;
    if (!rate || rate < 1) return "";
    const p = task.progress;
    const left = secondsLeft(p.doneBytes, p.totalBytes, rate);
    const speed = t("tasks.speed", { v: formatBytes(rate) });
    return left === null ? speed : `${speed} · ${formatLeft(left, t)}`;
  }
}

export const speeds = new Speeds();
