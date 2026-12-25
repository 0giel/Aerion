<script lang="ts">
  // The chosen instance beside the new layout's list: a sky banner with its island and name, the
  // Play button, a few numbers and where the player was last (worlds, saved servers).
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import SkyIsland, { biomeFor, type Biome } from "../../components/SkyIsland.svelte";
  import BannerPicker from "./BannerPicker.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { ui } from "../../stores/ui.svelte";
  import {
    bannerUrl,
    commands,
    errorMessage,
    instanceVersionLabel,
    worldIconUrl,
    type Instance,
  } from "../../api";
  import type { SavedServer_Serialize, WorldInfo } from "../../bindings";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  const running = $derived(!!app.running[inst.id]);
  const busy = $derived(app.isBusy(inst.id));
  const biome = $derived<Biome>((inst.island as Biome | null) ?? biomeFor(inst.name));

  let picking = $state(false);
  // A screenshot deleted since it was chosen: back to the island.
  let broken = $state<string>();
  const picture = $derived.by(() => {
    const url = bannerUrl(inst.id, inst.banner);
    return url === broken ? undefined : url;
  });

  let worlds = $state.raw<WorldInfo[]>([]);
  let servers = $state.raw<SavedServer_Serialize[]>([]);
  let mods = $state<number | null>(null);
  // Read again for another instance, and when its game ends (a new world may be there).
  $effect(() => {
    const id = inst.id;
    void running;
    let stale = false;
    worlds = [];
    servers = [];
    mods = null;
    void commands
      .listWorlds(id)
      .then((list) => {
        if (!stale) worlds = [...list].sort((a, b) => b.lastPlayed - a.lastPlayed).slice(0, 3);
      })
      .catch(() => {});
    void commands
      .listServers(id)
      .then((list) => {
        if (!stale) servers = list.slice(0, 3);
      })
      .catch(() => {});
    void commands
      .listContent(id)
      .then((list) => {
        if (!stale) mods = list.filter((c) => c.kind === "mod" && c.enabled).length;
      })
      .catch(() => {});
    return () => {
      stale = true;
    };
  });

  const open = (tab?: string) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
  const fail = (e: unknown) => toasts.error(errorMessage(e));

  async function join(s: SavedServer_Serialize) {
    if (!app.selectedAccount) {
      ui.accountHelp = "auth.noAccount";
      return;
    }
    await commands.joinServer(inst.id, s.address).catch(fail);
  }
</script>

