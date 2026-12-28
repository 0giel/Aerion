// What the launcher can do about a hint by itself. Each fix is described once: the button in the
// hint's row and "Tune automatically" both use it.
import { SvelteSet } from "svelte/reactivity";
import { commands, errorMessage } from "../../api";
import type { Hint, SessionSummary_Serialize as SessionSummary } from "../../bindings";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { size } from "./format";

const RENDER_DISTANCE = 12;

interface Fix {
  /** The button in the hint's row. */
  button: string;
  /** What was (or will be) done, for a list. */
  result: string;
  run: () => Promise<unknown>;
  /** It has a price (a torn picture), so only the player's own click does it. */
  asks?: boolean;
}

const instance = (s: SessionSummary) => app.instances.find((i) => i.id === s.instanceId);

export function fixOf(s: SessionSummary, h: Hint): Fix | null {
  const inst = instance(s);
  if (!inst) return null;
  switch (h.kind) {
    case "lowMemory":
    case "tooMuchMemory": {
      const mb = Number(h.params.suggest);
      return {
        button: t("perf.hints.setMemory", { size: size(mb) }),
        result: t("perf.tune.memory", { size: size(mb) }),
        run: () => commands.updateInstance({ ...inst, maxMemoryMb: mb }),
      };
    }
    case "renderDistance":
      return {
        button: t("perf.hints.setMemory", { size: RENDER_DISTANCE }),
        result: t("perf.tune.render", { n: RENDER_DISTANCE }),
        run: () => commands.setVideo(inst.id, { renderDistance: RENDER_DISTANCE }),
      };
    case "noSodium":
      if (inst.loader !== "fabric" && inst.loader !== "quilt") return null;
      return {
        button: t("perf.hints.addBoost"),
        result: t("perf.tune.boost"),
        run: () => commands.installBoostPack(inst.id),
      };
    case "fpsCapped":
      return {
        button: t("perf.hints.uncap"),
        result: t("perf.tune.uncap"),
        run: () => commands.setVideo(inst.id, { uncap: true }),
        asks: true,
      };
    default:
      return null;
  }
}

class Fixes {
  busy = $state(false);
  /** Done since the launcher started, so that nothing is offered twice. */
  #done = new SvelteSet<string>();

  #key = (s: SessionSummary, h: Hint) => `${s.instanceId}/${s.ended}/${h.kind}`;
  done = (s: SessionSummary, h: Hint) => this.#done.has(this.#key(s, h));

  /** What "Tune automatically" would still do. */
  waiting = (s: SessionSummary) =>
    s.hints.filter((h) => {
      const fix = fixOf(s, h);
      return fix && !fix.asks && !this.done(s, h);
    });

  /** Whether something was fixed after this game: the next one shows if it helped. */
  tuned = (s: SessionSummary) => s.hints.some((h) => this.done(s, h));

  async apply(s: SessionSummary, hints: Hint[]) {
    if (this.busy) return;
    this.busy = true;
    const results: string[] = [];
    try {
      for (const h of hints) {
        const fix = fixOf(s, h);
        if (!fix) continue;
        await fix.run();
        results.push(fix.result);
        this.#done.add(this.#key(s, h));
      }
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      this.busy = false;
    }
    await app.refreshInstances().catch(() => {});
    if (results.length)
      toasts.success(t("perf.tune.done", { name: s.instanceName, list: results.join(", ") }));
  }
}

export const fixes = new Fixes();
