<script lang="ts">
  // The last game in plain words: how it ran, and one button for everything the launcher can fix.
  // The bars below are the earlier games; a click shows that one.
  import BigName from "../../components/BigName.svelte";
  import Icon from "../../components/Icon.svelte";
  import type { SessionSummary_Serialize as SessionSummary } from "../../bindings";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { router } from "../../stores/router.svelte";
  import { fixes, fixOf } from "./fixes.svelte";
  import GameBars from "./GameBars.svelte";
  import { hintText } from "./rows";
  import { verdictOf } from "./verdict";

  let {
    sessions,
    session,
    onpick,
    onclear,
  }: {
    sessions: SessionSummary[];
    /** The shown one; none before the first game. */
    session: SessionSummary | undefined;
    onpick: (s: SessionSummary) => void;
    onclear: () => void;
  } = $props();

  let width = $state(0);
  const tooShort = $derived(session?.hints.find((h) => h.kind === "tooShort"));
  const waiting = $derived(session ? fixes.waiting(session) : []);
  const plan = $derived(session ? waiting.map((h) => fixOf(session, h)?.result).join(", ") : "");
</script>

{#if session}
  <div class="game">
    <strong>{session.instanceName}</strong>
    <span>{formatRelative(session.ended)} · {formatPlayTime(session.playSecs)}</span>
  </div>
  <div class="says" bind:clientWidth={width} {@attach enter({ of: session.ended })}>
    <BigName name={t(`perf.verdict.${verdictOf(session)}`)} {width} height={330} least={2} />
    <p>
      {#if session.fpsAvg === null}{t("perf.noFpsData")}
      {:else if session.fpsLow === null}{t("perf.average", { avg: session.fpsAvg })}
      {:else}{t("perf.averageLow", { avg: session.fpsAvg, low: session.fpsLow })}{/if}
    </p>
    {#if tooShort}<p class="plan">{hintText(tooShort)}</p>{/if}
    {#if waiting.length}
      <button class="btn primary xl" disabled={fixes.busy} onclick={() => fixes.apply(session, waiting)}
        ><Icon name="sparkles" size={18} />{t("perf.tune.button")}</button
      >
      <p class="plan">{t("perf.tune.plan", { list: plan })}</p>
    {:else if fixes.tuned(session)}
      <p class="done"><Icon name="check" size={18} />{t("perf.tune.applied")}</p>
    {/if}
  </div>
  <GameBars {sessions} {session} {onpick} {onclear} />
{:else}
  <div class="says first" bind:clientWidth={width}>
    <BigName name={t("perf.verdict.none")} {width} height={330} least={2} />
    <p>{t("perf.noSessions")}</p>
    <button class="btn primary xl" onclick={() => router.go("instances")}
      ><Icon name="play" size={18} />{t("nav.instances")}</button
    >
  </div>
{/if}

<style>
  .game {
    display: flex;
    flex-wrap: wrap;
    gap: 0 var(--sp-3);
    margin-top: calc(-1 * var(--sp-2));
  }
  .game span {
    color: var(--c-text-muted);
  }
  .says {
    display: flex;
    flex: 1;
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    gap: var(--sp-4);
    min-width: 0;
  }
  p {
    margin: 0;
    max-width: 36rem;
    font-size: 1.1rem;
    line-height: 1.45;
  }
  .plan {
    margin-top: calc(-1 * var(--sp-2));
    color: var(--c-text-muted);
    font-size: 0.95rem;
  }
  .done {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .done :global(.icon) {
    flex: none;
    color: var(--c-success);
  }
</style>
