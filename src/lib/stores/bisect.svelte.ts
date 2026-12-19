// The search for the mod that breaks the game, per instance (state kept by the backend).
import { commands, errorMessage, type BisectView } from "../api";
import { toasts } from "./toasts.svelte";
import { dialogs } from "./dialogs.svelte";
import { t } from "../i18n/index.svelte";

class Bisect {
  views = $state<Record<string, BisectView | null>>({});
  /** Goes up whenever mods were switched, so lists of mods reload. */
  changed = $state(0);

  async load(id: string) {
    try {
      this.views[id] = await commands.bisectStatus(id);
    } catch {
      this.views[id] = null;
    }
  }

  private async run(id: string, f: () => Promise<BisectView | null | void>) {
    try {
      const v = await f();
      this.views[id] = v ?? null;
      this.changed++;
      return true;
    } catch (e) {
      toasts.error(errorMessage(e));
      return false;
    }
  }

  async start(id: string) {
    const ok = await dialogs.confirm({
      title: t("bisect.startTitle"),
      text: t("bisect.startText"),
      confirmLabel: t("bisect.start"),
    });
    if (!ok) return false;
    return this.run(id, () => commands.bisectStart(id));
  }
  answer(id: string, stillBroken: boolean) {
    return this.run(id, () => commands.bisectAnswer(id, stillBroken));
  }
  finish(id: string, keepOff: string[]) {
    return this.run(id, () => commands.bisectFinish(id, keepOff));
  }
}

export const bisect = new Bisect();
