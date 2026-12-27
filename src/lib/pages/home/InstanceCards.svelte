<script lang="ts">
  // Instances as a row of cards: the favourites first (the star on a card marks one), then the last
  // played, as many as fit whole; the others are behind the "another instance" button. A click
  // shows one in the page's preview, its small button starts it. A free spot offers a new instance.
  import CardShelf from "../../components/CardShelf.svelte";
  import Icon from "../../components/Icon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import { app } from "../../stores/app.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { cardsInRow, cardWidth, withChosen } from "./cards";
  import { start } from "./start.svelte";

  const chosen = $derived(start.chosen?.instance.id);
  let width = $state(0);
  let height = $state(0);
  const fits = $derived(
    cardsInRow({ width, height }, parseFloat(getComputedStyle(document.documentElement).fontSize)),
  );
  const cards = $derived(withChosen(start.instances, fits, chosen));
</script>

<div class="cards" bind:clientWidth={width} bind:clientHeight={height} style:--card-w={cardWidth(fits)}>
  <CardShelf
    items={cards}
    keyOf={(x) => x.key}
    {chosen}
    onchoose={(x) => start.choose(x)}
    end={cards.length < fits ? fresh : undefined}
  >
    {#snippet card(x)}
      <PictureCard
        inst={x.instance}
        picture={start.picture(x, true)}
        name={x.name}
        about={[
          !x.name.includes(x.instance.gameVersion) && x.instance.gameVersion,
          x.lastPlayed ? formatRelative(x.lastPlayed) : t("home.noPlayYet"),
        ]
          .filter(Boolean)
          .join(" · ")}
        hint={`${t("common.play")}: ${x.name}`}
        chosen={x.key === chosen}
        busy={app.isBusy(x.instance.id)}
        favorite={x.instance.favorite}
        onfavorite={() => app.toggleFavorite(x.instance.id)}
        onpick={() => start.choose(x)}
        onopen={() => start.playInstance(x)}
        onplay={() => start.playInstance(x)}
      />
    {/snippet}
  </CardShelf>
</div>

{#snippet fresh()}
  <button class="new" onclick={() => (ui.newInstanceOpen = true)}
    ><Icon name="plus" size={20} />{t("home.actions.newInstance")}</button
  >
{/snippet}

<style>
  .cards {
    --card-h: clamp(6rem, 21vh, 15rem);
  }
  .new {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 0.35rem;
    width: 100%;
    height: 100%;
    border: 0;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 45%, transparent);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    color: var(--c-text);
    font-size: 0.86rem;
    font-weight: 600;
    cursor: pointer;
  }
  .new:hover {
    background: color-mix(in srgb, var(--c-surface) 75%, transparent);
  }
</style>
