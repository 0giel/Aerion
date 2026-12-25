// What the home screen's Play button knows: the chosen instance, whether it is starting or
// running, how far the start got, and what a click does. Shared by both home layouts.
import type { Instance } from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { speeds } from "../../stores/speeds.svelte";
import { ui } from "../../stores/ui.svelte";

export class Launch {
  current = $derived(app.lastInstance);
  running = $derived(this.current ? !!app.running[this.current.id] : false);
  task = $derived(
    this.current
      ? app.tasks.find(
          (x) => x.instanceId === this.current?.id && x.kind === "launch" && x.status === "running",
        )
      : undefined,
  );
  /** Started but the game isn't up yet. */
  starting = $derived(!!this.task && !this.running);

  play = () => {
    const current = this.current;
    if (!current) {
      ui.newInstanceOpen = true;
      return;
    }
    if (this.running) void app.stop(current.id);
    else if (!this.task) void app.launch(current.id);
  };

  choose(i: Instance) {
    void app.saveSettings({ lastInstance: i.id });
  }

  /** 0..1, or null while the size of the work isn't known. */
  progress(): number | null {
    const p = this.task?.progress;
    if (!p) return null;
    if (p.totalBytes > 0) return p.doneBytes / p.totalBytes;
    if (p.totalItems > 0) return p.doneItems / p.totalItems;
    return null;
  }

  stage(): string {
    const key = this.task?.progress.stage.replace(/^stage\./, "") ?? "";
    const speed = speeds.label(this.task);
    const text = key
      ? t(`tasks.stages.${key}`, { detail: this.task?.progress.detail ?? "" })
      : t("common.loading");
    return speed ? `${text} · ${speed}` : text;
  }
}
