<script lang="ts">
  // An instance's own screenshots, with the cards and the viewer of the Screenshots page.
  import { commands, type Instance } from "../../api";
  import type { GalleryShot } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import { deleteShots } from "../shots/actions";
  import ShotCard from "../shots/ShotCard.svelte";
  import ShotViewer from "../shots/ShotViewer.svelte";

  let { instance }: { instance: Instance } = $props();
  /** `null` until they are read. */
  let shots = $state.raw<GalleryShot[] | null>(null);
  let open = $state<number | null>(null);

  async function load() {
    const { id: instanceId, name: instanceName } = instance;
    const list = await commands.listScreenshots(instanceId).catch(() => []);
    if (instanceId === instance.id) shots = list.map((s) => ({ ...s, instanceId, instanceName }));
  }
  $effect(() => {
    void instance.id;
    void load();
  });

  async function remove(s: GalleryShot) {
    if (!(await deleteShots([s]))) return;
    await load();
    if (open !== null) open = shots?.length ? Math.min(open, shots.length - 1) : null;
  }
</script>

<div class="tab-top">
  <span class="small muted">{shots?.length ? t("instance.screenshots.count", { n: shots.length }) : ""}</span>
  <div class="tab-acts">
    <button class="btn" onclick={() => commands.openFolder({ kind: "screenshots", id: instance.id })}
      ><Icon name="folder" size={16} />{t("common.openFolder")}</button
    >
  </div>
</div>

<div class="tab-scroll">
  {#if shots === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !shots.length}
    <div class="empty card">
      <Icon name="image" size={34} />
      <p>{t("instance.screenshots.empty")}</p>
    </div>
  {:else}
    <div class="gallery">
      {#each shots as s, i (s.name)}
        <ShotCard shot={s} onopen={() => (open = i)} ondelete={() => remove(s)} />
      {/each}
    </div>
  {/if}
</div>

<ShotViewer shots={shots ?? []} bind:open ondelete={remove} />

<style>
  .gallery {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(19rem, 100%), 1fr));
    gap: var(--sp-3);
    /* Room for the cards' edges. */
    padding: 1px;
  }
</style>