<section class="preview card" aria-label={inst.name}>
  <div class="banner" class:picture={!!picture}>
    {#if picture}
      <img class="art" src={picture} alt="" onerror={() => (broken = picture)} />
    {:else}
      <div class="island" aria-hidden="true"><SkyIsland scale={2.5} {biome} /></div>
    {/if}
    <button
      class="icon-btn change"
      title={t("instance.banner.change")}
      aria-label={t("instance.banner.change")}
      onclick={() => (picking = true)}><Icon name="image" size={17} /></button
    >
    <div class="title">
      <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={52} />
      <div class="text">
        <h2>{inst.name}</h2>
        <span class="sub">{instanceVersionLabel(inst)}</span>
      </div>
    </div>
  </div>

  <div class="actions">
    <button
      class="btn play"
      class:primary={!running}
      class:danger={running}
      disabled={busy && !running}
      onclick={() => (running ? app.stop(inst.id) : app.launch(inst.id))}
    >
      <Icon name={running ? "stop" : "play"} size={20} />{running ? t("common.stop") : t("common.play")}
    </button>
    <button class="btn" onclick={() => open()}>{t("common.open")}<Icon name="arrowRight" size={16} /></button>
    <button
      class="icon-btn"
      title={t("common.openFolder")}
      aria-label={t("common.openFolder")}
      onclick={() => commands.openFolder({ kind: "gameDir", id: inst.id }).catch(fail)}
      ><Icon name="folder" size={18} /></button
    >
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
      aria-haspopup="menu"
      title={t("common.more")}
      aria-label={t("common.more")}
      onclick={(e) => onmenu(e, inst)}><Icon name="more" size={18} /></button
    >
  </div>

  <dl class="facts">
    <div>
      <dt>{t("instances.lastPlayed")}</dt>
      <dd>{formatRelative(inst.lastPlayed)}</dd>
    </div>
    <div>
      <dt>{t("instances.playTime")}</dt>
      <dd>{inst.playTimeSecs ? formatPlayTime(inst.playTimeSecs) : "—"}</dd>
    </div>
    <div>
      <dt>{t("nav.mods")}</dt>
      <dd>{mods ?? "…"}</dd>
    </div>
  </dl>

  {#if worlds.length}
    <h3>{t("instance.tabWorlds")}</h3>
    <ul>
      {#each worlds as w (w.folder)}
        <li>
          <button class="place" onclick={() => open("worlds")}>
            {#if w.hasIcon}<img src={worldIconUrl(inst.id, w.folder)} alt="" />
            {:else}<span class="blank"><Icon name="globe" size={16} /></span>{/if}
            <span class="truncate grow">{w.name}</span>
            <span class="sub">{formatRelative(w.lastPlayed)}</span>
          </button>
        </li>
      {/each}
    </ul>
  {/if}
  {#if servers.length}
    <h3>{t("instance.tabServers")}</h3>
    <ul>
      {#each servers as s (s.address)}
        <li class="place">
          {#if s.icon}<img src="data:image/png;base64,{s.icon}" alt="" />
          {:else}<span class="blank"><Icon name="monitor" size={16} /></span>{/if}
          <span class="truncate grow" title={s.address}>{s.name}</span>
          <button class="btn sm" disabled={busy} onclick={() => join(s)}>{t("instance.servers.join")}</button>
        </li>
      {/each}
    </ul>
  {/if}
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .preview {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    padding: var(--sp-3);
  }
  /* A patch of the home screen's sky: the island on the right, the name in front of it. */
  .banner {
    position: relative;
    height: 14rem;
    overflow: hidden;
    border-radius: var(--r-md);
    background:
      radial-gradient(
        closest-side at 72% 50%,
        color-mix(in srgb, var(--c-accent) 30%, transparent),
        transparent
      ),
      linear-gradient(color-mix(in srgb, var(--c-accent) 16%, var(--c-surface-2)), var(--c-surface-2));
  }
  .island {
    position: absolute;
    top: -1.1rem;
    right: var(--sp-4);
  }
  .art {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  /* A picture can be any colour: the name gets the card's own colour behind it. */
  .picture::after {
    content: "";
    position: absolute;
    inset: 35% 0 0;
    background: linear-gradient(transparent, color-mix(in srgb, var(--c-surface) 92%, transparent));
  }
  .change {
    position: absolute;
    top: var(--sp-2);
    left: var(--sp-2);
    z-index: 2;
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
  }
  .title {
    z-index: 1;
    position: absolute;
    left: var(--sp-3);
    bottom: var(--sp-3);
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    /* The island keeps the right side. */
    max-width: calc(100% - 15rem);
    min-width: min(16rem, 100%);
  }
  .text {
    min-width: 0;
  }
  h2 {
    overflow-wrap: anywhere;
    font-family: var(--font-display);
    font-size: 1.5rem;
    line-height: 1.15;
  }
  .sub {
    flex: none;
    font-size: 0.82rem;
    color: var(--c-text-muted);
  }
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .play {
    flex: 1;
    justify-content: center;
    min-height: 3rem;
    font-size: 1.1rem;
  }
  .actions > .btn:not(.play) {
    min-height: 3rem;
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
    gap: var(--sp-2);
    margin: 0;
  }
  .facts div {
    padding: var(--sp-2) var(--sp-3);
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 5%, transparent);
  }
  dt {
    font-size: 0.75rem;
    color: var(--c-text-muted);
  }
  dd {
    margin: 0;
    font-weight: 650;
  }
  h3 {
    margin: var(--sp-1) 0 calc(-1 * var(--sp-2));
    font-family: var(--font-display);
    font-size: 0.72rem;
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--c-text-muted);
  }
  ul {
    display: flex;
    flex-direction: column;
    gap: var(--sp-1);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .place {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    width: 100%;
    min-height: 2.6rem;
    padding: 0.3rem 0.5rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text);
    text-align: left;
  }
  button.place {
    cursor: pointer;
  }
  button.place:hover,
  button.place:focus-visible {
    background: var(--c-hover);
  }
  .place img,
  .blank {
    flex: none;
    width: 2rem;
    height: 2rem;
    border-radius: var(--r-sm);
    image-rendering: pixelated;
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text-muted);
  }
  /* A narrow column has no room for the picture beside the name. */
  @container (max-width: 680px) {
    .island {
      display: none;
    }
    .banner {
      height: auto;
      min-height: 5.5rem;
    }
    .title {
      position: static;
      max-width: 100%;
      padding: var(--sp-3);
    }
  }
</style>
