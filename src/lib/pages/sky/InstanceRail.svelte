<script lang="ts" module>
  /** The instance page's tabs, in order: key, label and icon. */
  export const TABS = [
    ["content", "instance.tabContent", "layers"],
    ["worlds", "instance.tabWorlds", "globe"],
    ["screenshots", "instance.tabScreenshots", "image"],
    ["schematics", "instance.tabSchematics", "grid"],
    ["servers", "instance.tabServers", "monitor"],
    ["settings", "instance.tabSettings", "sliders"],
    ["logs", "instance.tabLogs", "terminal"],
  ] as const;
  export type Tab = (typeof TABS)[number][0];
</script>

<script lang="ts">
  // The left column of the "sky" instance page: the instance's island with its name, Play, and
  // the page's tabs. It stays in place while the chosen tab scrolls beside it.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  let {
    inst,
    tab = $bindable(),
    newer,
    onupgrade,
    onfolder,
    more,
  }: {
    inst: Instance;
    tab: Tab;
    /** A newer Minecraft release than the instance's, if there is one. */
    newer: string | null;
    onupgrade: () => void;
    onfolder: () => void;
    /** The page's "more" button and its menu. */
    more: Snippet;
  } = $props();

  let picking = $state(false);
</script>

<aside class="rail">
  <div class="cover" class:picture={!!inst.banner}>
    <InstanceArt {inst} scale={1.75} tinted />
    <button class="icon-btn sm back" onclick={() => router.back()} aria-label={t("common.back")}
      ><Icon name="arrowLeft" size={17} /></button
    >
    <div class="tools">
      <button
        class="icon-btn sm"
        class:on={inst.favorite}
        title={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        aria-label={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        aria-pressed={inst.favorite}
        onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={16} /></button
      >
      <button
        class="icon-btn sm"
        title={t("common.openFolder")}
        aria-label={t("common.openFolder")}
        onclick={onfolder}><Icon name="folder" size={16} /></button
      >
      <button
        class="icon-btn sm"
        title={t("instance.banner.change")}
        aria-label={t("instance.banner.change")}
        onclick={() => (picking = true)}><Icon name="image" size={16} /></button
      >
      {@render more()}
    </div>
    <h1>{inst.name}</h1>
  </div>

  <div class="about">
    <span>{instanceVersionLabel(inst)}{inst.group ? ` · ${inst.group}` : ""}</span>
    <span
      >{inst.lastPlayed ? formatRelative(inst.lastPlayed) : t("home.noPlayYet")}{inst.playTimeSecs
        ? ` · ${formatPlayTime(inst.playTimeSecs)}`
        : ""}</span
    >
    {#if inst.modpack}<span class="truncate">{t("instances.modpack", { name: inst.modpack.name })}</span>{/if}
    {#if newer}<button class="newer" onclick={onupgrade}
        ><Icon name="arrowUp" size={12} />{t("instance.upgrade.available", { version: newer })}</button
      >{/if}
  </div>

  <PlayButton id={inst.id} />
  <div class="tabs" role="tablist" aria-orientation="vertical">
    {#each TABS as [key, label, icon] (key)}
      <button role="tab" aria-selected={tab === key} onclick={() => (tab = key)}
        ><Icon name={icon} size={16} />{t(label)}</button
      >
    {/each}
  </div>
</aside>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .rail {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    min-width: 0;
    scrollbar-width: none;
  }
  .cover {
    position: relative;
    flex: none;
    height: clamp(6.4rem, 16vh, 11rem);
    border-radius: var(--r-lg);
    --glow-x: 70%;
    --island-top: -0.8rem;
    --island-right: 0.2rem;
  }
  /* The name stands on the panel's own colour, whatever the picture is. */
  .cover::after {
    content: "";
    position: absolute;
    inset: 35% 0 0;
    border-radius: inherit;
    background: linear-gradient(transparent, color-mix(in srgb, var(--c-surface) 92%, transparent) 85%);
  }
  /* Over the picture, each on the panel's colour. */
  .back,
  .tools {
    position: absolute;
    top: var(--sp-2);
    z-index: 3;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
  }
  .back {
    left: var(--sp-2);
  }
  .tools {
    right: var(--sp-2);
    display: flex;
  }
  .tools .on {
    color: var(--c-warning);
  }
  .tools .on :global(svg) {
    fill: currentColor;
  }
  h1 {
    position: absolute;
    left: var(--sp-3);
    right: var(--sp-3);
    bottom: var(--sp-2);
    z-index: 1;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
    font-size: 1.2rem;
    line-height: 1.2;
  }
  .about {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    padding: 0 var(--sp-3);
    font-size: 0.8rem;
    line-height: 1.45;
    color: var(--c-text-muted);
  }
  .about > * {
    max-width: 100%;
  }
  .newer {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-success);
    font: inherit;
    font-weight: 600;
    cursor: pointer;
  }
  .newer:hover {
    text-decoration: underline;
  }
  .tabs {
    display: flex;
    flex-direction: column;
    gap: 1px;
  }
  .tabs button {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    padding: 0.36rem var(--sp-3);
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text-muted);
    font-weight: 560;
    text-align: left;
    cursor: pointer;
  }
  .tabs button:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  .tabs button[aria-selected="true"] {
    background: color-mix(in srgb, var(--c-text) 10%, transparent);
    color: var(--c-text);
  }
  .tabs button[aria-selected="true"] :global(.icon) {
    color: var(--c-accent);
  }
</style>
