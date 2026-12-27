<script lang="ts">
  // The Start page. It has three looks, chosen in "Customize home screen" (`layout.homeStyle`),
  // each in a file of its own in home/; what they share (the last places, which one is chosen)
  // is in home/start.svelte.ts.
  import Icon from "../components/Icon.svelte";
  import FriendsCorner from "./home/FriendsCorner.svelte";
  import IslandStart from "./home/IslandStart.svelte";
  import NamesStart from "./home/NamesStart.svelte";
  import ViewStart from "./home/ViewStart.svelte";
  import { start } from "./home/start.svelte";
  import { layout } from "../stores/layout.svelte";
  import { followPlaces, places } from "../stores/places.svelte";
  import { ui } from "../stores/ui.svelte";
  import { t } from "../i18n/index.svelte";

  const LOOKS = { view: ViewStart, names: NamesStart, island: IslandStart };
  const Look = $derived(LOOKS[layout.homeStyle]);
  const friends = $derived(layout.home.some((b) => b.id === "friends" && b.visible));

  // After a game: back to the newest place, where the player just was.
  followPlaces(() => start.forget());
</script>

<!-- Until the places are read, the page would name the wrong one for a moment. -->
{#if places.loaded || layout.homeStyle === "island"}<Look />{/if}

<div class="corner">
  {#if friends}<FriendsCorner />{/if}
  <button
    class="icon-btn customize"
    onclick={() => (ui.customize = "home")}
    aria-label={t("layout.homeTitle")}
    title={t("layout.homeTitle")}><Icon name="sliders" size={17} /></button
  >
</div>

<style>
  .corner {
    position: absolute;
    top: var(--sp-3);
    right: var(--sp-3);
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    max-width: 60%;
  }
  .customize {
    /* Its own ground: it may lie on a picture. */
    background: color-mix(in srgb, var(--c-surface) 72%, transparent);
    opacity: 0.85;
  }
  .customize:hover,
  .customize:focus-visible {
    opacity: 1;
  }
</style>
