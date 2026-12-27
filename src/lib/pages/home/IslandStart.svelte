<script lang="ts">
  // Start, "island" look: greeting, Play and the last instances beside the player's island. Its
  // parts can be hidden and put in another order ("Customize home screen").
  import AdSlot from "../../components/AdSlot.svelte";
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import News from "./News.svelte";
  import PlayBlock from "./PlayBlock.svelte";
  import Scene from "./Scene.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { instanceVersionLabel } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  const account = $derived(app.selectedAccount);
  const current = $derived(app.lastInstance);
  const recent = $derived(start.instances.slice(0, 5));
  const hasFavorites = $derived(app.instances.some((i) => i.favorite));
  const blocks = $derived(layout.home.filter((b) => b.visible));
  const totalSecs = $derived(app.instances.reduce((n, i) => n + i.playTimeSecs, 0));
  const lastPlayed = $derived(
    app.instances.filter((i) => i.lastPlayed).sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0))[0] ??
      null,
  );
  const actions = [
    { key: "home.actions.newInstance", icon: "plus", run: () => (ui.newInstanceOpen = true) },
    { key: "home.actions.mods", icon: "navMods", run: () => router.go("mods") },
    { key: "home.actions.hud", icon: "monitor", run: () => router.go("hud"), tour: "hud" },
    { key: "home.actions.skins", icon: "navSkins", run: () => router.go("skins") },
  ];
</script>

<div class="island-start" data-player={layout.player}>
  <section class="main fade-up">
    {#each blocks as b (b.id)}
      {#if b.id === "greeting"}
        <div class="brand">
          <p class="kicker">{account ? t("home.welcomeBack") : "Aerion"}</p>
          <h1>{account ? account.username : t("home.greetingAnon")}</h1>
        </div>
      {:else if b.id === "play"}
        <PlayBlock />
      {:else if b.id === "news"}
        <News />
      {:else if b.id === "actions"}
        <div class="actions">
          {#each actions as a (a.key)}
            <button class="action" onclick={a.run} data-tour={"tour" in a ? a.tour : undefined}
              ><Icon name={a.icon} size={18} /><span>{t(a.key)}</span></button
            >
          {/each}
        </div>
      {:else if b.id === "summary"}
        <div class="summary">
          <div class="tile card">
            <strong>{formatPlayTime(totalSecs)}</strong><span class="tiny muted">{t("stats.playTime")}</span>
          </div>
          <div class="tile card">
            <strong>{app.instances.length}</strong><span class="tiny muted">{t("stats.instances")}</span>
          </div>
          <div class="tile card">
            <strong class="truncate">{lastPlayed?.name ?? "—"}</strong>
            <span class="tiny muted"
              >{lastPlayed ? formatRelative(lastPlayed.lastPlayed) : t("home.noPlayYet")}</span
            >
          </div>
        </div>
      {:else if b.id === "recent" && recent.length > 1}
        <div class="recent">
          <div class="section-title">{t(hasFavorites ? "home.favoritesAndRecent" : "home.recent")}</div>
          <div class="cards">
            {#each recent as x (x.key)}
              {@const i = x.instance}
              <button
                class="mini card"
                class:current={i.id === current?.id}
                onclick={() => start.choose(x)}
                ondblclick={() => router.go("instance", { id: i.id })}
              >
                <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={34} />
                <span class="col gap-1 grow" style="min-width:0">
                  <span class="truncate strong">{i.name}</span>
                  <span class="tiny faint truncate">{instanceVersionLabel(i)}</span>
                </span>
                {#if i.favorite}<span class="fav-mark"><Icon name="star" size={13} /></span>{/if}
                {#if app.running[i.id]}<span class="live"></span>{/if}
              </button>
            {/each}
          </div>
        </div>
      {/if}
    {/each}
    <AdSlot slot="home" />
  </section>

  {#if layout.player !== "hidden"}
    <aside class="fade-up"><Scene /></aside>
  {/if}
</div>

<style>
  .island-start {
    position: relative;
    height: 100%;
    display: grid;
    /* The left column keeps the width its buttons need; the scene takes the rest, up to half. */
    grid-template-columns: minmax(34.5rem, 1fr) minmax(16rem, 50%);
    padding: var(--sp-5) var(--sp-6);
    overflow: auto;
  }
  .island-start[data-player="left"] {
    grid-template-columns: minmax(16rem, 50%) minmax(34.5rem, 1fr);
  }
  .island-start[data-player="left"] aside {
    order: -1;
  }
  .island-start[data-player="hidden"] {
    grid-template-columns: 1fr;
  }
  .main {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    gap: var(--sp-4);
    min-height: 26rem;
    padding-left: var(--sp-5);
    /* Every block shares one width, so their left and right edges line up. */
    --col: min(35rem, 100%);
  }
  .main > :global(*) {
    width: var(--col);
  }
  .island-start[data-player="hidden"] .main {
    align-items: center;
    padding-left: 0;
  }
  .brand {
    display: flex;
    flex-direction: column;
    gap: 0.35rem;
    min-width: 0;
    max-width: 100%;
  }
  .kicker {
    margin: 0;
    font-family: var(--font-display);
    font-size: 0.72rem;
    font-weight: 600;
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: var(--c-accent);
  }
  h1 {
    font-family: var(--font-display);
    font-size: clamp(2rem, 4.2vw, 3.1rem);
    font-weight: 800;
    letter-spacing: -0.02em;
    line-height: 1.05;
    overflow-wrap: anywhere;
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  .action {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    flex: 1 1 auto;
    justify-content: center;
    min-width: 0;
    white-space: nowrap;
    padding: 0.5rem 0.55rem;
    border: 1px solid transparent;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 70%, transparent);
    color: var(--c-text);
    font-size: 0.84rem;
    cursor: pointer;
    transition:
      border-color var(--dur) var(--ease),
      background var(--dur) var(--ease);
  }
  .action:hover,
  .action:focus-visible {
    border-color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 12%, transparent);
  }
  /* The accent is kept for the main action; secondary icons take it only when pointed at. */
  .action :global(.icon) {
    color: var(--c-text-muted);
    transition: color var(--dur) var(--ease);
  }
  .action:hover :global(.icon),
  .action:focus-visible :global(.icon) {
    color: var(--c-accent);
  }
  .summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: var(--sp-2);
    width: min(32rem, 100%);
  }
  .tile {
    display: flex;
    flex-direction: column;
    gap: 0.15rem;
    min-width: 0;
    padding: var(--sp-2) var(--sp-3);
  }
  .live {
    display: inline-block;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
    box-shadow: 0 0 0 3px color-mix(in srgb, var(--c-success) 25%, transparent);
  }
  aside {
    min-height: 24rem;
  }
  .fav-mark {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav-mark :global(svg) {
    fill: currentColor;
  }
  .recent {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    padding-top: var(--sp-4);
  }
  .cards {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(12.5rem, 1fr));
    gap: var(--sp-2);
  }
  .mini {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0.55rem 0.7rem;
    border-color: transparent;
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    cursor: pointer;
    text-align: left;
    transition:
      border-color var(--dur) var(--ease),
      transform var(--dur) var(--ease);
  }
  .mini:hover {
    transform: translateY(-1px);
    border-color: color-mix(in srgb, var(--c-accent) 40%, var(--c-border));
  }
  .mini.current {
    border-color: color-mix(in srgb, var(--c-accent) 60%, transparent);
  }
  .strong {
    font-weight: 600;
  }
  @media (max-width: 1050px) {
    .island-start {
      grid-template-columns: 1fr;
    }
    aside {
      display: none;
    }
  }
</style>
