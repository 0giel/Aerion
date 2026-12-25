<script lang="ts">
  // Play statistics: headline tiles, then ranked bar lists (one series each, accent colour).
  import Icon from "../components/Icon.svelte";
  import InstanceIcon from "../components/InstanceIcon.svelte";
  import { router } from "../stores/router.svelte";
  import { commands, imgUrl, loaderLabel, type LoaderKind } from "../api";
  import type { Stats_Serialize as Stats } from "../bindings";
  import { formatDate, formatDecimal, formatPlayTime, i18n, t } from "../i18n/index.svelte";
  import { badges, months, records, servers, weekdays, type Play } from "../playBadges";

  let stats = $state.raw<Stats | null>(null);
  let failed = $state(false);
  let plays = $state.raw<Play[] | null>(null);

  $effect(() => {
    commands
      .playStats()
      .then((s) => (stats = s))
      .catch(() => (failed = true));
    commands
      .playHistory()
      .then((h) => (plays = h))
      .catch(() => (plays = []));
  });
  /** Badges are hidden for now (owner, 2026-12-19); the code stays for later. */
  const SHOW_BADGES = false;
  const badgeList = $derived(SHOW_BADGES && plays ? badges(plays) : []);
  const earned = $derived(badgeList.filter((b) => b.earned).length);
  const week = $derived(plays ? weekdays(plays) : []);
  const maxWeek = $derived(Math.max(0, ...week));
  const year = $derived(plays ? months(plays) : []);
  const maxMonth = $derived(Math.max(0, ...year.map((m) => m[2])));
  const topServers = $derived(plays ? servers(plays).slice(0, 8) : []);
  const maxServer = $derived(topServers[0]?.secs ?? 0);
  const rec = $derived(plays?.length ? records(plays) : null);
  const DAYS = ["mon", "tue", "wed", "thu", "fri", "sat", "sun"];
  const monthName = (y: number, m: number) =>
    new Date(y, m, 1).toLocaleDateString(i18n.locale, { month: "short" }).replace(".", "");

  const hours = (secs: number) =>
    secs < 3600 ? formatPlayTime(secs) : t("time.hours", { n: formatDecimal(secs / 3600) });
  const share = (v: number, max: number) => (max > 0 ? Math.max(2, (v / max) * 100) : 0);
  const topInstances = $derived(stats?.instances.filter((i) => i.playSecs > 0).slice(0, 8) ?? []);
  const maxInstance = $derived(topInstances[0]?.playSecs ?? 0);
  const versions = $derived(stats?.versions.slice(0, 8) ?? []);
  const maxVersion = $derived(Math.max(0, ...versions.map((v) => v.playSecs)));
  const loaders = $derived(stats?.loaders ?? []);
  const maxLoader = $derived(Math.max(0, ...loaders.map((v) => v.playSecs)));
  const maxMod = $derived(stats?.mods[0]?.instances ?? 0);
</script>

