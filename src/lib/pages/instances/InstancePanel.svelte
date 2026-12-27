<script lang="ts">
  // The chosen instance beside the list: its banner with the name, Play, a few numbers, and what
  // was there lately. A world or a server starts the game right in it.
  import Icon from "../../components/Icon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import InstanceBanner from "./InstanceBanner.svelte";
  import PlaceRows from "./PlaceRows.svelte";
  import { lately, type Lately } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, screenshotThumbUrl, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  const running = $derived(!!app.running[inst.id]);
  const updates = $derived(app.contentUpdates[inst.id]);
  let found = $state.raw<Lately | null>(null);
  // Read again for another instance, and when its game ends (a new world may be there).
  $effect(() => {
    void running;
    let stale = false;
    void lately(inst.id).then((l) => {
      if (!stale) found = l;
    });
    return () => {
      stale = true;
    };
  });
  /** Columns in a wide window: worlds, servers, pictures. One alone doesn't stretch over all of it. */
  const sections = $derived(
    Math.max(2, [found?.worlds, found?.servers, found?.shots].filter((part) => part?.length).length),
  );
  const nothing = $derived(!!found && !found.worlds.length && !found.servers.length && !found.shots.length);

  const open = (tab?: Tab) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
</script>

{#snippet heading(title: string, tab: Tab)}
  <button class="heading" onclick={() => open(tab)}
    >{title}<span class="all">{t("instancePanel.all")}<Icon name="arrowRight" size={13} /></span></button
  >
{/snippet}

<section class="panel" aria-label={inst.name}>
  <InstanceBanner {inst} />

  <div class="bar">
    <div class="actions">
      <PlayButton id={inst.id} />
      <button class="btn beside" onclick={() => open()}
        >{t("common.open")}<Icon name="arrowRight" size={16} /></button
      >
      {#if updates}
        <button class="btn beside updates" onclick={() => open("content")}
          ><Icon name="arrowUp" size={16} />{t("instances.modUpdates", { n: updates })}</button
        >
      {/if}
      <button
        class="icon-btn"
        class:on={inst.favorite}
        aria-pressed={inst.favorite}
        title={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        aria-label={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("common.openFolder")}
        aria-label={t("common.openFolder")}
        onclick={() =>
          commands.openFolder({ kind: "gameDir", id: inst.id }).catch((e) => toasts.error(errorMessage(e)))}
        ><Icon name="folder" size={18} /></button
      >
      <button
        class="icon-btn"
        aria-haspopup="menu"
        title={t("common.more")}
        aria-label={t("common.more")}
        onclick={(e) => onmenu(e, inst)}><Icon name="more" size={18} /></button
      >
    </div>

    <dl class="sheet facts">
      <div>
        <dt>{t("instances.lastPlayed")}</dt>
        <dd>{inst.lastPlayed ? formatRelative(inst.lastPlayed) : "—"}</dd>
      </div>
      <div>
        <dt>{t("instances.playTime")}</dt>
        <dd>{inst.playTimeSecs ? formatPlayTime(inst.playTimeSecs) : "—"}</dd>
      </div>
      <div>
        <dt>{t("nav.mods")}</dt>
        <dd>{found?.mods ?? "…"}</dd>
      </div>
    </dl>
  </div>

  {#if nothing}
    <p class="sheet nothing">{t("instancePanel.nothing")}</p>
  {:else if found}
    <div class="lately" style:--sections={sections}>
      {#if found.worlds.length || found.servers.length}
        <div class="places">
          {#if found.worlds.length}
            <div>
              {@render heading(t("instance.tabWorlds"), "worlds")}
              <PlaceRows {inst} kind="world" rows={found.worlds} />
            </div>
          {/if}
          {#if found.servers.length}
            <div>
              {@render heading(t("instance.tabServers"), "servers")}
              <PlaceRows {inst} kind="server" rows={found.servers} />
            </div>
          {/if}
        </div>
      {/if}
      {#if found.shots.length}
        <div>
          {@render heading(t("instance.tabScreenshots"), "screenshots")}
          <div class="shots" style:--in-row={Math.min(found.shots.length, 2)}>
            {#each found.shots as s (s.name)}
              <button title={formatRelative(s.taken)} aria-label={s.name} onclick={() => open("screenshots")}
                ><img
                  src={screenshotThumbUrl(inst.id, s.name)}
                  alt=""
                  loading="lazy"
                  decoding="async"
                /></button
              >
            {/each}
          </div>
        </div>
      {/if}
    </div>
  {/if}
</section>

<style>
  .panel {
    container-type: inline-size;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  .bar {
    display: grid;
    gap: var(--sp-4);
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
    --play-h: calc(var(--xl) * 3.4);
    --play-r: var(--r-lg);
    --play-fs: var(--xl);
  }
  /* Gives way in a narrow window, so that the small buttons stay in its row. */
  .actions > :global(.play) {
    flex: 1 1 9rem;
    max-width: 13rem;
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
  .facts {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    margin: 0;
  }
  .facts > div {
    padding: var(--sp-3) var(--sp-4);
  }
  .facts > div + div {
    border-left: 1px solid var(--c-border);
  }
  dt {
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  dd {
    margin: 0;
    font-size: 1.05rem;
    font-weight: 650;
  }
  .nothing {
    margin: 0;
    padding: var(--sp-4);
    color: var(--c-text-muted);
  }
  .lately,
  .places {
    display: grid;
    gap: var(--sp-4);
    align-items: start;
  }
  .places {
    grid-template-columns: repeat(auto-fit, minmax(18rem, 1fr));
  }
  .heading {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    width: 100%;
    margin-bottom: var(--sp-2);
    padding: 0 0.2rem;
    border: 0;
    background: none;
    color: var(--c-text);
    font-size: 0.95rem;
    font-weight: 650;
    text-align: left;
    cursor: pointer;
  }
  .all {
    display: inline-flex;
    align-items: center;
    gap: 0.25rem;
    font-size: 0.8rem;
    font-weight: 500;
    color: var(--c-text-muted);
  }
  .heading:hover .all {
    color: var(--c-accent);
  }
  .shots {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: var(--sp-2);
  }
  .shots button {
    aspect-ratio: 16 / 9;
    padding: 0;
    overflow: hidden;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
    cursor: pointer;
  }
  .shots img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur) var(--ease);
  }
  .shots button:hover img {
    transform: scale(1.03);
  }
  /* A wide window: the numbers beside the buttons, worlds, servers and pictures beside each other. */
  @container (min-width: 96rem) {
    .bar {
      grid-template-columns: auto minmax(0, 1fr);
      align-items: center;
    }
    .actions {
      flex-wrap: nowrap;
    }
    .actions > :global(.play) {
      flex: none;
      min-width: 13rem;
    }
    .lately {
      grid-template-columns: repeat(var(--sections), minmax(0, 1fr));
    }
    .places {
      display: contents;
    }
    .shots {
      grid-template-columns: repeat(var(--in-row), minmax(0, 1fr));
    }
  }
  @container (max-width: 40rem) {
    .shots button:nth-child(n + 4) {
      display: none;
    }
    .shots {
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }
  }
</style>
