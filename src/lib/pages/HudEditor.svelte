<script lang="ts">
  // The HUD and the game features of the Aerion mod. The game's screen stands for the game: modules are
  // dragged into place there, and set in the list beside it. Changes are saved as they are made and a
  // running game picks them up within a second. The parts are in ../hud/, what is edited in
  // hud/hud.svelte.ts.
  import MoreMenu from "../components/MoreMenu.svelte";
  import Skeleton from "../components/Skeleton.svelte";
  import Toggle from "../components/Toggle.svelte";
  import FeatureList from "../hud/FeatureList.svelte";
  import GameScreen from "../hud/GameScreen.svelte";
  import { Hud } from "../hud/hud.svelte";
  import LookPanel from "../hud/LookPanel.svelte";
  import ModuleList from "../hud/ModuleList.svelte";
  import { PRESETS } from "../hud/modules";
  import ModuleSettings from "../hud/ModuleSettings.svelte";
  import { screenWidth } from "../hud/place";
  import Profiles from "../hud/Profiles.svelte";
  import QuickBar from "../hud/QuickBar.svelte";
  import { t } from "../i18n/index.svelte";
  import { remPx } from "../rem";
  import { enter } from "../motion";

  const hud = new Hud();
  $effect(() => {
    void hud.load();
  });

  const TABS = ["modules", "look", "features"] as const;
  let tab = $state<(typeof TABS)[number]>("modules");
  const presets = Object.keys(PRESETS).map((id) => ({
    icon: "grid",
    text: t(`hudEditor.presets.${id}`),
    run: () => hud.usePreset(id),
  }));

  // Sizes in `rem`: the bar under the game's screen, the settings beside it, and the room they need to
  // stand beside the list instead of under a row.
  const [BAR, GAP, TWO_PANES] = [5.8, 1, 46];
  let [w, h] = $state([0, 0]);
  const rem = $derived((void w, remPx()));
  const side = $derived(Math.min(25 * rem, Math.max(20 * rem, w * 0.3)));
  const screen = $derived(screenWidth({ w, h }, BAR * rem, side, GAP * rem));
  const beside = $derived(w - screen - GAP * rem > TWO_PANES * rem);

  const chosen = $derived(hud.module(hud.selected));

  function onkeydown(e: KeyboardEvent) {
    const writing = (e.target as Element).closest?.("input:not([type=range]), textarea");
    if ((e.ctrlKey || e.metaKey) && !e.shiftKey && e.key.toLowerCase() === "z" && !writing) {
      e.preventDefault();
      hud.undo();
    }
  }
</script>

<svelte:window onfocus={() => hud.load()} {onkeydown} />

<div class="page enters">
  <header>
    <h1>{t("hudEditor.title")}</h1>
    <div class="segmented" role="tablist">
      {#each TABS as x (x)}
        <button role="tab" aria-selected={tab === x} onclick={() => (tab = x)}
          >{t(`hudEditor.tabs.${x}`)}</button
        >
      {/each}
    </div>
    {#if hud.cfg}
      {@const cfg = hud.cfg}
      <!-- The features are the same in every profile. -->
      {#if tab !== "features"}<Profiles {hud} />{/if}
      <div class="end">
        {#if tab !== "features"}
          <MoreMenu items={presets} down button={{ icon: "grid", text: t("hudEditor.presetsLabel") }} />
        {/if}
        <label>
          {t("hudEditor.enabled")}
          <Toggle
            label={t("hudEditor.enabled")}
            checked={cfg.enabled}
            onchange={(on) => ((cfg.enabled = on), hud.changed())}
          />
        </label>
      </div>
    {/if}
  </header>

  {#if !hud.cfg}
    <Skeleton rows={4} height="3rem" />
  {:else if tab === "features"}
    <FeatureList {hud} cfg={hud.cfg} />
  {:else}
    <div class="main" bind:clientWidth={w} bind:clientHeight={h}>
      <div class="game" style:width="{screen}px" {@attach enter({ x: -16, y: 0 })}>
        <GameScreen {hud} />
        <QuickBar {hud} />
      </div>
      {#if tab === "look"}
        <div class="pane" {@attach enter({ at: 1 })}>
          <div class="scroll"><LookPanel {hud} cfg={hud.cfg} /></div>
        </div>
      {:else}
        <div class="pane" {@attach enter({ at: 1 })}><ModuleList {hud} {beside} /></div>
        {#if beside && chosen}
          {@const id = hud.selected}
          <div class="pane" {@attach enter({ of: id, at: 2 })}>
            <div class="who">
              <h2 class="truncate">{t(`hudEditor.modules.${id}`)}</h2>
              <Toggle
                label={t(`hudEditor.modules.${id}`)}
                checked={chosen.enabled}
                onchange={(on) => hud.turn(id, on)}
              />
            </div>
            <div class="scroll">
              <p>{t(`hudEditor.about.${id}`)}</p>
              {#key id}<ModuleSettings {hud} {id} m={chosen} />{/key}
            </div>
          </div>
        {/if}
      {/if}
    </div>
  {/if}
</div>

<style>
  .page {
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  header {
    position: relative;
    z-index: 2;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  .end,
  .end label {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
  }
  .end {
    margin-left: auto;
  }
  .end label {
    font-weight: 600;
  }
  .main {
    display: flex;
    flex: 1;
    gap: 1rem;
    min-height: 0;
  }
  .game {
    display: grid;
    flex: none;
    /* The bar fills the room that the picture leaves, up to a point. */
    grid-template-rows: max-content minmax(max-content, 9rem);
    align-content: start;
    gap: 1rem;
    min-height: 0;
    padding: 1px;
    overflow: hidden auto;
    container: game / inline-size;
  }
  .pane {
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    padding: var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .scroll {
    flex: 1;
    min-height: 0;
    margin-right: calc(-1 * var(--sp-3));
    padding-right: var(--sp-3);
    overflow: hidden auto;
  }
  .who {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-3);
  }
  h2 {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.6rem;
    font-weight: 800;
    letter-spacing: -0.03em;
  }
  .scroll p {
    margin: 0 0 var(--sp-2);
    color: var(--c-text-muted);
  }
</style>
