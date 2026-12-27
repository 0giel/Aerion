<script lang="ts">
  // The Start page. It has three looks, chosen in "Customize home screen" (`layout.homeStyle`),
  // each in a file of its own in home/; what they share (the last places, which one is chosen)
  // is in home/start.svelte.ts.
  import { untrack } from "svelte";
  import Icon from "../components/Icon.svelte";
  import IslandStart from "./home/IslandStart.svelte";
  import NamesStart from "./home/NamesStart.svelte";
  import ViewStart from "./home/ViewStart.svelte";
  import { start } from "./home/start.svelte";
  import { app } from "../stores/app.svelte";
  import { layout } from "../stores/layout.svelte";
  import { ui } from "../stores/ui.svelte";
  import { t } from "../i18n/index.svelte";

  const LOOKS = { view: ViewStart, names: NamesStart, island: IslandStart };
  const Look = $derived(LOOKS[layout.homeStyle]);

  // Read again when a game ends (the player was somewhere new) or the instances change.
  const running = $derived(Object.keys(app.running).length);
  let before = 0;
  $effect(() => {
    const now = running;
    void app.instances;
    untrack(() => {
      if (now < before) start.forget();
      before = now;
      void start.load();
    });
  });
</script>

<!-- Until the places are read, the page would name the wrong one for a moment. -->
{#if start.loaded || layout.homeStyle === "island"}<Look />{/if}

<button
  class="icon-btn customize"
  onclick={() => (ui.customize = "home")}
  aria-label={t("layout.homeTitle")}
  title={t("layout.homeTitle")}><Icon name="sliders" size={17} /></button
>

<style>
  .customize {
    position: absolute;
    top: var(--sp-3);
    right: var(--sp-3);
    /* Its own ground: it may lie on a picture. */
    background: color-mix(in srgb, var(--c-surface) 72%, transparent);
    opacity: 0.85;
  }
  .customize:hover,
  .customize:focus-visible {
    opacity: 1;
  }
</style>