<div class="page stats">
  <header class="page-header"><h1>{t("stats.title")}</h1></header>

  {#if failed}
    <div class="empty"><p>{t("stats.failed")}</p></div>
  {:else if !stats}
    <div class="empty"><span class="spinner"></span></div>
  {:else}
    <div class="tiles sheet">
      {#each [["clock", hours(stats.totalPlaySecs), "stats.playTime"], ["play", String(stats.totalLaunches), "stats.launches"], ["grid", String(stats.instanceCount), "stats.instances"], ["globe", String(stats.worldCount), "stats.worlds"], ["image", String(stats.screenshotCount), "stats.screenshots"], ["package", String(stats.modCount), "stats.mods"]] as [icon, value, label] (label)}
        <div class="tile card">
          <span class="tile-icon"><Icon name={icon} size={18} /></span>
          <strong class="value">{value}</strong>
          <span class="small muted">{t(label)}</span>
        </div>
      {/each}
    </div>

    {#if SHOW_BADGES && plays}
      <section class="card col gap-3 badges-card">
        <div class="row between">
          <h3>{t("stats.badges.title")}</h3>
          <span class="small muted">{t("stats.badges.count", { n: earned, all: badgeList.length })}</span>
        </div>
        <div class="badges">
          {#each badgeList as b (b.id)}
            <div class="badge-tile" class:earned={b.earned} title={t(`stats.badges.${b.id}.how`)}>
              <span class="badge-icon"><Icon name={b.icon} size={20} /></span>
              <span class="col grow" style="min-width:0">
                <strong>{t(`stats.badges.${b.id}.name`)}</strong>
                <span class="tiny muted">{t(`stats.badges.${b.id}.how`)}</span>
                {#if b.earned}
                  <span class="tiny got"
                    ><Icon name="check" size={11} />{t(`stats.badges.${b.id}.got`, b.params)}</span
                  >
                {:else}
                  <span class="track small-track"
                    ><span class="fill" style:width="{Math.round(b.progress * 100)}%"></span></span
                  >
                {/if}
              </span>
            </div>
          {/each}
        </div>
        <span class="tiny faint">{t("stats.badges.hint")}</span>
      </section>
    {/if}

    <div class="grid">
      {#if plays?.length}
        <section class="card col gap-3">
          <h3>{t("stats.weekdays")}</h3>
          <div class="cols">
            {#each week as secs, i (i)}
              <div class="col-bar" title="{t(`stats.days.${DAYS[i]}`)}: {hours(secs)}">
                <span class="col-track"
                  ><span class="col-fill" class:top={secs === maxWeek} style:height="{share(secs, maxWeek)}%"
                  ></span></span
                >
                <span class="tiny muted">{t(`stats.days.${DAYS[i]}`)}</span>
              </div>
            {/each}
          </div>
          <h3>{t("stats.months")}</h3>
          <div class="cols">
            {#each year as [y, m, secs] (`${y}-${m}`)}
              <div class="col-bar" title="{monthName(y, m)} {y}: {hours(secs)}">
                <span class="col-track"
                  ><span
                    class="col-fill"
                    class:top={secs === maxMonth}
                    style:height="{share(secs, maxMonth)}%"
                  ></span></span
                >
                <span class="tiny muted">{monthName(y, m)}</span>
              </div>
            {/each}
          </div>
        </section>
        <div class="stack">
          <section class="card col gap-3">
            <h3>{t("stats.servers")}</h3>
            {#if !topServers.length}
              <p class="small muted">{t("stats.noServers")}</p>
            {:else}
              <ol class="bars">
                {#each topServers as sv (sv.host)}
                  <li class="bar-row static" title="{sv.host}: {hours(sv.secs)}">
                    <span class="label truncate">{sv.host}</span>
                    <span class="track"
                      ><span class="fill" style:width="{share(sv.secs, maxServer)}%"></span></span
                    >
                    <span class="num">{hours(sv.secs)}</span>
                  </li>
                {/each}
              </ol>
            {/if}
          </section>
          {#if rec?.longest}
            <section class="card col gap-3">
              <h3>{t("stats.records.title")}</h3>
              <dl class="records">
                <div>
                  <dt class="small muted">{t("stats.records.longest")}</dt>
                  <dd>
                    <strong>{formatPlayTime(rec.longest.secs)}</strong>
                    <span class="tiny muted">{formatDate(rec.longest.start)}</span>
                  </dd>
                </div>
                <div>
                  <dt class="small muted">{t("stats.records.average")}</dt>
                  <dd><strong>{formatPlayTime(rec.average)}</strong></dd>
                </div>
                <div>
                  <dt class="small muted">{t("stats.records.streak")}</dt>
                  <dd><strong>{t("stats.records.streakDays", { n: rec.streak })}</strong></dd>
                </div>
                {#if rec.hour !== null}
                  <div>
                    <dt class="small muted">{t("stats.records.hour")}</dt>
                    <dd><strong>{t("stats.records.hourValue", { h: rec.hour })}</strong></dd>
                  </div>
                {/if}
              </dl>
            </section>
          {/if}
        </div>
      {/if}
      <div class="stack">
        <section class="card col gap-3">
          <h3>{t("stats.mostPlayed")}</h3>
          {#if !topInstances.length}
            <p class="small muted">{t("stats.noPlayYet")}</p>
          {:else}
            <ol class="bars">
              {#each topInstances as i (i.id)}
                <li>
                  <button
                    class="bar-row"
                    title={t("stats.instanceTip", { name: i.name, time: hours(i.playSecs), n: i.launches })}
                    onclick={() => router.go("instance", { id: i.id })}
                  >
                    <InstanceIcon
                      name={i.name}
                      loader={i.loader as LoaderKind}
                      icon={i.icon}
                      id={i.id}
                      size={26}
                    />
                    <span class="label truncate">{i.name}</span>
                    <span class="track"
                      ><span class="fill" style:width="{share(i.playSecs, maxInstance)}%"></span></span
                    >
                    <span class="num">{hours(i.playSecs)}</span>
                  </button>
                </li>
              {/each}
            </ol>
          {/if}
        </section>

        <section class="card col gap-3">
          <h3>{t("stats.versions")}</h3>
          <ol class="bars">
            {#each versions as v (v.key)}
              <li
                class="bar-row static"
                title={t("stats.groupTip", { name: v.key, time: hours(v.playSecs), n: v.instances })}
              >
                <span class="label truncate">{v.key}</span>
                <span class="track"
                  ><span class="fill" style:width="{share(v.playSecs, maxVersion)}%"></span></span
                >
                <span class="num">{hours(v.playSecs)}</span>
              </li>
            {/each}
          </ol>
          <h3>{t("stats.loaders")}</h3>
          <ol class="bars">
            {#each loaders as l (l.key)}
              <li
                class="bar-row static"
                title={t("stats.groupTip", {
                  name: loaderLabel(l.key),
                  time: hours(l.playSecs),
                  n: l.instances,
                })}
              >
                <span class="label truncate">{loaderLabel(l.key)}</span>
                <span class="track"
                  ><span class="fill" style:width="{share(l.playSecs, maxLoader)}%"></span></span
                >
                <span class="num">{hours(l.playSecs)}</span>
              </li>
            {/each}
          </ol>
        </section>
      </div>

      <section class="card col gap-3 wide">
        <h3>{t("stats.topMods")}</h3>
        {#if !stats.mods.length}
          <p class="small muted">{t("stats.noMods")}</p>
        {:else}
          <ol class="bars mods">
            {#each stats.mods as m (m.title)}
              <li class="bar-row static" title={t("stats.modTip", { name: m.title, n: m.instances })}>
                {#if m.iconUrl}<img
                    class="mod-icon"
                    src={imgUrl(m.iconUrl)}
                    alt=""
                    loading="lazy"
                  />{:else}<span class="mod-icon"><Icon name="package" size={14} /></span>{/if}
                <span class="label truncate">{m.title}</span>
                <span class="track"
                  ><span class="fill" style:width="{share(m.instances, maxMod)}%"></span></span
                >
                <span class="num">{t("stats.inInstances", { n: m.instances })}</span>
              </li>
            {/each}
          </ol>
        {/if}
      </section>
    </div>
  {/if}
</div>

<style>
  .tiles {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(9.5rem, 1fr));
    gap: var(--sp-3);
    margin-bottom: var(--sp-4);
  }
  .tile {
    display: flex;
    flex-direction: column;
    gap: 0.2rem;
  }
  .tile-icon {
    color: var(--c-accent);
  }
  .value {
    font-size: 1.6rem;
    line-height: 1.2;
    font-variant-numeric: tabular-nums;
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(22rem, 1fr));
    gap: var(--sp-4);
    align-items: start;
  }
  .wide {
    grid-column: 1 / -1;
  }
  /* Cards stacked in one column of the grid, so short cards don't leave a hole beside a tall one. */
  .stack {
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
    min-width: 0;
  }
  .records {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
    margin: 0;
  }
  .records dd {
    margin: 0.15rem 0 0;
    display: flex;
    flex-direction: column;
  }
  .bars {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    gap: 2px;
  }
  .mods {
    grid-template-columns: repeat(auto-fit, minmax(20rem, 1fr));
    column-gap: var(--sp-4);
  }
  .bar-row {
    display: grid;
    grid-template-columns: auto minmax(5rem, 10rem) 1fr auto;
    align-items: center;
    gap: var(--sp-2);
    width: 100%;
    padding: 0.3rem 0.4rem;
    border: 0;
    border-radius: var(--r-sm);
    background: none;
    color: inherit;
    text-align: left;
  }
  .bar-row.static {
    grid-template-columns: minmax(5rem, 10rem) 1fr auto;
  }
  .mods .bar-row.static {
    grid-template-columns: auto minmax(5rem, 12rem) 1fr auto;
  }
  button.bar-row {
    cursor: pointer;
  }
  .bar-row:hover {
    background: var(--c-surface-2);
  }
  .label {
    font-size: 0.9em;
  }
  .track {
    height: 8px;
    border-radius: 4px;
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
    overflow: hidden;
  }
  .fill {
    display: block;
    height: 100%;
    border-radius: 4px;
    background: var(--c-accent);
  }
  .num {
    font-size: 0.85em;
    color: var(--c-text-muted);
    font-variant-numeric: tabular-nums;
    white-space: nowrap;
  }
  .badges-card {
    margin-bottom: var(--sp-4);
  }
  .badges {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(max(15rem, 30%), 1fr));
    gap: var(--sp-2);
  }
  .badge-tile {
    display: flex;
    gap: var(--sp-3);
    align-items: flex-start;
    padding: var(--sp-3);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
    opacity: 0.7;
  }
  .badge-tile.earned {
    opacity: 1;
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 55%, transparent);
  }
  .badge-icon {
    width: 2.4rem;
    height: 2.4rem;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: var(--r-md);
    color: var(--c-text-muted);
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
  }
  .earned .badge-icon {
    color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
  }
  .got {
    display: inline-flex;
    align-items: center;
    gap: 0.25rem;
    color: var(--c-accent);
    margin-top: 0.2rem;
  }
  .small-track {
    height: 5px;
    margin-top: 0.45rem;
  }
  .cols {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 1fr;
    gap: 0.35rem;
    align-items: end;
  }
  .col-bar {
    display: grid;
    justify-items: center;
    gap: 0.25rem;
  }
  .col-track {
    width: 100%;
    max-width: 2.2rem;
    height: 5.5rem;
    display: flex;
    align-items: flex-end;
    border-radius: 4px;
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
    overflow: hidden;
  }
  .col-fill {
    display: block;
    width: 100%;
    border-radius: 4px;
    background: var(--c-accent);
  }
  .mod-icon {
    width: 22px;
    height: 22px;
    border-radius: var(--r-sm);
    display: grid;
    place-items: center;
    background: var(--c-surface-2);
    object-fit: cover;
  }

  /* "Sky" pages: the numbers on one strip, three columns that fill the page, taller charts with
     only the best day and month in the full accent. */
  :global(:root[data-pages="sky"]) .stats {
    container-type: inline-size;
  }
  :global(:root[data-pages="sky"]) .tiles {
    grid-template-columns: repeat(3, 1fr);
    gap: 0;
  }
  :global(:root[data-pages="sky"]) .tile {
    padding: var(--sp-4);
  }
  :global(:root[data-pages="sky"]) .value {
    font-size: 1.5rem;
    white-space: nowrap;
  }
  :global(:root[data-pages="sky"]) .col-track {
    max-width: none;
    height: 8.5rem;
  }
  :global(:root[data-pages="sky"]) .col-fill:not(.top) {
    background: color-mix(in srgb, var(--c-accent) 45%, transparent);
  }
  /* The bar shares a narrow column with the name instead of vanishing. */
  :global(:root[data-pages="sky"]) .bar-row {
    grid-template-columns: auto minmax(0, 1.2fr) minmax(2rem, 1fr) auto;
  }
  :global(:root[data-pages="sky"]) .bar-row.static {
    grid-template-columns: minmax(0, 1.2fr) minmax(2rem, 1fr) auto;
  }
  /* How many instances have a mod is a small number: the bar said nothing more. */
  :global(:root[data-pages="sky"]) .mods .bar-row.static {
    grid-template-columns: auto minmax(0, 1fr) auto;
  }
  :global(:root[data-pages="sky"]) .mods .track {
    display: none;
  }
  @container (min-width: 56rem) {
    :global(:root[data-pages="sky"]) .tiles {
      grid-template-columns: repeat(6, 1fr);
    }
    :global(:root[data-pages="sky"]) .tile + .tile {
      border-left: 1px solid var(--c-border) !important;
    }
    :global(:root[data-pages="sky"]) .grid {
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }
  }
</style>
