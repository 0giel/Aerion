<script lang="ts" module>
  /** What the time can be split by. */
  const CHARTS = ["months", "weekdays", "hours"] as const;
  type Chart = (typeof CHARTS)[number];
  /** The one looked at last, while the launcher runs. */
  let last: Chart = "months";
</script>

<script lang="ts">
  // When the player plays: by month, by weekday or by hour.
  import { i18n, t } from "../../i18n/index.svelte";
  import { dayHours, months, weekdays, type Play } from "../../playBadges";
  import Columns, { type Column } from "./Columns.svelte";

  let { plays }: { plays: Play[] } = $props();

  let chart = $state(last);
  const pick = (next: Chart) => (chart = last = next);

  const DAYS = ["mon", "tue", "wed", "thu", "fri", "sat", "sun"];
  const monthName = (year: number, month: number, style: "short" | "long") =>
    new Date(year, month, 1).toLocaleDateString(i18n.locale, { month: style }).replace(".", "");

  const columns = $derived.by((): Column[] => {
    switch (chart) {
      case "months":
        return months(plays).map(([year, month, secs]) => ({
          key: `${year}-${month}`,
          label: monthName(year, month, "short"),
          name: `${monthName(year, month, "long")} ${year}`,
          secs,
        }));
      case "weekdays":
        return weekdays(plays).map((secs, n) => {
          const day = t(`stats.days.${DAYS[n]}`);
          return { key: n, label: day, name: day, secs };
        });
      case "hours":
        return dayHours(plays).map((secs, hour) => ({
          key: hour,
          label: hour % 3 ? "" : String(hour),
          name: `${hour}:00–${hour}:59`,
          secs,
        }));
    }
  });
</script>

<section class="chart">
  <header>
    <h2>{t(`stats.charts.${chart}.title`)}</h2>
    <div class="segmented" role="group" aria-label={t("stats.playTime")}>
      {#each CHARTS as key (key)}
        <button aria-pressed={chart === key} onclick={() => pick(key)}>{t(`stats.charts.${key}.name`)}</button
        >
      {/each}
    </div>
  </header>
  {#if plays.length}
    <Columns {columns} of={chart} />
  {:else}
    <p class="muted">{t("stats.noPlayYet")}</p>
  {/if}
</section>

<style>
  .chart {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    padding: var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2);
  }
  h2 {
    margin: 0;
    font-size: 1rem;
  }
  p {
    margin: auto;
  }
</style>
