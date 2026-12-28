// The rows of advice: about a game that ended, and about what happens right now.
import type { PerfSnapshot } from "../../api";
import type { Hint, SessionSummary_Serialize as SessionSummary } from "../../bindings";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import type { Row } from "./Advice.svelte";
import { num, partName, size } from "./format";

/** Parameters of a hint that are sizes in megabytes. */
const SIZES = ["peak", "max", "suggest", "free"];

export function hintText(h: Hint): string {
  const p: Record<string, string> = { ...h.params };
  if ("part" in p) p.part = partName(p.part);
  for (const k of SIZES) if (k in p) p[k] = size(Number(p[k]));
  return t(`perf.hints.${h.kind}` as never, p);
}

/** That a game was too short is said by the verdict itself (Diagnosis.svelte). */
export const ofSession = (session: SessionSummary): Row[] =>
  session.hints
    .filter((hint) => hint.kind !== "tooShort")
    .map((hint) => ({
      key: hint.kind,
      level: hint.level === "warn" || hint.level === "ok" ? hint.level : "info",
      title: t(`perf.hintTitles.${hint.kind}` as never),
      text: hintText(hint),
      of: { session, hint },
    }));

/** Only what is measured right now; nothing when everything is fine. */
export function ofNow(s: PerfSnapshot): Row[] {
  const playing = s.games.length > 0;
  const rows: Row[] = [];
  const add = (key: string, text: string, level: Row["level"] = "warn") => rows.push({ key, level, text });
  if (s.memoryUsedMb / s.memoryTotalMb > 0.9) add("now-memory", t("perf.tips.lowMemory"));
  if (num(s.cpu.usage) > 90) add("now-cpu", t(playing ? "perf.tips.cpuBusy" : "perf.tips.cpuBusyIdle"));
  if (playing && (s.gpu?.usage ?? 0) > 95) add("now-gpu", t("perf.tips.gpuBusy"));
  for (const { instanceId, fps } of s.games) {
    if (typeof fps !== "number" || fps >= 30) continue;
    const name = app.instances.find((i) => i.id === instanceId)?.name ?? instanceId;
    add(`now-fps-${instanceId}`, t("perf.tips.lowFps", { name, fps }));
  }
  if (playing && app.settings?.afterLaunch === "keep")
    add("now-hide", t("perf.tips.hideLauncher", { size: size(s.launcher.memoryMb) }), "info");
  return rows;
}
