// What an instance is doing right now, for everything that has a Play button on it (PlayButton,
// an instance's page). Read inside `$derived` or markup: it follows the running games and tasks.
import { app } from "./stores/app.svelte";
import { speeds } from "./stores/speeds.svelte";
import { t } from "./i18n/index.svelte";

export interface PlayState {
  running: boolean;
  starting: boolean;
  /** How far the start got (0–1); null while that isn't known. */
  progress: number | null;
  /** What the start is doing, e.g. "Downloading libraries · 12 MB/s"; empty when it isn't starting. */
  stage: string;
}

export function playState(id: string): PlayState {
  const running = !!app.running[id];
  const task = app.tasks.find((x) => x.instanceId === id && x.kind === "launch" && x.status === "running");
  if (!task || running) return { running, starting: false, progress: null, stage: "" };
  const p = task.progress;
  const progress =
    p.totalBytes > 0 ? p.doneBytes / p.totalBytes : p.totalItems > 0 ? p.doneItems / p.totalItems : null;
  const key = p.stage.replace(/^stage\./, "");
  const text = key ? t(`tasks.stages.${key}`, { detail: p.detail ?? "" }) : t("common.loading");
  const speed = speeds.label(task);
  return { running, starting: true, progress, stage: speed ? `${text} · ${speed}` : text };
}
