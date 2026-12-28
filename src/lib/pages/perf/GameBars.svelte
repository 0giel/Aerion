<script lang="ts">
  // The average FPS of the last games, oldest first, on one scale; it also picks which game the page
  // shows. Games of other instances are paler: their numbers do not compare with the shown one's.
  import Icon from "../../components/Icon.svelte";
  import type { SessionSummary_Serialize as SessionSummary } from "../../bindings";
  import { formatRelative, i18n, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";

  let {
    sessions,
    session,
    onpick,
    onclear,
  }: {
    /** Newest first. */
    sessions: SessionSummary[];
    session: SessionSummary;
    onpick: (s: SessionSummary) => void;
    onclear: () => void;
  } = $props();

  /** With more bars than this there is only room for the pointed one's number and day. */
  const ROOMY = 8;
  const DAY = 86_400_000;

  const games = $derived([...sessions].reverse());
  const most = $derived(Math.max(1, ...sessions.map((s) => s.fpsAvg ?? 0)));

  /** The weekday within a week, then the date. */
  function day(secs: number): string {
    const recent = Date.now() - secs * 1000 < 6 * DAY;
    const how: Intl.DateTimeFormatOptions = recent
      ? { weekday: "short" }
      : { day: "numeric", month: "numeric" };
    return new Intl.DateTimeFormat(i18n.locale, how).format(secs * 1000);
  }
  const about = (s: SessionSummary) =>
    `${s.instanceName} · ${formatRelative(s.ended)} · ${s.fpsAvg === null ? "—" : `${s.fpsAvg} FPS`}`;
</script>

<section>
  <header>
    <span>{t("perf.bars")}</span>
    <button
      class="icon-btn"
      title={t("perf.clearSessions")}
      aria-label={t("perf.clearSessions")}
      onclick={onclear}><Icon name="trash" size={16} /></button
    >
  </header>
  <ul class:roomy={games.length <= ROOMY}>
    {#each games as s, i (`${s.ended}/${s.instanceId}`)}
      <li>
        <button
          aria-pressed={s === session}
          class:other={s.instanceId !== session.instanceId}
          title={about(s)}
          aria-label={about(s)}
          onclick={() => onpick(s)}
        >
          <span class="room">
            <span
              class="bar"
              style:height="{((s.fpsAvg ?? 0) / most) * 100}%"
              {@attach enter({ at: i, y: 18 })}><b>{s.fpsAvg ?? "—"}</b></span
            >
          </span>
          <span class="day">{day(s.ended)}</span>
        </button>
      </li>
    {/each}
  </ul>
</section>

<style>
  header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    color: var(--c-text-muted);
    font-size: 0.92rem;
  }
  ul {
    display: grid;
    grid-auto-columns: minmax(0, 7rem);
    grid-auto-flow: column;
    gap: 3px;
    height: 8.5rem;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  ul.roomy {
    gap: var(--sp-2);
  }
  button:not(.icon-btn) {
    display: flex;
    flex-direction: column;
    width: 100%;
    height: 100%;
    padding: 0;
    border: 0;
    background: none;
    color: inherit;
    cursor: pointer;
  }
  .room {
    display: flex;
    flex: 1;
    align-items: flex-end;
    /* For the number over the highest bar. */
    padding-top: 1.5rem;
  }
  .bar {
    position: relative;
    width: 100%;
    /* A game without a measured FPS still has something to click. */
    min-height: 4px;
    border-radius: 4px 4px 0 0;
    background: color-mix(in srgb, var(--c-accent) 48%, var(--c-surface));
  }
  .other .bar {
    background: color-mix(in srgb, var(--c-text) 22%, var(--c-surface));
  }
  [aria-pressed="true"] .bar {
    background: var(--c-accent);
  }
  button:hover .bar {
    filter: brightness(1.15);
  }
  b {
    position: absolute;
    bottom: calc(100% + 0.15rem);
    left: 50%;
    font-size: 0.88rem;
    font-weight: 650;
    transform: translateX(-50%);
  }
  .day {
    height: 1.4em;
    margin-top: 0.3rem;
    color: var(--c-text-muted);
    font-size: 0.82rem;
    line-height: 1.4;
    text-align: center;
    white-space: nowrap;
  }
  /* Many bars: only the shown game says its number and day, or the one under the mouse. */
  ul:not(.roomy) :is(b, .day) {
    opacity: 0;
  }
  ul:not(.roomy):not(:hover) [aria-pressed="true"] :is(b, .day),
  ul:not(.roomy) button:is(:hover, :focus-visible) :is(b, .day) {
    opacity: 1;
  }
  ul:not(.roomy) .day {
    display: flex;
    justify-content: center;
  }
</style>
