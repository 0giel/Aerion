<script lang="ts">
  // The home screen of the new layout: one sky scene across the page, the greeting and quick
  // actions over it, and a dock along the bottom with the instances and the Play button.
  // It follows the same "Customize home" choices as the classic one (Home.svelte).
  import AdSlot from "../../components/AdSlot.svelte";
  import Icon from "../../components/Icon.svelte";
  import Scenery from "./Scenery.svelte";
  import Dock from "./Dock.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  const account = $derived(app.selectedAccount);
  const blocks = $derived(layout.home.filter((b) => b.visible));
  const totalSecs = $derived(app.instances.reduce((n, i) => n + i.playTimeSecs, 0));
  const lastPlayed = $derived(
    app.instances.filter((i) => i.lastPlayed).sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0))[0],
  );
  const actions = [
    { key: "home.actions.newInstance", icon: "plus", run: () => (ui.newInstanceOpen = true) },
    { key: "home.actions.mods", icon: "navMods", run: () => router.go("mods") },
    { key: "home.actions.hud", icon: "monitor", run: () => router.go("hud"), tour: "hud" },
    { key: "home.actions.skins", icon: "navSkins", run: () => router.go("skins") },
  ];
  // The island stands on the side the player chose, the words on the other.
  const focus = $derived(layout.player === "left" ? "34%" : "66%");
</script>

<div class="stage-home" data-player={layout.player}>
  <div class="sky-area">
    {#if layout.player !== "hidden"}
      <div class="scene" aria-hidden="true"><Scenery {focus} /></div>
    {/if}
    <div class="words fade-up">
      {#each blocks as b (b.id)}
        {#if b.id === "greeting"}
          <div>
            <p class="kicker">{account ? t("home.welcomeBack") : "Aerion"}</p>
            <h1>{account ? account.username : t("home.greetingAnon")}</h1>
            {#if !account}
              <button class="btn sm sign-in" onclick={() => router.go("accounts")}
                >{t("home.signInHint")}</button
              >
            {/if}
          </div>
        {:else if b.id === "actions"}
          <div class="actions">
            {#each actions as a (a.key)}
              <button class="btn action" onclick={a.run} data-tour={"tour" in a ? a.tour : undefined}
                ><Icon name={a.icon} size={18} /><span>{t(a.key)}</span></button
              >
            {/each}
          </div>
        {:else if b.id === "summary"}
          <div class="summary card">
            <div><strong>{formatPlayTime(totalSecs)}</strong><span>{t("stats.playTime")}</span></div>
            <div><strong>{app.instances.length}</strong><span>{t("stats.instances")}</span></div>
            <div>
              <strong class="truncate">{lastPlayed?.name ?? "—"}</strong>
              <span>{lastPlayed ? formatRelative(lastPlayed.lastPlayed) : t("home.noPlayYet")}</span>
            </div>
          </div>
        {/if}
      {/each}
      <AdSlot slot="home" />
    </div>
    <button
      class="icon-btn customize"
      onclick={() => (ui.customize = "home")}
      aria-label={t("layout.homeTitle")}
      title={t("layout.homeTitle")}><Icon name="sliders" size={17} /></button
    >
  </div>
  <Dock />
</div>

<style>
  .stage-home {
    flex: 1;
    min-height: 0;
    container-type: inline-size;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    padding: 0 var(--sp-5) var(--sp-4);
    overflow: auto;
  }
  .sky-area {
    position: relative;
    flex: 1;
    min-height: 20rem;
  }
  .scene {
    position: absolute;
    inset: 0 calc(-1 * var(--sp-5));
  }
  .words {
    position: relative;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: flex-start;
    gap: var(--sp-4);
    height: 100%;
    width: min(25rem, 100%);
    padding-left: var(--sp-4);
    pointer-events: none;
  }
  .words > :global(*) {
    pointer-events: auto;
  }
  .stage-home[data-player="left"] .words {
    margin-left: auto;
  }
  .stage-home[data-player="hidden"] .words {
    margin-inline: auto;
    align-items: center;
    text-align: center;
    padding-left: 0;
  }
  .kicker {
    margin: 0 0 0.35rem;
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
  .sign-in {
    margin-top: var(--sp-3);
  }
  .actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-2);
    width: 100%;
  }
  .action {
    justify-content: flex-start;
    min-width: 0;
  }
  .summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: var(--sp-3);
    width: 100%;
    padding: var(--sp-2) var(--sp-3);
  }
  .summary div {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
  .summary span {
    font-size: 0.75rem;
    color: var(--c-text-muted);
  }
  .customize {
    position: absolute;
    top: var(--sp-3);
    right: 0;
    opacity: 0.55;
  }
  .customize:hover,
  .customize:focus-visible {
    opacity: 1;
  }
  /* By the page's own width: a side menu leaves it much less than the window has. The island
     then gets the room beside the words instead of passing under them. */
  @container (max-width: 860px) {
    .words {
      width: 15rem;
      padding-left: 0;
    }
    .actions {
      grid-template-columns: 1fr;
    }
    .scene {
      left: 15rem;
    }
    .stage-home[data-player="left"] .scene {
      left: calc(-1 * var(--sp-5));
      right: 15rem;
    }
    .scene :global(.scenery) {
      --focus: 50% !important;
    }
    .stage-home[data-player="hidden"] .words {
      width: min(25rem, 100%);
    }
  }
  @container (max-width: 560px) {
    .scene {
      display: none;
    }
    .words {
      width: 100%;
    }
  }
</style>
