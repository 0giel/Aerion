<script lang="ts">
  // What to do with the marked screenshots; it floats over the gallery while there are any.
  import type { GalleryShot } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import { formatBytes, t } from "../../i18n/index.svelte";
  import { enter, leave } from "../../motion";
  import { bytesOf, saveShots } from "./actions";

  let { shots, onclear, ondelete }: { shots: GalleryShot[]; onclear: () => void; ondelete: () => void } =
    $props();
</script>

<div
  class="bar"
  role="toolbar"
  aria-label={t("shots.marked", { n: shots.length })}
  {@attach enter({ y: 20 })}
  out:leave={{ y: 12 }}
>
  <strong>{t("shots.marked", { n: shots.length })}</strong>
  <span class="small muted">{formatBytes(bytesOf(shots))}</span>
  <button class="btn primary" onclick={async () => (await saveShots(shots)) && onclear()}
    ><Icon name="download" size={16} />{t("shots.save")}</button
  >
  <button class="btn" onclick={ondelete}><Icon name="trash" size={16} />{t("common.delete")}</button>
  <button class="icon-btn" title={t("shots.unmark")} aria-label={t("shots.unmark")} onclick={onclear}
    ><Icon name="x" size={18} /></button
  >
</div>

<style>
  .bar {
    position: sticky;
    bottom: 0.5rem;
    z-index: 2;
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    width: fit-content;
    margin: var(--sp-3) auto 0;
    padding: 0.5rem 0.5rem 0.5rem 1.1rem;
    border-radius: var(--r-lg);
    background: var(--c-surface-2);
    box-shadow:
      var(--shadow-lg),
      0 0 0 1px var(--c-border);
  }
  .small {
    margin-right: var(--sp-2);
  }
</style>
