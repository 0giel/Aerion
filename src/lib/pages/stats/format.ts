import { formatDecimal, formatPlayTime, t } from "../../i18n/index.svelte";

/** Play time in one short number: minutes, or hours with a tenth. */
export const hours = (secs: number) =>
  secs < 3600 ? formatPlayTime(secs) : t("time.hours", { n: formatDecimal(secs / 3600) });
