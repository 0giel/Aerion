<script lang="ts">
  // The library: a few skins as cards, many as faces, so that all of them are in sight. The
  // account's own skin comes first when it isn't in the library.
  import SkinFace from "../../components/SkinFace.svelte";
  import { savedSkinUrl, type SavedSkin } from "../../api";
  import { remPx } from "../../rem";
  import { enter } from "../../motion";
  import LookCard from "./LookCard.svelte";
  import { walk } from "./walk";
  import type { Wardrobe } from "./wardrobe.svelte";

  let { wardrobe, list, own }: { wardrobe: Wardrobe; list: SavedSkin[]; own: boolean } = $props();

  /** Up to so many are cards: one row of them. */
  const FEW = 8;
  const FACE = 2.9;
  const all = $derived<(SavedSkin | null)[]>(own ? [null, ...list] : list);
  const few = $derived(wardrobe.library.length < FEW);

  const url = (s: SavedSkin | null) => (s ? savedSkinUrl(s.id) : wardrobe.ownUrl);
  const slim = (s: SavedSkin | null) => (s ? s.variant : wardrobe.account?.skinVariant) === "slim";
  const worn = (s: SavedSkin | null) => (s ? s.id === wardrobe.worn?.id : !wardrobe.worn);
</script>

{#if few}
  <ul class="cards" {@attach walk}>
    {#each all as s, i (s?.id ?? "")}
      <li {@attach enter({ at: i })}>
        <LookCard
          name={wardrobe.nameOf(s)}
          skinUrl={url(s)}
          slim={slim(s)}
          tint={wardrobe.tint(url(s))}
          chosen={s?.id === wardrobe.skin?.id}
          worn={worn(s)}
          onchoose={() => wardrobe.chooseSkin(s?.id ?? null)}
          onwear={() => wardrobe.wear(s, wardrobe.cape)}
        />
      </li>
    {/each}
  </ul>
{:else}
  <div class="faces" {@attach walk}>
    {#each all as s (s?.id ?? "")}
      <button
        class:worn={worn(s)}
        aria-pressed={s?.id === wardrobe.skin?.id}
        title={wardrobe.nameOf(s)}
        aria-label={wardrobe.nameOf(s)}
        onclick={() => wardrobe.chooseSkin(s?.id ?? null)}
        ondblclick={() => wardrobe.wear(s, wardrobe.cape)}
      >
        <SkinFace skinUrl={url(s)} size={Math.round(FACE * remPx())} />
      </button>
    {/each}
  </div>
{/if}

<style>
  .faces {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(4rem, 1fr));
    grid-auto-rows: 4rem;
    align-content: start;
    gap: var(--sp-2);
    max-height: 100%;
    padding: 3px;
    overflow: auto;
    scrollbar-width: thin;
  }
  button {
    display: grid;
    place-items: center;
    padding: 0;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: 0 0 0 1px var(--c-border);
    cursor: pointer;
  }
  button:hover {
    background: var(--c-surface-2);
  }
  .worn {
    box-shadow: 0 0 0 2px var(--c-success);
  }
  button[aria-pressed="true"] {
    background: color-mix(in srgb, var(--c-accent) 28%, var(--c-surface));
    box-shadow: 0 0 0 3px var(--c-accent);
  }
</style>
