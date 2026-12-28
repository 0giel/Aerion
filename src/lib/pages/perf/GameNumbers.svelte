<script lang="ts">
  // Everything measured in one game: FPS, memory, and what the Aerion mod itself cost.
  import Meter from "../../components/Meter.svelte";
  import type { SessionSummary_Serialize as SessionSummary } from "../../bindings";
  import { t } from "../../i18n/index.svelte";
  import { ms, num, partName, share, size, whole } from "./format";

  let { session }: { session: SessionSummary } = $props();

  const numbers = $derived([
    { name: t("perf.fpsAvg"), value: session.fpsAvg ?? "—" },
    { name: t("perf.fpsLow"), value: session.fpsLow ?? "—" },
    {
      name: t("perf.heapPeak"),
      value: session.heapPeakMb === null ? "—" : size(session.heapPeakMb),
      of: session.heapPeakMb !== null && session.maxMemoryMb ? size(session.maxMemoryMb) : "",
    },
    { name: t("perf.processPeak"), value: size(session.processPeakMb) },
    { name: t("perf.systemFree"), value: size(session.systemFreeMinMb) },
  ]);
  const frame = $derived(session.fpsAvg ? 1000 / session.fpsAvg : null);
</script>

<dl>
  {#each numbers as n (n.name)}
    <div>
      <dt>{n.name}</dt>
      <dd>
        {n.value}{#if n.of}<small>{` / ${n.of}`}</small>{/if}
      </dd>
    </div>
  {/each}
</dl>

{#if session.modCostMs !== null}
  {@const cost = session.modCostMs}
  <section>
    <div class="row between wrap">
      <h3>{t("perf.modCost")}</h3>
      <span
        ><strong>{ms(cost)}</strong>{#if frame}<small
            >{` · ${t("perf.modShare", { share: share((cost / frame) * 100) })}`}</small
          >{/if}</span
      >
    </div>
    <ul>
      {#each session.modCostParts as p (p.id)}
        <li>
          <span class="truncate" title={p.id}>{partName(p.id)}</span>
          <Meter value={num(p.ms)} max={Math.max(cost, 0.01)} label={partName(p.id)} warn={2} danger={2} />
          <span class="ms">{ms(num(p.ms))}</span>
        </li>
      {/each}
    </ul>
    <small
      >{t("perf.modCostHint")}{#if session.modBackgroundMs && session.modBackgroundMs >= 1}
        {" " + t("perf.modBackground", { ms: whole(session.modBackgroundMs) })}{/if}</small
    >
  </section>
{/if}

<style>
  dl {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: var(--sp-4);
    margin: 0;
  }
  dt,
  small {
    color: var(--c-text-muted);
    font-size: 0.88rem;
  }
  dd {
    margin: 0;
    font-size: 1.6rem;
    font-weight: 700;
  }
  section {
    display: grid;
    gap: var(--sp-3);
    padding-top: var(--sp-4);
    border-top: 1px solid var(--c-border);
  }
  h3 {
    margin: 0;
    font-size: 1rem;
  }
  ul {
    display: grid;
    gap: 0.45rem;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    display: grid;
    grid-template-columns: minmax(0, 13rem) minmax(0, 1fr) 4.5rem;
    align-items: center;
    gap: var(--sp-4);
    font-size: 0.92rem;
  }
  .ms {
    font-variant-numeric: tabular-nums;
    text-align: right;
  }
</style>
