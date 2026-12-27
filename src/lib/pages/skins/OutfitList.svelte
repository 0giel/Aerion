<script lang="ts">
  // The outfits as cards, and a place for a new one.
  import Icon from "../../components/Icon.svelte";
  import { savedSkinUrl, type Outfit } from "../../api";
  import { enter } from "../../motion";
  import { t } from "../../i18n/index.svelte";
  import LookCard from "./LookCard.svelte";
  import { walk } from "./walk";
  import type { Wardrobe } from "./wardrobe.svelte";

  let { wardrobe, list, onnew }: { wardrobe: Wardrobe; list: Outfit[]; onnew: () => void } = $props();
</script>

<ul class="cards" {@attach walk}>
  {#each list as o, i (o.id)}
    {@const skin = wardrobe.skinOf(o)}
    {#if skin}
      <li {@attach enter({ at: i })}>
        <LookCard
          name={o.name}
          skinUrl={savedSkinUrl(skin.id)}
          slim={skin.variant === "slim"}
          cape={o.cape}
          tint={wardrobe.tint(savedSkinUrl(skin.id))}
          chosen={o.id === wardrobe.outfit?.id}
          worn={wardrobe.isWorn(skin, o.cape ?? null)}
          onchoose={() => wardrobe.chooseOutfit(o.id)}
          onwear={() => wardrobe.wear(skin, o.cape ?? null)}
        />
      </li>
    {/if}
  {/each}
  <li>
    <button class="new" onclick={onnew}><Icon name="plus" size={24} />{t("skins.newOutfit")}</button>
  </li>
</ul>

<style>
  .new {
    display: grid;
    place-content: center;
    justify-items: center;
    gap: var(--sp-2);
    width: 100%;
    height: 100%;
    border: 2px dashed var(--c-border-strong, var(--c-border));
    border-radius: var(--r-lg);
    background: none;
    color: var(--c-text-muted);
    font-weight: 600;
    cursor: pointer;
  }
  .new:hover {
    border-color: var(--c-accent);
    color: var(--c-text);
  }
</style>
