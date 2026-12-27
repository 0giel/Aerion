<script lang="ts">
  // The last worlds and servers as a row of cards: a click shows one in the page's big heading,
  // its small button starts the game right there. As many as fit in one row; a free spot at the
  // end offers a new instance.
  import Icon from "../../components/Icon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import { app } from "../../stores/app.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  /** The narrowest card and the gap between two, in rem (the same as in the styles below). */
  const CARD = 12;
  const GAP = 0.75;
  let width = $state(0);
  const fits = $derived.by(() => {
    const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
    return Math.max(1, Math.floor((width / rem + GAP) / (CARD + GAP)));
  });
  const shown = $derived(start.recent.slice(0, fits));
</script>

<ul class="cards" bind:clientWidth={width} style:--n={fits}>
  {#each shown as x (x.key)}
    <li>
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
    </li>
  {/each}
  {#if shown.length < fits}
    <li class="new">
      <button onclick={() => (ui.newInstanceOpen = true)}
        ><Icon name="plus" size={20} />{t("home.actions.newInstance")}</button
      >
    </li>
  {/if}
</ul>

<style>
  .cards {
    display: grid;
    grid-template-columns: repeat(var(--n), minmax(0, 1fr));
    grid-template-rows: clamp(5rem, 14vh, 8rem);
    gap: 0.75rem;
    list-style: none;
    margin: 0;
    padding: 2px;
  }
  .new button {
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
  .new button:hover {
    background: color-mix(in srgb, var(--c-surface) 75%, transparent);
  }
</style>
