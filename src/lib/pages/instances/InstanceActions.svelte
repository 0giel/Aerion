<script lang="ts">
  // What can be done with the chosen instance: one big Play and Open right after it, always in the
  // same place, then the waiting updates and the small buttons.
  import Icon from "../../components/Icon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceTabs.svelte";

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
  <button class="btn open" onclick={() => onopen()}
    >{t("common.open")}<Icon name="arrowRight" size={16} /></button
  >
  {#if updates}
    <button
      class="btn ghost updates"
      title={t("instances.modUpdates", { n: updates })}
      aria-label={t("instances.modUpdates", { n: updates })}
      onclick={() => onopen("content")}
      ><Icon name="arrowUp" size={16} /><span class="long">{t("instances.modUpdates", { n: updates })}</span
      ><span class="short">{updates}</span></button
    >
  {/if}
  <div class="small">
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
</div>

<style>
  .actions {
    --play-h: 3.5rem;
    --play-r: var(--r-lg);
    --play-fs: calc(var(--xl) * 1.1);
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .actions > :global(.play) {
    min-width: 10.5rem;
  }
  .btn {
    flex: none;
    height: var(--play-h);
    border-radius: var(--r-lg);
    font-weight: 650;
  }
  /* The second thing most wanted here: as tall as Play and easy to see. */
  .open {
    padding-inline: 1.5rem;
    background: color-mix(in srgb, var(--c-accent) 22%, var(--c-surface)) !important;
    color: var(--c-text);
  }
  .updates {
    background: color-mix(in srgb, var(--c-success) 15%, transparent);
    color: var(--c-success);
  }
  .updates:hover {
    background: color-mix(in srgb, var(--c-success) 26%, transparent);
    color: var(--c-success);
  }
  .short {
    display: none;
  }
  .small {
    display: flex;
    flex: none;
    gap: var(--sp-1);
  }
  .icon-btn.on {
    color: var(--c-warning);
  }
  .icon-btn.on :global(svg) {
    fill: currentColor;
  }
  /* Less room beside the worlds: the number of updates says enough. */
  @container details (max-width: 80rem) {
    .long {
      display: none;
    }
    .short {
      display: inline;
    }
  }
  @container details (max-width: 60rem) {
    .actions > :global(.play) {
      min-width: 8.5rem;
    }
    .open {
      padding-inline: 1rem;
    }
  }
  @media (max-height: 800px) {
    .actions {
      --play-h: 2.9rem;
      --play-fs: var(--xl);
    }
  }
</style>
