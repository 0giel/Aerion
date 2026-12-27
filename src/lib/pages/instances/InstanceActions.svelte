<script lang="ts">
  // What can be done with the chosen instance: one big Play and the smaller buttons beside it.
  import Icon from "../../components/Icon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let {
    inst,
    onopen,
    onmenu,
  }: {
    inst: Instance;
    /** To the instance's own page, or straight to one of its tabs. */
    onopen: (tab?: Tab) => void;
    onmenu: (e: MouseEvent, inst: Instance) => void;
  } = $props();

  const updates = $derived(app.contentUpdates[inst.id]);
  const favorite = $derived(t(inst.favorite ? "instances.unfavorite" : "instances.favorite"));
  const openFolder = () =>
    commands.openFolder({ kind: "gameDir", id: inst.id }).catch((e) => toasts.error(errorMessage(e)));
</script>

<div class="actions">
  <PlayButton id={inst.id} />
  <button class="btn beside" onclick={() => onopen()}
    >{t("common.open")}<Icon name="arrowRight" size={16} /></button
  >
  {#if updates}
    <button class="btn beside updates" onclick={() => onopen("content")}
      ><Icon name="arrowUp" size={16} />{t("instances.modUpdates", { n: updates })}</button
    >
  {/if}
  <button
    class="icon-btn"
    class:on={inst.favorite}
    aria-pressed={inst.favorite}
    title={favorite}
    aria-label={favorite}
    onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
  >
  <button
    class="icon-btn"
    title={t("common.openFolder")}
    aria-label={t("common.openFolder")}
    onclick={openFolder}><Icon name="folder" size={18} /></button
  >
  <button
    class="icon-btn"
    aria-haspopup="menu"
    title={t("common.more")}
    aria-label={t("common.more")}
    onclick={(e) => onmenu(e, inst)}><Icon name="more" size={18} /></button
  >
</div>

<style>
  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
    --play-r: var(--r-lg);
    --play-fs: var(--xl);
  }
  /* Gives way in a narrow window, so that the small buttons stay in its row. */
  .actions > :global(.play) {
    flex: 1 1 9rem;
    max-width: 14rem;
  }
  /* The picture behind them may be anything. */
  .actions > :is(.icon-btn, .beside) {
    background: color-mix(in srgb, var(--c-surface) 82%, transparent);
  }
  .updates > :global(.icon) {
    color: var(--c-success);
  }
  .icon-btn.on {
    color: var(--c-warning);
  }
  .icon-btn.on :global(svg) {
    fill: currentColor;
  }
</style>
