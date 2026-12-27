<script lang="ts">
  // The capes, "none" first, all in sight: in as many rows as they need. `wide`: they
  // share the whole width. `big`: cards filling a list.
  import Icon from "../../components/Icon.svelte";
  import type { OutfitCape } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import CapeFront from "./CapeFront.svelte";
  import { walk } from "./walk";
  import { sameTexture } from "./wardrobe.svelte";

  let {
    capes,
    chosen,
    worn,
    wide = false,
    big = false,
    onchoose,
  }: {
    capes: OutfitCape[];
    chosen: OutfitCape | null;
    /** The address of the one worn; undefined: not told. */
    worn?: string | null;
    wide?: boolean;
    big?: boolean;
    onchoose: (cape: OutfitCape | null) => void;
  } = $props();
</script>

<div class="capes" class:wide class:big role="group" aria-label={t("skins.capes")} {@attach walk}>
  {#each [null, ...capes] as c (c?.id ?? "")}
    <button
      aria-pressed={sameTexture(c?.url, chosen?.url)}
      class:worn={worn !== undefined && sameTexture(c?.url, worn)}
      title={c?.name ?? t("skins.noCape")}
      onclick={() => onchoose(c)}
    >
      <span class="front">
        {#if c}<CapeFront url={c.url} />{:else}<span class="none"><Icon name="x" size={18} /></span>{/if}
      </span>
      <span class="name truncate">{c?.name ?? t("skins.noCapeShort")}</span>
    </button>
  {/each}
</div>

<style>
  .capes {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
    max-height: 100%;
    padding: 3px;
    overflow: hidden auto;
    scrollbar-width: thin;
  }
  button {
    display: grid;
    flex: none;
    justify-items: center;
    gap: 0.35rem;
    width: 5rem;
    padding: 0.55rem 0.4rem 0.4rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: 0 0 0 1px var(--c-border);
    color: var(--c-text);
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  button:hover {
    background: var(--c-surface-2);
  }
  .worn {
    box-shadow: 0 0 0 2px var(--c-success);
  }
  button[aria-pressed="true"] {
    box-shadow: 0 0 0 3px var(--c-accent);
  }
  .front {
    width: 2.4rem;
  }
  .none {
    display: grid;
    place-items: center;
    aspect-ratio: 10 / 16;
    border: 1px dashed var(--c-text-faint);
    border-radius: 6%;
    color: var(--c-text-muted);
  }
  .name {
    max-width: 100%;
    font-size: 0.82rem;
  }
  .wide {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(5rem, 1fr));
  }
  .wide button {
    width: auto;
  }
  .big {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(8.5rem, 1fr));
    align-content: start;
    max-height: 100%;
    overflow: hidden auto;
  }
  .big button {
    width: auto;
    padding: 0.8rem 0.6rem 0.6rem;
  }
  .big .front {
    width: 3.7rem;
  }
  .big .name {
    font-size: 0.95rem;
    font-weight: 600;
  }
</style>
