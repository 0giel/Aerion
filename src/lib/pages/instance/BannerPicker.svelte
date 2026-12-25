<script lang="ts">
  // What an instance's preview shows behind its name: one of the islands, one of the instance's
  // own screenshots or an image from disk. The island is also what the home screen stands on.
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Modal from "../../components/Modal.svelte";
  import Icon from "../../components/Icon.svelte";
  import { BIOMES } from "../../components/SkyIsland.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, screenshotThumbUrl, type Instance } from "../../api";
  import type { Screenshot } from "../../bindings";
  import { t } from "../../i18n/index.svelte";

  let { inst, onclose }: { inst: Instance; onclose: () => void } = $props();

  let shots = $state.raw<Screenshot[] | null>(null);
  $effect(() => {
    void commands
      .listScreenshots(inst.id)
      .then((list) => (shots = list.slice(0, 8)))
      .catch(() => (shots = []));
  });

  /** Save, show the change at once; the window stays open so another can be tried. */
  async function apply(change: () => Promise<unknown>) {
    try {
      await change();
      await app.refreshInstances();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  const island = (name: string | null) =>
    apply(async () => {
      await commands.setInstanceBanner(inst.id, null);
      await commands.updateInstance({ ...inst, island: name });
    });

  async function own() {
    const path = await openDialog({
      multiple: false,
      filters: [{ name: t("iconPicker.images"), extensions: ["png", "jpg", "jpeg", "webp", "gif"] }],
    });
    if (typeof path === "string") await apply(() => commands.importInstanceBanner(inst.id, path));
  }
</script>

<Modal open={true} title={t("instance.banner.title")} {onclose} width="34rem">
  <div class="col gap-3">
    <span class="label">{t("instance.banner.island")}</span>
    <div class="row wrap gap-2">
      <button class="chip" aria-pressed={!inst.banner && !inst.island} onclick={() => island(null)}
        >{t("instance.settings.islandAuto")}</button
      >
      {#each BIOMES as b (b)}
        <button class="chip" aria-pressed={!inst.banner && inst.island === b} onclick={() => island(b)}
          >{t(`instance.settings.islands.${b}`)}</button
        >
      {/each}
    </div>

    <span class="label">{t("instance.banner.shot")}</span>
    {#if shots?.length}
      <div class="shots">
        {#each shots as s (s.name)}
          <button
            aria-pressed={inst.banner === `shot:${s.name}`}
            title={s.name}
            aria-label={s.name}
            onclick={() => apply(() => commands.setInstanceBanner(inst.id, `shot:${s.name}`))}
            ><img src={screenshotThumbUrl(inst.id, s.name)} alt="" loading="lazy" /></button
          >
        {/each}
      </div>
    {:else if shots}
      <p class="small muted">{t("instance.banner.noShots")}</p>
    {/if}

    <div>
      <button class="btn" onclick={own}><Icon name="image" size={16} />{t("instance.banner.own")}</button>
    </div>
  </div>
</Modal>

<style>
  .shots {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: var(--sp-2);
  }
  .shots button {
    padding: 0;
    border: 2px solid transparent;
    border-radius: var(--r-md);
    background: none;
    overflow: hidden;
    cursor: pointer;
    aspect-ratio: 16 / 9;
  }
  .shots button[aria-pressed="true"] {
    border-color: var(--c-accent);
  }
  .shots img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
</style>
