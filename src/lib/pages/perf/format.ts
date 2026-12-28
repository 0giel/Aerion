// How the Performance page writes its numbers and the names of the mod's parts.
import { has, i18n, t } from "../../i18n/index.svelte";

const number = (v: number, digits: number) =>
  new Intl.NumberFormat(i18n.locale, { maximumFractionDigits: digits }).format(v);

/** The system sends null when it reports nothing usable. */
export const num = (v: number | null) => v ?? 0;
export const whole = (v: number) => number(v, 0);
export const tenth = (v: number) => number(v, 1);
export const pct = (v: number) => `${whole(v)}%`;
export const ms = (v: number) => `${number(v, 2)} ms`;
export const size = (mb: number) => (mb >= 1024 ? `${tenth(mb / 1024)} GB` : `${whole(mb)} MB`);
/** A share of the frame; small ones keep a decimal so they do not read as nothing. */
export const share = (v: number) => (v < 1 ? `${number(Math.max(v, 0.01), 2)}%` : pct(v));
export const ago = (secs: number) => (secs === 0 ? t("perf.now") : t("perf.secondsAgo", { n: secs }));

/** A part of the mod by its HUD module or feature name. */
export function partName(id: string): string {
  const key = [`hudEditor.modules.${id}`, `hudEditor.features.${id}`].find((k) => has(k));
  return key ? t(key as never) : id;
}
