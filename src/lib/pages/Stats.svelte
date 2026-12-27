<script lang="ts">
  // Play statistics: on the left a podium of what is played most, on the right the time in all, when
  // it was played, the records and how many of everything there is. What can stand on the podium is
  // in ./stats/rankings.ts.
  import { commands } from "../api";
  import type { Stats_Serialize as Stats } from "../bindings";
  import Icon from "../components/Icon.svelte";
  import TabBar from "../components/TabBar.svelte";
  import { t } from "../i18n/index.svelte";
  import type { Play } from "../playBadges";
  import { followPlaces } from "../stores/places.svelte";
  import { router } from "../stores/router.svelte";
  import Badges from "./stats/Badges.svelte";
  import { hours } from "./stats/format";
  import Numbers from "./stats/Numbers.svelte";
  import PlayChart from "./stats/PlayChart.svelte";
  import Podium from "./stats/Podium.svelte";
  import RankList from "./stats/RankList.svelte";
  import { rankingOf, RANKINGS, type Ranked, type RankingKey } from "./stats/rankings";
  import Records from "./stats/Records.svelte";

  /** Badges are hidden for now (owner, 2026-12-19); the code stays for later. */
  const SHOW_BADGES = false;
  /** How many stand on the podium. */
  const STEPS = 3;

  let stats = $state.raw<Stats | null>(null);
  let failed = $state(false);
  let plays = $state.raw<Play[] | null>(null);
  followPlaces();
  commands
    .playStats()
    .then((s) => (stats = s))
    .catch(() => (failed = true));
  commands
    .playHistory()
    .then((h) => (plays = h))
    .catch(() => (plays = []));

  let key = $state<RankingKey>("instances");
  const tabs = $derived(
    (Object.keys(RANKINGS) as RankingKey[]).map((k) => ({
      key: k,
      icon: RANKINGS[k].icon,
      label: t(`stats.tabs.${k}`),
    })),
  );
  const ranking = $derived(rankingOf(key));
  const items = $derived(stats && plays ? ranking.list(stats, plays) : []);
  const onopen = $derived(
    ranking.opens ? (item: Ranked) => router.go("instance", { id: item.key }) : undefined,
  );
</script>

<div class="page stats-page">
  {#if failed}
    <h1>{t("stats.title")}</h1>
    <div class="empty"><p>{t("stats.failed")}</p></div>
  {:else if !stats || !plays}
    <h1>{t("stats.title")}</h1>
    <div class="empty"><span class="spinner"></span></div>
  {:else}
    <div class="board">
      <div class="side">
        <h1>{t("stats.title")}</h1>
        <TabBar {tabs} tab={key} onpick={(k) => (key = k)} />
        {#if items.length}
          <div class="podium-room">
            <Podium items={items.slice(0, STEPS)} symbol={ranking.icon} of={key} {onopen} />
          </div>
          {#if items.length > STEPS}
            {#key key}
              <RankList
                items={items.slice(STEPS)}
                best={items[0].value}
                first={STEPS + 1}
                symbol={ranking.icon}
                plain={ranking.plain}
                {onopen}
              />
            {/key}
          {/if}
        {:else}
          <div class="nothing"><Icon name={ranking.icon} size={40} />{t(ranking.empty)}</div>
        {/if}
      </div>
      <div class="side">
        <p class="total"><span>{t("stats.playTime")}</span>{hours(stats.totalPlaySecs)}</p>
        <PlayChart {plays} />
        <Records {plays} />
        <Numbers {stats} />
      </div>
    </div>
    {#if SHOW_BADGES}<Badges {plays} />{/if}
  {/if}
</div>

<style>
  .stats-page {
    --page-w: 140rem;
    container-type: inline-size;
  }
  .board {
    display: grid;
    grid-template-rows: minmax(0, 1fr);
    grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
    gap: var(--sp-5);
    height: 100%;
    /* A lower window scrolls instead of squeezing it. */
    min-height: 35rem;
  }
  .side {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  .podium-room {
    display: grid;
    flex: 1 1 0;
    grid-template-rows: minmax(0, 1fr);
    min-height: 0;
  }
  .side > :global(.list) {
    flex: none;
    max-height: 34%;
  }
  .side > :global(.chart) {
    flex: 1 1 0;
    min-height: 0;
  }
  .total {
    display: grid;
    margin: 0;
    color: var(--c-accent);
    font-family: var(--font-display);
    font-size: 3.7rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.045em;
    white-space: nowrap;
    /* Over a theme's picture it stays readable. */
    text-shadow: 0 0 1rem color-mix(in srgb, var(--c-bg) 75%, transparent);
  }
  .total span {
    color: var(--c-text);
    font-family: var(--font);
    font-size: 0.9rem;
    font-weight: 400;
    letter-spacing: 0;
  }
  .nothing {
    display: flex;
    flex: 1;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--sp-3);
    padding: var(--sp-5);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 60%, transparent);
    color: var(--c-text-muted);
    text-align: center;
  }
  /* One under the other. */
  @container (max-width: 50rem) {
    .board {
      grid-template-rows: none;
      grid-template-columns: minmax(0, 1fr);
      height: auto;
    }
    .podium-room {
      flex: none;
      height: 24rem;
    }
    .side > :global(.list) {
      max-height: none;
    }
    .side > :global(.chart) {
      flex: none;
      height: 17rem;
    }
  }
</style>
