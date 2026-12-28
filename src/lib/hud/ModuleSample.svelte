<script lang="ts">
  // What a HUD module shows, with made-up values. Sizes are in `--px`, one pixel of the game, and
  // corners in `--box-r` (look.ts).
  import { sample } from "./modules";
  import { sampleMap } from "./sampleMap";
  import type { Hud } from "./hud.svelte";

  let { hud, id }: { hud: Hud; id: string } = $props();

  const opt = (key: string, dflt: string) => hud.option(id, key, dflt);
  const on = (key: string, dflt = "1") => opt(key, dflt) === "1";

  /** Durability of the four pieces, in percent. */
  const ARMOR = [100, 86, 72, 95];
  const worn = (left: number) => {
    const how = opt("durability", "percent");
    return how === "none" ? "" : how === "value" ? String(left * 5) : `${left}%`;
  };
</script>

{#if id === "keystrokes"}
  <span class="keys" style:--key={Number(opt("keySize", "18"))}>
    {#if on("wasd")}<b class="w">W</b><b class="a">A</b><b>S</b><b class="pressed">D</b>{/if}
    {#if on("mouse")}<b class="mouse">LMB</b><b class="mouse">RMB</b>{/if}
    {#if on("space")}<b class="space"></b>{/if}
  </span>
{:else if id === "armor"}
  <span class="armor" class:across={opt("layout", "vertical") === "horizontal"}>
    {#each ARMOR as left (left)}<span class="piece"><i></i>{worn(left)}</span>{/each}
  </span>
{:else if id === "minimap"}
  <span class="map" class:round={opt("shape", "square") === "round"} style:--size={Number(opt("size", "80"))}>
    <img src={sampleMap()} alt="" draggable="false" />
  </span>
{:else}
  {#each sample(id, opt) as line, i (i)}<span>{line}</span>{/each}
{/if}

<style>
  .keys {
    --gap: calc(var(--px) * 2);
    display: grid;
    grid-template-columns: repeat(6, calc((var(--px) * var(--key) * 3 - var(--gap) * 3) / 6));
    gap: var(--gap);
    text-align: center;
  }
  b {
    display: grid;
    grid-column: span 2;
    place-items: center;
    height: calc(var(--px) * var(--key));
    border-radius: var(--box-r);
    background: rgb(0 0 0 / 0.4);
    font-weight: inherit;
  }
  .w {
    grid-column: 3 / span 2;
  }
  .a {
    grid-column: 1 / span 2;
  }
  .pressed {
    background: var(--c-accent);
    color: var(--c-accent-text);
    text-shadow: none;
  }
  .mouse {
    grid-column: span 3;
  }
  .space {
    grid-column: 1 / -1;
    height: calc(var(--px) * var(--key) / 2);
  }
  .armor {
    display: flex;
    flex-direction: column;
    gap: var(--px);
  }
  .across {
    flex-direction: row;
    gap: calc(var(--px) * 4);
  }
  .piece {
    display: flex;
    align-items: center;
    gap: calc(var(--px) * 3);
  }
  i {
    width: calc(var(--px) * 13);
    height: calc(var(--px) * 13);
    border-radius: var(--box-r);
    background: linear-gradient(135deg, #a6f1f2, #3fb3b8);
  }
  .map {
    position: relative;
    display: block;
    width: calc(var(--px) * var(--size));
    height: calc(var(--px) * var(--size));
    overflow: hidden;
    border-radius: var(--box-r);
  }
  .round {
    border-radius: 50%;
    box-shadow: 0 0 0 calc(var(--px) * 1.5) #141414;
  }
  img {
    display: block;
    width: 100%;
    height: 100%;
    image-rendering: pixelated;
  }
  /* The player, in the middle. */
  .map::after {
    content: "";
    position: absolute;
    inset: 0;
    width: calc(var(--px) * 4);
    height: calc(var(--px) * 4);
    margin: auto;
    border-radius: 50%;
    background: #fff;
    box-shadow: 0 0 0 var(--px) #000;
  }
</style>
