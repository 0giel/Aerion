<script lang="ts">
  // The new layout's instance list: names on the left, and beside them the chosen one with its
  // island and the things done most often. Everything else is in the card's usual right-click
  // menu, also reachable with "More".
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import SkyIsland, { biomeFor, type Biome } from "../../components/SkyIsland.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, instanceVersionLabel, type Instance } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  let { list, onmenu }: { list: Instance[]; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  let chosen = $state<string | null>(app.lastInstance?.id ?? null);
  // A search or a filter may hide the chosen one: then the first that is left.
  const inst = $derived(list.find((i) => i.id === chosen) ?? list[0]);
  const running = $derived(!!inst && !!app.running[inst.id]);
  const busy = $derived(!!inst && app.isBusy(inst.id));
  const biome = $derived<Biome>(inst ? ((inst.island as Biome | null) ?? biomeFor(inst.name)) : "meadow");

  function open(i: Instance) {
    router.go("instance", { id: i.id });
  }
</script>

<div class="wrap-split">
  <div class="split">
    <ul class="list">
      {#each list as i (i.id)}
        <li>
          <button
            class="entry"
            aria-pressed={i.id === inst?.id}
            onclick={() => (chosen = i.id)}
            ondblclick={() => open(i)}
            oncontextmenu={(e) => {
              chosen = i.id;
              onmenu(e, i);
            }}
          >
            <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={38} />
            <span class="text">
              <span class="truncate strong">{i.name}</span>
              <span class="truncate sub">{instanceVersionLabel(i)}</span>
            </span>
            {#if app.contentUpdates[i.id]}<span
                class="badge success"
                title={t("instances.modUpdates", { n: app.contentUpdates[i.id] })}
                ><Icon name="arrowUp" size={11} />{app.contentUpdates[i.id]}</span
              >{/if}
            {#if app.running[i.id]}<span class="live"></span>{/if}
            {#if i.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
          </button>
        </li>
      {/each}
    </ul>

    {#if inst}
      <section class="detail card" aria-label={inst.name}>
        <div class="island" aria-hidden="true"><SkyIsland scale={2.75} {biome} /></div>
        <div class="title">
          <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} size={52} />
          <div class="text">
            <h2>{inst.name}</h2>
            <span class="sub">{instanceVersionLabel(inst)}</span>
          </div>
        </div>
        <div class="facts">
          <span><Icon name="clock" size={14} />{formatRelative(inst.lastPlayed)}</span>
          {#if inst.playTimeSecs}<span>{formatPlayTime(inst.playTimeSecs)}</span>{/if}
          {#if inst.group}<span class="badge">{inst.group}</span>{/if}
        </div>
        <div class="buttons">
          <button
            class="btn play"
            class:primary={!running}
            class:danger={running}
            disabled={busy && !running}
            onclick={() => (running ? app.stop(inst.id) : app.launch(inst.id))}
          >
            <Icon name={running ? "stop" : "play"} size={18} />{running ? t("common.stop") : t("common.play")}
          </button>
          <button class="btn" onclick={() => open(inst)}
            ><Icon name="arrowRight" size={16} />{t("common.open")}</button
          >
          <button
            class="btn"
            onclick={() =>
              commands
                .openFolder({ kind: "gameDir", id: inst.id })
                .catch((e) => toasts.error(errorMessage(e)))}
            ><Icon name="folder" size={16} />{t("common.openFolder")}</button
          >
          <button
            class="icon-btn"
            aria-pressed={inst.favorite}
            title={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
            aria-label={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
            class:on={inst.favorite}
            onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
          >
          <button class="btn ghost" aria-haspopup="menu" onclick={(e) => onmenu(e, inst)}
            >{t("common.more")}<Icon name="chevronDown" size={15} /></button
          >
        </div>
      </section>
    {/if}
  </div>
</div>

<style>
  .wrap-split {
    container-type: inline-size;
  }
  .split {
    display: grid;
    grid-template-columns: minmax(16rem, 2fr) minmax(0, 3fr);
    align-items: start;
    gap: var(--sp-4);
  }
  .list {
    display: flex;
    flex-direction: column;
    gap: var(--sp-1);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .entry {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    width: 100%;
    padding: 0.55rem 0.7rem;
    border: 1px solid transparent;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 70%, transparent);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .entry:hover {
    background: var(--c-hover);
  }
  .entry[aria-pressed="true"] {
    border-color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 14%, var(--c-surface));
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
  }
  .strong {
    font-weight: 600;
  }
  .sub {
    font-size: 0.82rem;
    color: var(--c-text-muted);
  }
  .live {
    flex: none;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg),
  .icon-btn.on :global(svg) {
    fill: currentColor;
  }
  .icon-btn.on {
    color: var(--c-warning);
  }
  /* Stays in view while a long list scrolls beside it. */
  .detail {
    position: sticky;
    top: 0;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    padding: var(--sp-4);
    min-width: 0;
  }
  /* The drawing has empty sky above and below; the negative margins take it back. */
  .island {
    align-self: center;
    margin: -1rem 0;
  }
  .title {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    min-width: 0;
  }
  h2 {
    overflow-wrap: anywhere;
    font-family: var(--font-display);
    font-size: 1.5rem;
    line-height: 1.15;
  }
  .facts {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-3);
    color: var(--c-text-muted);
    font-size: 0.85rem;
  }
  .facts span {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  .buttons {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
  }
  .play {
    min-width: 10rem;
    justify-content: center;
  }
  /* In a low window the buttons matter more than the picture. */
  @media (max-height: 700px) {
    .island {
      display: none;
    }
  }
  @container (max-width: 680px) {
    .split {
      grid-template-columns: 1fr;
    }
    .detail {
      position: static;
      order: -1;
    }
    .island {
      display: none;
    }
  }
</style>
