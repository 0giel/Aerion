<script lang="ts">
  // How the game runs. On the left the last game in plain words with one button that fixes it, or
  // the big FPS gauge while a game is running; on the right what to do and the computer right now.
  import Icon from "../components/Icon.svelte";
  import Skeleton from "../components/Skeleton.svelte";
  import { commands, events } from "../api";
  import type { SessionSummary_Serialize as SessionSummary } from "../bindings";
  import { t } from "../i18n/index.svelte";
  import { app } from "../stores/app.svelte";
  import Advice, { type Row } from "./perf/Advice.svelte";
  import Computer from "./perf/Computer.svelte";
  import Diagnosis from "./perf/Diagnosis.svelte";
  import GameNumbers from "./perf/GameNumbers.svelte";
  import { Live } from "./perf/live.svelte";
  import LiveGame from "./perf/LiveGame.svelte";
  import { ofNow, ofSession } from "./perf/rows";

  const live = new Live();
  $effect(() => live.start());
  const snap = $derived(live.snap);

  // Summaries of the last games, written by the launcher when a game exits; newest first.
  let sessions = $state.raw<SessionSummary[]>([]);
  let picked = $state.raw<SessionSummary>();
  const session = $derived(picked ?? sessions[0]);
  async function loadSessions() {
    sessions = await commands.perfSessions().catch(() => []);
    picked = undefined;
  }
  $effect(() => {
    void loadSessions();
    const off = events.gameStateEvent.listen(({ payload }) => {
      // The summary is saved right after the exit event's work; give it a moment.
      if (payload.state === "exited") setTimeout(loadSessions, 1500);
    });
    return () => void off.then((f) => f());
  });
  async function clearSessions() {
    await commands.clearPerfSessions().catch(() => {});
    sessions = [];
    picked = undefined;
  }

  /** While a game runs: which one the gauge shows, or the last game instead. */
  let shown = $state<string>();
  const LAST = "last";
  const games = $derived(snap?.games ?? []);
  const game = $derived(shown === LAST ? undefined : (games.find((g) => g.instanceId === shown) ?? games[0]));
  const choices = $derived([
    ...games.map((g) => ({
      id: g.instanceId,
      name:
        games.length === 1
          ? t("perf.live")
          : (app.instances.find((i) => i.id === g.instanceId)?.name ?? g.instanceId),
    })),
    { id: LAST, name: t("perf.lastGames") },
  ]);
  const chosen = $derived(game?.instanceId ?? LAST);

  const rows = $derived.by((): Row[] => {
    const now = snap ? ofNow(snap) : [];
    if (!game) return [...(session ? ofSession(session) : []), ...now];
    return now.length ? now : [{ key: "fine", level: "ok", text: t("perf.fine") }];
  });

  let tab = $state<"computer" | "game">("computer");
</script>

<div class="page perf-page">
  {#if live.error}
    <div class="alert danger"><Icon name="alert" size={16} /><span>{live.error}</span></div>
  {/if}
  <div class="board">
    <section class="poster">
      <header>
        <h1>{t("perf.title")}</h1>
        {#if games.length}
          <div class="segmented wrap" role="group" aria-label={t("perf.games")}>
            {#each choices as c (c.id)}
              <button aria-pressed={c.id === chosen} onclick={() => (shown = c.id)}>{c.name}</button>
            {/each}
          </div>
        {/if}
      </header>
      {#if game}
        <LiveGame {game} history={live.games[game.instanceId]} />
      {:else}
        <Diagnosis {sessions} {session} onpick={(s) => (picked = s)} onclear={clearSessions} />
      {/if}
    </section>

    <div class="side">
      {#if rows.length}<Advice {rows} of={game?.instanceId ?? session?.ended} />{/if}
      <section class="panel">
        {#if session && !game}
          <div class="segmented" role="tablist">
            <button role="tab" aria-selected={tab === "computer"} onclick={() => (tab = "computer")}
              >{t("perf.computer")}</button
            >
            <button role="tab" aria-selected={tab === "game"} onclick={() => (tab = "game")}
              >{t("perf.numbers")}</button
            >
          </div>
        {/if}
        {#if session && !game && tab === "game"}
          <GameNumbers {session} />
        {:else if snap}
          <Computer {live} {snap} />
        {:else if !live.error}
          <Skeleton rows={4} height="3rem" />
        {/if}
      </section>
    </div>
  </div>
</div>

<style>
  .perf-page {
    --page-w: 140rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    container-type: inline-size;
  }
  .alert {
    flex: none;
  }
  .board {
    display: grid;
    flex: 1 0 auto;
    gap: var(--sp-4);
  }
  .poster,
  .panel {
    display: flex;
    flex-direction: column;
    min-width: 0;
    border-radius: var(--r-lg);
  }
  .poster {
    gap: var(--sp-4);
    padding: var(--sp-5) var(--sp-6);
    background:
      radial-gradient(
        circle at 100% 0,
        color-mix(in srgb, var(--c-accent) 48%, transparent),
        transparent 70%
      ),
      color-mix(in srgb, var(--c-surface) 92%, transparent);
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 55%, var(--c-border));
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-2);
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  .side {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
  }
  .panel {
    flex: 1;
    gap: var(--sp-4);
    padding: var(--sp-4) var(--sp-5);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .panel > .segmented {
    align-self: flex-start;
  }
  @container (min-width: 60rem) {
    .board {
      grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    }
    /* Beside a long column it stays in sight, with its button. */
    .poster {
      position: sticky;
      top: 0;
      min-height: 27rem;
      max-height: calc(100vh - 5rem);
    }
  }
</style>
