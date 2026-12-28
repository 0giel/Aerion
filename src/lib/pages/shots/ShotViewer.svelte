<script lang="ts">
  // A screenshot as big as the window allows. The arrows go through all of them, Delete deletes.
  import { commands, screenshotUrl } from "../../api";
  import type { GalleryShot } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import Modal from "../../components/Modal.svelte";
  import { formatBytes, formatRelative, t } from "../../i18n/index.svelte";
  import { router } from "../../stores/router.svelte";
  import { copyShot, saveShots, useAsPicture } from "./actions";

  let {
    shots,
    open = $bindable(),
    leads = false,
    ondelete,
  }: {
    shots: GalleryShot[];
    /** The place of the open one in `shots`; `null` for none. */
    open: number | null;
    /** Has a way to the instance's page. */
    leads?: boolean;
    ondelete: (s: GalleryShot) => void;
  } = $props();

  const s = $derived(open === null ? undefined : shots[open]);
  const step = (by: number) => {
    if (open !== null) open = (open + by + shots.length) % shots.length;
  };
  function onkeydown(e: KeyboardEvent) {
    // A question over the picture has the keys to itself.
    if (!s || document.querySelectorAll('[role="dialog"], [role="alertdialog"]').length > 1) return;
    if (e.key === "ArrowRight") step(1);
    else if (e.key === "ArrowLeft") step(-1);
    else if (e.key === "Delete") ondelete(s);
  }
</script>

<svelte:window {onkeydown} />

{#snippet tool(icon: string, text: string, run: () => void)}
  <button class="btn ghost" title={text} aria-label={text} onclick={run}
    ><Icon name={icon} size={17} /></button
  >
{/snippet}

<Modal
  open={!!s}
  onclose={() => (open = null)}
  title={s ? `${s.instanceName} · ${formatRelative(s.taken)}` : ""}
  width="min(94vw, 150vh)"
>
  {#if s}
    <div class="stage">
      <img src={screenshotUrl(s.instanceId, s.name)} alt={s.name} />
      {#if shots.length > 1}
        <button class="turn" aria-label={t("instance.screenshots.previous")} onclick={() => step(-1)}
          ><Icon name="arrowLeft" size={22} /></button
        >
        <button class="turn next" aria-label={t("instance.screenshots.next")} onclick={() => step(1)}
          ><Icon name="arrowRight" size={22} /></button
        >
      {/if}
    </div>
  {/if}
  {#snippet footer()}
    {#if s}
      <span class="small muted file truncate"
        >{(open ?? 0) + 1} / {shots.length} · {s.name} · {formatBytes(s.sizeBytes)}</span
      >
      {@render tool("trash", t("common.delete"), () => ondelete(s))}
      {@render tool("folder", t("shots.reveal"), () => commands.revealScreenshot(s.instanceId, s.name))}
      {@render tool("external", t("instance.screenshots.openViewer"), () =>
        commands.openScreenshot(s.instanceId, s.name),
      )}
      {@render tool("image", t("instance.screenshots.asPicture"), () => useAsPicture(s))}
      {#if leads}
        {@render tool("grid", t("shots.toInstance"), () => {
          open = null;
          router.go("instance", { id: s.instanceId, tab: "screenshots" });
        })}
      {/if}
      <button class="btn" onclick={() => saveShots([s])}
        ><Icon name="download" size={16} />{t("shots.saveAs")}</button
      >
      <button class="btn primary" onclick={() => copyShot(s)}
        ><Icon name="copy" size={16} />{t("shots.copy")}</button
      >
    {/if}
  {/snippet}
</Modal>

<style>
  .stage {
    position: relative;
  }
  img {
    display: block;
    width: 100%;
    max-height: calc(100vh - 14rem);
    border-radius: var(--r-md);
    object-fit: contain;
  }
  .turn {
    position: absolute;
    top: calc(50% - 1.5rem);
    left: 0.8rem;
    display: grid;
    place-items: center;
    width: 3rem;
    height: 3rem;
    border: 0;
    border-radius: var(--r-lg);
    background: rgb(0 0 0 / 0.5);
    color: #fff;
    cursor: pointer;
  }
  .turn:hover {
    background: rgb(0 0 0 / 0.78);
  }
  .next {
    right: 0.8rem;
    left: auto;
  }
  .file {
    flex: 1;
    align-self: center;
  }
</style>
