<script lang="ts">
  // The best three on their steps, the first in the middle and the highest.
  import BigName from "../../components/BigName.svelte";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";
  import { app } from "../../stores/app.svelte";
  import { isServer } from "../../places";
  import { places } from "../../stores/places.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import RankIcon from "./RankIcon.svelte";
  import type { Ranked } from "./rankings";

  let {
    items,
    symbol,
    of,
    onopen,
  }: {
    /** At most three, the best first. */
    items: Ranked[];
    symbol: string;
    /** Which ranking it is: the steps come up again for another one. */
    of: string;
    onopen?: (item: Ranked) => void;
  } = $props();

  const instOf = (id: string | undefined) => app.instances.find((i) => i.id === id);
  function pictureOf({ instance, server }: Ranked) {
    const place = server ? places.all.find((p) => p.view && isServer(p, server)) : null;
    const inst = instOf(place?.instanceId ?? instance);
    return inst && places.picture(inst, place ?? null);
  }
  /** The size of each picture in pixels. */
  let widths = $state<number[]>([]);
  let heights = $state<number[]>([]);
</script>

<ol class="podium of-{items.length}">
  {#each items as item, n (item.key)}
    {@const inst = instOf(item.instance)}
    {@const picture = pictureOf(item)}
    <li class="step place-{n + 1}" {@attach enter({ of, at: (items.length - n) * 2, y: 44 })}>
      <svelte:element
        this={onopen ? "button" : "div"}
        class="stand"
        title={item.tip}
        onclick={onopen && (() => onopen(item))}
        role={onopen ? "button" : undefined}
      >
        <span class="picture" bind:clientWidth={widths[n]} bind:clientHeight={heights[n]}>
          {#if picture}<img src={picture} alt="" decoding="async" />
          {:else if inst}<InstanceArt {inst} scale={n ? 2 : 2.6} tinted />
          {:else}<span class="sign"
              ><RankIcon
                {item}
                {symbol}
                size={Math.min(9 * remPx(), (widths[n] ?? 0) * 0.42, (heights[n] ?? 0) * 0.36)}
              /></span
            >{/if}
          <span class="names" class:shaded={picture || inst}>
            <BigName
              name={item.name}
              width={(widths[n] ?? 0) - 2 * remPx()}
              height={Math.min(heights[n] ?? 0, 22 * remPx()) * (n ? 0.34 : 0.4)}
              least={1.1}
            />
            <span class="value">{item.text}</span>
          </span>
        </span>
        <span class="number">{n + 1}</span>
      </svelte:element>
    </li>
  {/each}
</ol>

<style>
  .podium {
    display: grid;
    grid-template-columns: 1fr 1.25fr 1fr;
    align-items: end;
    gap: var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  /* Fewer than three share the whole width. */
  .of-1 {
    grid-template-columns: 0 1fr;
    column-gap: 0;
  }
  .of-2 {
    grid-template-columns: 1fr 1.25fr;
  }
  .step {
    grid-row: 1;
    min-width: 0;
    height: var(--height);
  }
  .place-1 {
    --height: 100%;
    --base: min(5.6rem, 11vh);
    grid-column: 2;
  }
  .place-2 {
    --height: 85%;
    --base: min(4.4rem, 9vh);
    grid-column: 1;
  }
  .place-3 {
    --height: 72%;
    --base: min(3.4rem, 7vh);
    grid-column: 3;
  }
  .stand {
    display: flex;
    flex-direction: column;
    width: 100%;
    height: 100%;
    padding: 0;
    overflow: hidden;
    border: 0;
    border-radius: var(--r-lg);
    background: var(--c-surface);
    color: var(--c-text);
    text-align: left;
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    transition: box-shadow var(--dur) var(--ease);
  }
  button.stand {
    cursor: pointer;
  }
  button.stand:hover {
    box-shadow: 0 0 0 2px var(--c-accent);
  }
  .picture {
    position: relative;
    flex: 1;
    min-height: 0;
    overflow: hidden;
    --island-top: 4%;
    --island-right: 12%;
  }
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur-slow) var(--ease);
  }
  button.stand:hover img {
    transform: scale(1.04);
  }
  .sign {
    position: absolute;
    inset: 0 0 26%;
    display: grid;
    place-items: center;
  }
  .names {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    gap: 0.15rem;
    padding: 3rem 1rem 0.8rem;
  }
  /* White in every theme: it stands on a shaded picture, not on the page. */
  .shaded {
    background: linear-gradient(transparent, rgb(0 0 0 / 0.78) 75%);
    color: #fff;
  }
  .value {
    font-weight: 600;
  }
  .number {
    display: grid;
    flex: none;
    place-items: center;
    height: var(--base);
    background: color-mix(in srgb, var(--c-accent) 32%, var(--c-surface));
    font-family: var(--font-display);
    font-size: calc(var(--base) * 0.56);
    font-weight: 800;
    line-height: 1;
  }
  .place-1 .number {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
</style>
