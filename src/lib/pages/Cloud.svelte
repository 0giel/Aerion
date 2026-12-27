<script lang="ts">
  // Cloud: the worlds kept on Google Drive. The list and the Drive at the side, and the chosen world
  // with its copies on a time line. What they are and do is in ./cloud/worlds.svelte.ts.
  import { untrack } from "svelte";
  import { t } from "../i18n/index.svelte";
  import { cloud } from "../stores/cloud.svelte";
  import { followPlaces } from "../stores/places.svelte";
  import Connect from "./cloud/Connect.svelte";
  import DriveCard from "./cloud/DriveCard.svelte";
  import WorldList from "./cloud/WorldList.svelte";
  import { CloudWorlds } from "./cloud/worlds.svelte";
  import WorldStage from "./cloud/WorldStage.svelte";

  followPlaces();
  const worlds = new CloudWorlds();
  $effect(() => {
    if (!cloud.status) void cloud.load();
  });
  $effect(() => {
    void cloud.version;
    if (cloud.ready) untrack(() => void worlds.load());
  });
</script>

<div class="page cloud-page">
  {#if !cloud.status}
    <h1>{t("nav.cloud")}</h1>
    <span class="spinner"></span>
  {:else if !cloud.status.available}
    <h1>{t("nav.cloud")}</h1>
    <p class="muted">{t("cloud.unavailable")}</p>
  {:else if !cloud.ready}
    <h1>{t("nav.cloud")}</h1>
    <Connect status={cloud.status} />
  {:else}
    <div class="board">
      <div class="side">
        <h1>{t("nav.cloud")}</h1>
        <WorldList {worlds} />
        <DriveCard {worlds} status={cloud.status} />
      </div>
      {#if worlds.chosen}
        <WorldStage {worlds} world={worlds.chosen} />
      {:else}
        <div class="nothing">{t("cloud.noWorlds")}</div>
      {/if}
    </div>
  {/if}
</div>

<style>
  .cloud-page {
    --page-w: 140rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    container-type: inline-size;
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  .board {
    display: grid;
    flex: 1;
    grid-template-rows: minmax(0, 1fr);
    grid-template-columns: clamp(17.5rem, 23%, 26rem) minmax(0, 1fr);
    gap: var(--sp-4);
    /* A lower window scrolls instead of squeezing it. */
    min-height: 34rem;
  }
  .side {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  .nothing {
    display: grid;
    place-items: center;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 60%, transparent);
    color: var(--c-text-muted);
  }
</style>
