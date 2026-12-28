<script lang="ts">
  // The computer right now: each part with its last minute, and the programs that use it the most.
  import Meter from "../../components/Meter.svelte";
  import Sparkline from "../../components/Sparkline.svelte";
  import type { PerfSnapshot } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { ago, num, pct, size, tenth, whole } from "./format";
  import type { Live } from "./live.svelte";

  let { live, snap }: { live: Live; snap: PerfSnapshot } = $props();

  /** The graphs are as high as the page has room for, in pixels. */
  const HIGHEST = 88;
  let room = $state(0);

  /** Without what every processor has in its name. */
  const cpuName = $derived(snap.cpu.name.replace(/\((R|TM)\)|\d+th Gen |\bCPU\b.*$/g, "").trim());
  const gpuNote = $derived.by(() => {
    const g = snap.gpu;
    if (!g) return t("perf.gpuUnavailable");
    const heat = typeof g.temperatureC === "number" ? `${whole(g.temperatureC)} °C` : "";
    const memory =
      typeof g.vramUsedMb === "number" && g.vramTotalMb
        ? t("perf.vramOf", { used: size(g.vramUsedMb), total: size(g.vramTotalMb) })
        : "";
    return [heat, memory].filter(Boolean).join(" · ") || g.name;
  });
  const parts = $derived([
    {
      name: t("perf.cpu"),
      value: pct(num(snap.cpu.usage)),
      note: [cpuName, t("perf.threads", { n: snap.cpu.cores })].filter(Boolean).join(" · "),
      chart: { values: live.cpu, max: 100, format: pct, label: t("perf.cpuHistory") },
    },
    {
      name: t("perf.memory"),
      value: size(snap.memoryUsedMb),
      note: t("perf.memoryOf", { size: size(snap.memoryTotalMb) }),
      chart: { values: live.memory, max: snap.memoryTotalMb, format: size, label: t("perf.memoryHistory") },
    },
    {
      name: t("perf.gpu"),
      value: typeof snap.gpu?.usage === "number" ? pct(snap.gpu.usage) : "—",
      note: gpuNote,
      hint: snap.gpu?.name,
      chart: { values: live.gpu, max: 100, format: pct, label: t("perf.gpuHistory") },
    },
    {
      name: t("perf.aerion"),
      value: size(snap.launcher.memoryMb),
      note: t("perf.aerionDetail", {
        cpu: tenth(num(snap.launcher.cpu)),
        n: snap.launcher.processes,
      }),
      chart: { values: live.aerion, max: undefined, format: size, label: t("perf.aerionHistory") },
    },
  ]);
</script>

<div class="computer">
  <ul class="parts">
    {#each parts as p (p.name)}
      <li>
        <div class="who">
          <strong>{p.name}</strong><span class="truncate" title={p.hint ? `${p.hint} · ${p.note}` : p.note}
            >{p.note}</span
          >
        </div>
        <div class="chart" bind:clientHeight={room}>
          <div><Sparkline {...p.chart} {ago} height={Math.min(room, HIGHEST)} /></div>
        </div>
        <strong class="value">{p.value}</strong>
      </li>
    {/each}
  </ul>
  {#if snap.top.length}
    <h3 title={t("perf.topHint")}>{t("perf.topTitle")}</h3>
    <ul class="programs" title={t("perf.topHint")}>
      {#each snap.top as p (p.name)}
        <li>
          <span class="truncate"
            >{p.name}{#if p.usage.processes > 1}<span class="times">{` ×${p.usage.processes}`}</span
              >{/if}</span
          >
          <Meter value={num(p.usage.cpu)} max={100} label={p.name} warn={0.5} danger={0.85} />
          <strong>{pct(num(p.usage.cpu))}</strong>
          <span class="mb">{size(p.usage.memoryMb)}</span>
        </li>
      {/each}
    </ul>
  {/if}
</div>

<style>
  .computer {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
  }
  ul {
    display: grid;
    gap: var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    display: grid;
    grid-template-columns: minmax(0, 2fr) minmax(0, 3fr) 5.2rem;
    align-items: center;
    gap: var(--sp-4);
  }
  .parts {
    flex: 1;
    grid-auto-rows: minmax(2.6rem, 1fr);
  }
  /* The graph takes the row's height and asks for none. */
  .chart {
    position: relative;
    align-self: stretch;
  }
  .chart > div {
    position: absolute;
    inset: 50% 0 auto;
    transform: translateY(-50%);
  }
  .who {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
  .who span,
  .times,
  .mb {
    color: var(--c-text-muted);
    font-size: 0.86rem;
  }
  .value {
    font-size: 1.25rem;
    font-variant-numeric: tabular-nums;
    text-align: right;
  }
  h3 {
    margin: var(--sp-1) 0 calc(-1 * var(--sp-1));
    font-size: 1rem;
  }
  .programs {
    gap: 0.45rem;
  }
  .programs li {
    grid-template-columns: minmax(0, 2fr) minmax(0, 3fr) 3rem 4.6rem;
    font-size: 0.92rem;
  }
  .programs :is(strong, .mb) {
    font-variant-numeric: tabular-nums;
    text-align: right;
  }
</style>
