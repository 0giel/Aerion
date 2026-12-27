<script lang="ts">
  // Start, "view" look, made like a game's cover: the chosen place's picture over the whole window,
  // the player big in front of it, the place's name with the loud button, and the last places as
  // cards. Without a picture: the island.
  import Icon from "../../components/Icon.svelte";
  import Backdrop from "./Backdrop.svelte";
  import Figure from "../../components/Figure.svelte";
  import GoButton from "./GoButton.svelte";
  import InstancePicker from "./InstancePicker.svelte";
  import News from "./News.svelte";
  import PlaceCards from "./PlaceCards.svelte";
  import Scene from "./Scene.svelte";
  import TargetName from "./TargetName.svelte";
  import { DEFAULT_SKIN } from "../../api";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { enter } from "../../motion";
  import { t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  const account = $derived(app.selectedAccount);
  const shows = $derived((id: string) => layout.home.some((b) => b.id === id && b.visible));
  let pictured = $state(false);
  let picking = $state(false);
  let picker = $state<HTMLElement>();
  /** The width of the player's column. */
  let side = $state(0);
</script>

<Backdrop
  src={start.picture(start.chosen)}
  shade={layout.player === "left" ? "cut-right" : "cut-left"}
  onshown={(on) => (pictured = on)}
/>

<div class="view" class:pictured data-player={layout.player}>
  <section class="hero">
    {#if shows("greeting")}
      <p class="hello" {@attach enter({ x: -22, y: 0 })}>
        {account ? t("home.greeting", { name: account.username }) : t("home.greetingAnon")}
      </p>
    {/if}
    <TargetName target={start.chosen} />
    <div class="buttons" {@attach enter({ at: 3 })}>
      <GoButton />
      {#if app.instances.length}
        <button
          class="btn solid beside"
          bind:this={picker}
          aria-haspopup="listbox"
          aria-expanded={picking}
          onclick={() => (picking = !picking)}
          ><Icon name="navInstances" size={19} />{t("home.otherInstance")}<Icon
            name="chevronDown"
            size={15}
          /></button
        >
        <InstancePicker anchor={picker} bind:open={picking} />
      {/if}
      {#if shows("news")}<News beside />{/if}
    </div>
  </section>
  {#if layout.player !== "hidden"}
    <aside bind:clientWidth={side}>
      {#if pictured}
        <div
          class="front"
          style:width="{side}px"
          {@attach enter({ at: 1, x: layout.player === "left" ? -40 : 40, y: 0 })}
        >
          <Figure
            skinUrl={account?.skinUrl ?? DEFAULT_SKIN}
            capeUrl={account?.capeUrl}
            slim={account?.skinVariant === "slim"}
          />
        </div>
      {:else}<Scene />{/if}
    </aside>
  {/if}
  {#if shows("recent") && app.instances.length}
    <div class="shelf"><PlaceCards /></div>
  {/if}
</div>

<style>
  .view {
    --biggest: min(11rem, 18vh);
    height: 100%;
    display: grid;
    grid-template: "hero player" minmax(0, 1fr) "shelf player" auto / minmax(0, 1.72fr) minmax(0, 1fr);
    column-gap: var(--sp-5);
    padding: var(--sp-5) var(--sp-6) var(--sp-4);
    overflow: hidden;
  }
  .view[data-player="left"] {
    grid-template: "player hero" minmax(0, 1fr) "player shelf" auto / minmax(0, 1fr) minmax(0, 1.72fr);
  }
  .view[data-player="hidden"] {
    grid-template: "hero" minmax(0, 1fr) "shelf" auto / minmax(0, 1fr);
  }
  /* A tall window: the player would be small in a narrow column. */
  @media (max-aspect-ratio: 7/5) and (min-width: 821px) {
    .view[data-player="right"] {
      grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
    }
    .view[data-player="left"] {
      grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr);
    }
  }
  .hero {
    grid-area: hero;
    align-self: center;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    padding-bottom: var(--sp-4);
  }
  .hero :global(p) {
    font-size: max(1rem, calc(var(--xl) * 0.84));
  }
  .hero :global(p > .icon) {
    width: 1.15em;
    height: 1.15em;
  }
  /* The picture shows through a little under the text: a soft shadow in the theme's background colour keeps
     the letters readable on anything. */
  .pictured .hero :global(p) {
    text-shadow:
      0 1px 2px color-mix(in srgb, var(--c-bg) 80%, transparent),
      0 0 0.9rem color-mix(in srgb, var(--c-bg) 70%, transparent);
  }
  .pictured .hero :global(h1) {
    text-shadow: 0 0.03em 0.3em color-mix(in srgb, var(--c-bg) 50%, transparent);
  }
  /* The text ends at a slanted cut: a long name gets smaller letters in time. */
  .pictured .hero {
    padding-inline-end: 12%;
  }
  .pictured[data-player="left"] .hero {
    padding-inline: 14% 0;
  }
  .pictured[data-player="hidden"] .hero {
    padding-inline-end: 43%;
  }
  .hello {
    margin: 0;
    font-weight: 600;
  }
  .buttons {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-3);
    margin: var(--sp-3) 0 var(--sp-2);
  }
  aside {
    grid-area: player;
    min-width: 0;
    min-height: 0;
  }
  /* From under the title bar to the window's lower edge, also behind a menu that stands there. No
     left or right: it stays where its column is. */
  .front {
    position: fixed;
    top: calc(var(--titlebar-h) + 8vh);
    bottom: 0;
  }
  .shelf {
    grid-area: shelf;
    min-width: 0;
  }
  @media (max-width: 820px) {
    .view,
    .view[data-player="left"] {
      grid-template: "hero" minmax(0, 1fr) "shelf" auto / minmax(0, 1fr);
    }
    aside {
      display: none;
    }
    .pictured .hero.hero {
      padding-inline: 0;
    }
  }
</style>
