<script lang="ts">
  // A running game: its FPS (from the Aerion mod) on a big gauge, the last minute, and its memory.
  import Meter from "../../components/Meter.svelte";
  import Sparkline from "../../components/Sparkline.svelte";
  import { modRunsOn, modVersionsText } from "../../aerionMod";
  import type { PerfSnapshot } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { app } from "../../stores/app.svelte";
  import { ago, num, size, tenth, whole } from "./format";
  import { gaugeEnd } from "./verdict";

  let {
    game,
    history,
  }: {
    game: PerfSnapshot["games"][number];
    history: { fps: (number | null)[]; memory: number[] } | undefined;
  } = $props();

  const inst = $derived(app.instances.find((i) => i.id === game.instanceId));
  const fps = $derived(game.fps ?? null);
  const seen = $derived((history?.fps ?? []).filter((v) => v !== null));
  const end = $derived(gaugeEnd(seen));

  /** The gauge: three quarters of a circle, open at the bottom. */
  const R = 88;
  const ROUND = 2 * Math.PI * R;
  const ARC = ROUND * 0.75;

  /** Why there is no FPS: the mod is off, or the instance can't use it. */
  const why = $derived.by(() => {
    if (!inst) return t("perf.fpsUnknown");
    if (!modRunsOn(inst.loader, inst.gameVersion))
      return t("perf.fpsUnsupported", { versions: modVersionsText() });
    return t(inst.aerionMod ? "perf.fpsWaiting" : "perf.fpsEnableMod");
  });
</script>

<div class="game">
  <span class="dot"></span><strong>{inst?.name ?? game.instanceId}</strong>
  <span class="muted"
    >{t("perf.gameDetail", { cpu: tenth(num(game.usage.cpu)), n: game.usage.processes })}</span
  >
</div>

<div class="gauge">
  <svg viewBox="0 0 200 186" aria-hidden="true">
    <g transform="rotate(135 100 100)">
      <circle class="track" cx="100" cy="100" r={R} stroke-dasharray="{ARC} {ROUND}" />
      {#if fps}<circle
          class="fill"
          cx="100"
          cy="100"
          r={R}
          stroke-dasharray="{ARC * Math.min(1, fps / end)} {ROUND}"
        />{/if}
    </g>
    <text class="number" x="100" y="112">{fps ?? "—"}</text>
    <text class="unit" x="100" y="134">FPS</text>
    <text class="end" x="38" y="182">0</text>
    <text class="end" x="162" y="182">{end}</text>
  </svg>
</div>

{#if fps === null}
  <p>{why}</p>
{:else}
  <div>
    <div class="row between">
      <span class="muted">{t("perf.fpsHistory")}</span>
      <span class="muted">{t("perf.lowest", { fps: Math.min(...seen) })}</span>
    </div>
    <Sparkline
      values={history?.fps ?? []}
      format={(v) => `${whole(v)} FPS`}
      label={t("perf.fpsHistory")}
      {ago}
      height={64}
    />
  </div>
{/if}
<div class="col gap-1" title={t("perf.gameMemoryHint")}>
  <div class="row between">
    <span class="muted">{t("perf.gameMemory")}</span>
    <span
      ><strong>{size(game.usage.memoryMb)}</strong>&nbsp;<span class="muted">/ {size(game.maxMemoryMb)}</span
      ></span
    >
  </div>
  <!-- Never red: Java fills its memory before cleaning up, and the process is more than the heap. -->
  <Meter
    value={game.usage.memoryMb}
    max={game.maxMemoryMb}
    label={t("perf.gameMemory")}
    warn={2}
    danger={2}
  />
</div>

<style>
  .game {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0 var(--sp-2);
    margin-top: calc(-1 * var(--sp-2));
  }
  .dot {
    width: 0.6rem;
    height: 0.6rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .muted {
    color: var(--c-text-muted);
    font-size: 0.92rem;
  }
  .gauge {
    position: relative;
    flex: 1;
    min-height: 15rem;
  }
  /* It takes the room there is and asks for none. */
  svg {
    position: absolute;
    width: 100%;
    height: 100%;
  }
  circle {
    fill: none;
    stroke-width: 11;
    stroke-linecap: round;
  }
  .track {
    stroke: color-mix(in srgb, var(--c-accent) 20%, var(--c-surface));
  }
  .fill {
    stroke: var(--c-accent);
  }
  text {
    fill: var(--c-text);
    text-anchor: middle;
  }
  .number {
    font-family: var(--font-display);
    font-size: 52px;
    font-weight: 800;
    letter-spacing: -0.04em;
  }
  .unit {
    font-size: 13px;
    font-weight: 650;
  }
  .end {
    fill: var(--c-text-muted);
    font-size: 8px;
  }
  p {
    margin: 0;
    text-align: center;
  }
</style>
