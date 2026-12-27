<script lang="ts">
  // Start, "view" look: the chosen instance's name with the loud button that starts it, under it the
  // favourite and last played instances as cards, and beside them a preview of its last world with
  // the player big in front of it. Without a picture: the island.
  import Icon from "../../components/Icon.svelte";
  import Figure from "../../components/Figure.svelte";
  import GoButton from "./GoButton.svelte";
  import InstancePicker from "./InstancePicker.svelte";
  import News from "./News.svelte";
  import InstanceCards from "./InstanceCards.svelte";
  import Scene from "./Scene.svelte";
  import TargetName from "./TargetName.svelte";
  import WorldFrame from "./WorldFrame.svelte";
  import { DEFAULT_SKIN } from "../../api";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { enter } from "../../motion";
  import { t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";
  import { ofInstance } from "./targets";

  const account = $derived(app.selectedAccount);
  const shows = $derived((id: string) => layout.home.some((b) => b.id === id && b.visible));
  /** This look is about instances: the place in it is left to the others. */
  const chosen = $derived(start.chosen && ofInstance(start.chosen.instance));
  const title = $derived(app.instances.some((i) => i.favorite) ? "home.favoritesAndRecent" : "home.recent");
  let pictured = $state(false);
  let picking = $state(false);
  let picker = $state<HTMLElement>();
  /** The side of the preview and the player. */
  const side = $derived(layout.player === "left" ? "left" : "right");
  const player = $derived(layout.player !== "hidden");
  /** The width of their column. */
  let width = $state(0);
</script>

<div class="view" data-side={side}>
  <section class="hero">
    {#if shows("greeting")}
      <p class="hello" {@attach enter({ x: -22, y: 0 })}>
        {account ? t("home.greeting", { name: account.username }) : t("home.greetingAnon")}
      </p>
    {/if}
    <TargetName target={chosen} />
    <div class="buttons" {@attach enter({ at: 3 })}>
      <GoButton into={false} />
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
  <aside class:empty={!pictured && !player} bind:clientWidth={width}>
    <div class="preview" {@attach enter({ at: 1, x: side === "left" ? -40 : 40, y: 0 })}>
      <WorldFrame src={start.picture(chosen)} {side} onshown={(on) => (pictured = on)} />
    </div>
    {#if player && pictured}
      <div
        class="front"
        style:width="{width}px"
        {@attach enter({ at: 3, x: side === "left" ? -40 : 40, y: 0 })}
      >
        <Figure
          skinUrl={account?.skinUrl ?? DEFAULT_SKIN}
          capeUrl={account?.capeUrl}
          slim={account?.skinVariant === "slim"}
        />
      </div>
    {:else if player}<Scene />{/if}
  </aside>
  {#if shows("recent") && app.instances.length}
    <div class="shelf">
      <h2 class="section-title">{t(title)}</h2>
      <InstanceCards />
    </div>
  {/if}
</div>

<style>
  .view {
    --biggest: min(10rem, 13vh);
    height: 100%;
    display: grid;
    grid-template: "hero player" auto "shelf player" minmax(0, 1fr) / minmax(0, 1.2fr) minmax(0, 1fr);
    column-gap: var(--sp-5);
    padding: var(--sp-5) var(--sp-6) var(--sp-4);
    overflow: hidden;
  }
  .view[data-side="left"] {
    grid-template: "player hero" auto "player shelf" minmax(0, 1fr) / minmax(0, 1fr) minmax(0, 1.2fr);
  }
  .view:has(> .empty) {
    grid-template: "hero" auto "shelf" minmax(0, 1fr) / minmax(0, 1fr);
  }
  .hero {
    grid-area: hero;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    /* About where the preview beside it begins. */
    padding: 3vh 0 var(--sp-5);
  }
  .hero :global(p) {
    font-size: max(1rem, calc(var(--xl) * 0.84));
  }
  .hero :global(p > .icon) {
    width: 1.15em;
    height: 1.15em;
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
    position: relative;
    grid-area: player;
    min-width: 0;
    min-height: 0;
  }
  .empty {
    display: none;
  }
  /* Under the friends in the window's corner; turned, it stands out of its box a little. */
  .preview {
    position: absolute;
    inset: calc(3rem + 3vh) 2% 1.4rem;
  }
  /* The player reaches the window's lower edge, also behind a menu that stands there, and stands
     off the middle, so the world is seen beside them. No left or right: it stays where its column
     is. */
  .front {
    position: fixed;
    top: calc(var(--titlebar-h) + 3.4rem + 11vh);
    bottom: 0;
    transform: translateX(16%);
  }
  .view[data-side="left"] .front {
    transform: translateX(-16%);
  }
  .shelf {
    grid-area: shelf;
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    min-width: 0;
    min-height: 0;
  }
  @media (max-height: 680px) {
    .hero {
      padding: 0 0 var(--sp-3);
    }
    .shelf h2 {
      display: none;
    }
  }
  @media (max-width: 820px) {
    .view,
    .view[data-side="left"] {
      grid-template: "hero" auto "shelf" minmax(0, 1fr) / minmax(0, 1fr);
    }
    aside {
      display: none;
    }
  }
</style>
