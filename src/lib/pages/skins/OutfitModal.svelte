<script lang="ts">
  // Making an outfit or changing one: its name, the skin and the cape.
  import { untrack } from "svelte";
  import Modal from "../../components/Modal.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { savedSkinUrl, type OutfitCape } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import CapePicker from "./CapePicker.svelte";
  import { walk } from "./walk";
  import type { Wardrobe } from "./wardrobe.svelte";

  /** What the window opens with; `id` null: a new outfit. */
  export interface OutfitDraft {
    id: string | null;
    name: string;
    skinId: string;
    cape: OutfitCape | null;
  }
  let { wardrobe, draft, onclose }: { wardrobe: Wardrobe; draft: OutfitDraft; onclose: () => void } =
    $props();

  // The window is made anew for each outfit.
  let [name, skinId, cape] = $state(untrack(() => [draft.name, draft.skinId, draft.cape] as const));
  /** The outfit's own cape stays a choice also when this account doesn't have it. */
  const capes = $derived.by(() => {
    const [had, choices] = [draft.cape, wardrobe.capeChoices];
    return had && !choices.some((c) => c.id === had.id) ? [had, ...choices] : choices;
  });

  async function save() {
    if (name.trim() && (await wardrobe.saveOutfit(draft.id, { name, skinId, cape }))) onclose();
  }
</script>

<Modal open {onclose} title={t(draft.id ? "skins.editOutfit" : "skins.newOutfit")} width="40rem">
  <div class="col gap-4">
    <div class="field">
      <label for="outfit-name">{t("skins.name")}</label>
      <input
        id="outfit-name"
        class="input"
        bind:value={name}
        maxlength="64"
        placeholder={t("skins.outfitNameHint")}
        onkeydown={(e) => e.key === "Enter" && save()}
      />
    </div>
    <div class="field">
      <span class="label"
        >{t("skins.skin")}: {wardrobe.nameOf(wardrobe.library.find((s) => s.id === skinId))}</span
      >
      <div class="faces" role="group" aria-label={t("skins.skin")} {@attach walk}>
        {#each wardrobe.library as s (s.id)}
          <button
            aria-pressed={s.id === skinId}
            title={wardrobe.nameOf(s)}
            aria-label={wardrobe.nameOf(s)}
            onclick={() => (skinId = s.id)}><SkinFace skinUrl={savedSkinUrl(s.id)} size={40} /></button
          >
        {/each}
      </div>
    </div>
    <div class="field">
      <span class="label">{t("skins.capes")}</span>
      {#if capes.length}<CapePicker {capes} chosen={cape} onchoose={(c) => (cape = c)} />
      {:else}<span class="small muted"
          >{t(wardrobe.microsoft ? "skins.noCapes" : "skins.capesNeedMicrosoft")}</span
        >{/if}
    </div>
  </div>
  {#snippet footer()}
    <button class="btn ghost" onclick={onclose}>{t("common.cancel")}</button>
    <button class="btn primary" disabled={!name.trim() || !!wardrobe.busy} onclick={save}
      >{t("common.save")}</button
    >
  {/snippet}
</Modal>

<style>
  .faces {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
    max-height: 13rem;
    padding: 3px;
    overflow: auto;
    scrollbar-width: thin;
  }
  .faces button {
    display: grid;
    padding: 0.3rem;
    border: 0;
    border-radius: var(--r-md);
    background: var(--c-surface-2);
    cursor: pointer;
  }
  .faces button[aria-pressed="true"] {
    background: var(--c-accent-soft);
    box-shadow: 0 0 0 3px var(--c-accent);
  }
</style>
