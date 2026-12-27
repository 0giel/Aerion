<script lang="ts">
  // Start, "view" look: the chosen place's picture over the whole window, its name with the loud
  // button, the player, and the next places as cards. Without a picture: the island.
  import Icon from "../../components/Icon.svelte";
  import Backdrop from "./Backdrop.svelte";
  import Figure from "./Figure.svelte";
  import GoButton from "./GoButton.svelte";
  import InstancePicker from "./InstancePicker.svelte";
  import News from "./News.svelte";
  import PlaceCards from "./PlaceCards.svelte";
  import Scene from "./Scene.svelte";
  import TargetName from "./TargetName.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  const account = $derived(app.selectedAccount);
  const shows = $derived((id: string) => layout.home.some((b) => b.id === id && b.visible));
  let pictured = $state(false);
  let picking = $state(false);
  let picker = $state<HTMLElement>();
</script>

<Backdrop
  src={start.picture(start.chosen)}
  shade={layout.player === "left" ? "right-corner" : "corner"}
  onshown={(on) => (pictured = on)}
/>

<div class="view" class:pictured data-player={layout.player}>
  <section class="hero fade-up">
    {#if shows("greeting")}
      <p class="hello">{account ? t("home.greeting", { name: account.username }) : t("home.greetingAnon")}</p>
    {/if}
    <TargetName target={start.chosen} />
    <div class="buttons">
      <GoButton />
      {#if app.instances.length}
        <button
          class="btn lg other"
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
    </div>
    {#if shows("news")}<News />{/if}
  </section>
  {#if layout.player !== "hidden"}
    <aside class="fade-up">
      {#if pictured}<Figure />{:else}<Scene />{/if}
    </aside>
  {/if}
  {#if shows("recent") && app.instances.length}
    <div class="shelf fade-up"><PlaceCards /></div>
  {/if}
</div>

<style>
  .view {
    height: 100%;
    display: grid;
    grid-template: "hero player" minmax(0, 1fr) "shelf shelf" auto / minmax(0, 1.35fr) minmax(0, 1fr);
    column-gap: var(--sp-5);
    padding: var(--sp-5) var(--sp-6) var(--sp-4);
    overflow: hidden;
  }
  .view[data-player="left"] {
    grid-template: "player hero" minmax(0, 1fr) "shelf shelf" auto / minmax(0, 1fr) minmax(0, 1.35fr);
  }
  .view[data-player="hidden"] {
    grid-template: "hero" minmax(0, 1fr) "shelf" auto / minmax(0, 1fr);
  }
  /* The island is wider than the player alone. */
  .view:not(.pictured, [data-player="hidden"]) {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  }
  .hero {
    grid-area: hero;
    align-self: center;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    padding-bottom: var(--sp-4);
    container-type: inline-size;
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
  .other {
    height: 3.6rem;
    border-radius: 999px;
    border-color: transparent;
    background: color-mix(in srgb, var(--c-surface) 84%, transparent);
    font-size: 1rem;
  }
  :global(:root[data-cards="block"]) .other {
    border-radius: var(--r-md);
  }
  .other:hover {
    background: var(--c-surface);
  }
  aside {
    grid-area: player;
    min-width: 0;
    min-height: 0;
  }
  /* Room for the sky over the player's head. */
  .pictured aside {
    padding-top: min(20vh, 12rem);
  }
  .shelf {
    grid-area: shelf;
    min-width: 0;
  }
  @media (max-width: 820px) {
    .view,
    .view[data-player="left"],
    .view:not(.pictured, [data-player="hidden"]) {
      grid-template: "hero" minmax(0, 1fr) "shelf" auto / minmax(0, 1fr);
    }
    aside {
      display: none;
    }
  }
</style>
