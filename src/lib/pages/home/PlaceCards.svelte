<script lang="ts">
  // The last worlds and servers as a row of big cards: a click shows one in the page's big heading,
  // its small button starts the game right there. As many as fit are seen whole; the rest of the
  // row is reached with the wheel or the arrows. A free spot offers a new instance.
  import CardShelf from "../../components/CardShelf.svelte";
  import Icon from "../../components/Icon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import { app } from "../../stores/app.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  /** The gap between two cards (as in CardShelf), in rem. */
  const GAP = 0.75;
  /** About how many times wider than tall a card is, and the least it needs for its text, in rem. */
  const WIDER = 1.45;
  const LEAST = 14;
  /** How much of the next card shows that the row goes on. */
  const PEEK = 0.25;
  let width = $state(0);
  let height = $state(0);
  const fits = $derived.by(() => {
    const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
    const gap = GAP * rem;
    const least = LEAST * rem;
    const nice = Math.round((width + gap) / (height * WIDER + gap));
    const most = Math.floor((width - PEEK * least) / (least + gap));
    return Math.max(1, Math.min(nice, most));
  });
  const more = $derived(start.recent.length > fits);
  const cardWidth = $derived(
    more
      ? `calc((100% - ${fits * GAP}rem) / ${fits + PEEK})`
      : `calc((100% - ${(fits - 1) * GAP}rem) / ${fits})`,
  );
</script>

<div class="cards" bind:clientWidth={width} bind:clientHeight={height} style:--card-w={cardWidth}>
  <CardShelf
    items={start.recent}
    keyOf={(x) => x.key}
    chosen={start.chosen?.key}
    arrows
    onchoose={(x) => start.choose(x)}
    end={start.recent.length < fits ? fresh : undefined}
  >
    {#snippet card(x)}
      <PictureCard
        inst={x.instance}
        picture={start.picture(x, true)}
        name={x.name}
        about={[x.place && x.instance.name, x.lastPlayed && formatRelative(x.lastPlayed)]
          .filter(Boolean)
          .join(" · ")}
        chosen={x.key === start.chosen?.key}
        busy={app.isBusy(x.instance.id)}
        onpick={() => start.choose(x)}
        onopen={() => start.play(x)}
        onplay={() => start.play(x)}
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
