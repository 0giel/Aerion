<script lang="ts">
  // A library skin's name and the width of its arms, with the player beside to see which fits.
  import { untrack } from "svelte";
  import Modal from "../../components/Modal.svelte";
  import SkinViewer from "../../components/SkinViewer.svelte";
  import { savedSkinUrl, type SavedSkin, type SkinVariant } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { isHash, type Wardrobe } from "./wardrobe.svelte";

  let { wardrobe, skin, onclose }: { wardrobe: Wardrobe; skin: SavedSkin; onclose: () => void } = $props();

  const ARMS: SkinVariant[] = ["classic", "slim"];
  // The window is made anew for each skin.
  let name = $state(untrack(() => (isHash(skin.name) ? "" : skin.name)));
  let variant = $state(untrack(() => skin.variant));

  async function save() {
    if (await wardrobe.change(skin, name, variant)) onclose();
  }
</script>

<Modal open {onclose} title={t("skins.edit")} width="34rem">
  <div class="sides">
    <SkinViewer skinUrl={savedSkinUrl(skin.id)} slim={variant === "slim"} scale={6} still />
    <div class="col gap-3">
      <div class="field">
        <label for="skin-name">{t("skins.name")}</label>
        <input
          id="skin-name"
          class="input"
          bind:value={name}
          maxlength="64"
          onkeydown={(e) => e.key === "Enter" && save()}
        />
      </div>
      <div class="field">
        <span class="label">{t("skins.model")}</span>
        <div class="segmented wrap" role="group" aria-label={t("skins.model")}>
          {#each ARMS as v (v)}
            <button type="button" aria-pressed={variant === v} onclick={() => (variant = v)}
              >{t(`skins.${v}`)}</button
            >
          {/each}
        </div>
        <span class="tiny faint">{t("skins.modelHint")}</span>
      </div>
    </div>
  </div>
  {#snippet footer()}
    <button class="btn ghost" onclick={onclose}>{t("common.cancel")}</button>
    <button class="btn primary" disabled={!!wardrobe.busy} onclick={save}>{t("common.save")}</button>
  {/snippet}
</Modal>

<style>
  .sides {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    align-items: center;
    gap: var(--sp-4);
  }
</style>
