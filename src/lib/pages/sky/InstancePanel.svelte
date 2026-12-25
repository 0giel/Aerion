<script lang="ts">
  // The chosen instance beside the list: its banner with the name, Play, a few numbers, and what
  // was there lately. A world or a server starts the game right in it.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { ISLAND } from "../../components/SkyIsland.svelte";
  import { commands, errorMessage, instanceVersionLabel, screenshotThumbUrl, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { lately, type Lately, type Place } from "./lately";
  import type { Tab } from "./InstanceRail.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  let picking = $state(false);
  let height = $state(0);
  // The island is a little taller than its banner, so its rock runs out of the picture.
  const scale = $derived(Math.max(2, Math.round(((height * 1.25) / ISLAND.height) * 4) / 4));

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

  const open = (tab?: Tab) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
</script>

{#snippet heading(title: string, tab: Tab)}
  <button class="heading" onclick={() => open(tab)}
    >{title}<span class="all">{t("sky.all")}<Icon name="arrowRight" size={13} /></span></button
  >
{/snippet}

{#snippet places(list: Place[], icon: string)}
  <ul class="sheet">
    {#each list as p (p.key)}
      <li>
        <button
          class="place"
          disabled={app.isBusy(inst.id)}
          title={t("sky.playHere", { name: p.name })}
          onclick={() => app.launch(inst.id, p.into)}
        >
          {#if p.icon}<img src={p.icon} alt="" />
          {:else}<span class="blank"><Icon name={icon} size={16} /></span>{/if}
          <span class="truncate grow">{p.name}</span>
          {#if p.lastPlayed}<span class="when">{formatRelative(p.lastPlayed)}</span>{/if}
          <span class="go"><Icon name="play" size={15} /></span>
        </button>
      </li>
    {/each}
  </ul>
{/snippet}

<section class="panel" aria-label={inst.name}>
  <div class="cover" class:picture={!!inst.banner} bind:clientHeight={height}>
    <InstanceArt {inst} {scale} tinted />
    <button
      class="icon-btn sm change"
      title={t("instance.banner.change")}
      aria-label={t("instance.banner.change")}
      onclick={() => (picking = true)}><Icon name="image" size={16} /></button
    >
    <div class="title">
      <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={56} />
      <div class="names">
        <h2>{inst.name}</h2>
        <span class="muted">{instanceVersionLabel(inst)}{inst.group ? ` · ${inst.group}` : ""}</span>
      </div>
    </div>
  </div>

  <div class="actions">
    <PlayButton id={inst.id} />
    <button class="btn" onclick={() => open()}>{t("common.open")}<Icon name="arrowRight" size={16} /></button>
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
      <dd>
        {found?.mods ?? "…"}
        {#if updates}<button class="updates" onclick={() => open("content")}
            ><Icon name="arrowUp" size={12} />{t("instances.modUpdates", { n: updates })}</button
          >{/if}
      </dd>
    </div>
  </dl>

  {#if found?.worlds.length || found?.servers.length}
    <div class="places">
      {#if found.worlds.length}
        <div>{@render heading(t("instance.tabWorlds"), "worlds")}{@render places(found.worlds, "globe")}</div>
      {/if}
      {#if found.servers.length}
        <div>
          {@render heading(t("instance.tabServers"), "servers")}{@render places(found.servers, "monitor")}
        </div>
      {/if}
    </div>
  {/if}

  {#if found?.shots.length}
    <div>
      {@render heading(t("instance.tabScreenshots"), "screenshots")}
      <div class="shots">
        {#each found.shots as s (s.name)}
          <button title={formatRelative(s.taken)} aria-label={s.name} onclick={() => open("screenshots")}
            ><img src={screenshotThumbUrl(inst.id, s.name)} alt="" loading="lazy" decoding="async" /></button
          >
        {/each}
      </div>
    </div>
  {/if}
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .panel {
    container-type: inline-size;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  .cover {
    position: relative;
    flex: none;
    height: clamp(9.5rem, 27vh, 17rem);
    border-radius: var(--r-lg);
    --glow-x: 80%;
    --island-top: -8%;
    --island-right: 5%;
  }
  /* The name stands on the panel's own colour, whatever picture is behind it. */
  .cover::after {
    content: "";
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: linear-gradient(78deg, var(--c-surface) 12%, transparent 60%);
    opacity: 0.75;
  }
  .cover.picture::after {
    opacity: 0.92;
  }
  .change {
    position: absolute;
    top: var(--sp-2);
    right: var(--sp-2);
    z-index: 2;
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
  }
  .title {
    position: absolute;
    left: var(--sp-4);
    right: 40%;
    bottom: var(--sp-4);
    z-index: 1;
    display: flex;
    align-items: center;
    gap: var(--sp-3);
  }
  .names {
    min-width: 0;
  }
  h2 {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
    font-family: var(--font-display);
    font-size: clamp(1.25rem, 3cqw, 1.8rem);
    font-weight: 750;
    letter-spacing: -0.02em;
    line-height: 1.2;
  }
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .actions > :global(.play) {
    flex: 1;
    max-width: 24rem;
  }
  .actions > .btn {
    height: 3rem;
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
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    gap: 0 0.7rem;
    margin: 0;
    font-size: 1.05rem;
    font-weight: 650;
  }
  .updates {
    display: inline-flex;
    align-items: center;
    gap: 0.2rem;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-success);
    font-size: 0.8rem;
    font-weight: 600;
    cursor: pointer;
  }
  .updates:hover {
    text-decoration: underline;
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
  .places {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(18rem, 1fr));
    gap: var(--sp-4);
  }
  .places ul {
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .places li + li {
    border-top: 1px solid var(--c-border);
  }
  .place {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    padding: 0.5rem 0.75rem;
    border: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .place:hover:not(:disabled),
  .place:focus-visible {
    background: var(--c-hover);
  }
  .place:disabled {
    opacity: 0.6;
    cursor: default;
  }
  .place img,
  .blank {
    flex: none;
    width: 2.1rem;
    height: 2.1rem;
    border-radius: var(--r-sm);
    image-rendering: pixelated;
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text-muted);
  }
  .when {
    flex: none;
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  .go {
    display: grid;
    color: var(--c-text-faint);
  }
  .place:hover:not(:disabled) .go {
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
  @container (max-width: 560px) {
    .title {
      right: var(--sp-4);
    }
    .shots button:nth-child(n + 4) {
      display: none;
    }
    .shots {
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }
  }
</style>
