<script lang="ts">
  // The last worlds and servers as a row of cards: a click shows one in the page's big heading,
  // its small button starts the game right there. As many as fit in one row; a free spot at the
  // end offers a new instance.
  import Icon from "../../components/Icon.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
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
    {@const picture = start.picture(x, true)}
    <li class:on={x.key === start.chosen?.key}>
      <button
        class="pick"
        aria-pressed={x.key === start.chosen?.key}
        onclick={() => start.choose(x)}
        ondblclick={() => start.play(x)}
      >
        {#if picture}<img src={picture} alt="" loading="lazy" decoding="async" />
        {:else}<InstanceArt inst={x.instance} scale={1.75} tinted />{/if}
        <span class="names">
          <span class="name truncate">{x.name}</span>
          <span class="about truncate"
            >{[x.place && x.instance.name, x.lastPlayed && formatRelative(x.lastPlayed)]
              .filter(Boolean)
              .join(" · ")}</span
          >
        </span>
      </button>
      <button
        class="go"
        title={t("instancePanel.playHere", { name: x.name })}
        aria-label={t("instancePanel.playHere", { name: x.name })}
        disabled={app.isBusy(x.instance.id)}
        onclick={() => start.play(x)}><Icon name="play" size={15} /></button
      >
    </li>
  {/each}
  {#if shown.length < fits}
    <li class="new">
      <button class="pick" onclick={() => (ui.newInstanceOpen = true)}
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
  li {
    position: relative;
    overflow: hidden;
    min-width: 0;
    border-radius: var(--r-lg);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    background: var(--c-surface);
    --island-top: -18%;
    --island-right: 6%;
  }
  .on {
    box-shadow: 0 0 0 2px var(--c-accent);
  }
  .pick {
    position: absolute;
    inset: 0;
    width: 100%;
    border: 0;
    padding: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .pick:focus-visible {
    outline-offset: -3px;
  }
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur-slow) var(--ease);
  }
  li:hover img {
    transform: scale(1.04);
  }
  .names {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    padding: 1.8rem 0.8rem 0.5rem;
    background: linear-gradient(transparent, color-mix(in srgb, var(--c-bg) 88%, transparent) 70%);
  }
  .name {
    font-size: 0.96rem;
    font-weight: 600;
  }
  .about {
    font-size: 0.78rem;
  }
  .go {
    position: absolute;
    top: 0.5rem;
    right: 0.5rem;
    display: grid;
    place-items: center;
    width: 2rem;
    height: 2rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-bg) 76%, transparent);
    color: var(--c-text);
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  .go:hover:not(:disabled),
  .go:focus-visible {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .go:disabled {
    opacity: 0.4;
    cursor: default;
  }
  .new {
    background: color-mix(in srgb, var(--c-surface) 45%, transparent);
  }
  .new .pick {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 0.35rem;
    font-size: 0.86rem;
    font-weight: 600;
  }
  .new:hover {
    background: color-mix(in srgb, var(--c-surface) 75%, transparent);
  }
</style>
