<script lang="ts">
  // The launcher in small, wearing the theme being edited: picture, cards, labels, progress and the
  // menu as the theme wants it. Play only acts it out (progress, then a notification).
  import { onDestroy } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import ProgressBar from "../../components/ProgressBar.svelte";
  import { t } from "../../i18n/index.svelte";
  import { app } from "../../stores/app.svelte";
  import { NAV } from "../../stores/layout.svelte";
  import { followPlaces, places } from "../../stores/places.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import type { Theme } from "../../theme/schema";

  let { theme }: { theme: Theme } = $props();

  followPlaces();
  const inst = $derived(app.lastInstance);
  const picture = $derived(inst ? places.picture(inst, null, true) : undefined);
  const nav = $derived(theme.layout);
  const iconsOnly = $derived(nav.navMode !== "fixed");

  const CARDS = [
    ["layers", "nav.instances"],
    ["package", "nav.mods"],
    ["shirt", "nav.skins"],
    ["users", "nav.friends"],
  ] as const;
  const LABELS = [
    ["success", "themeEditor.color.success"],
    ["warning", "themeEditor.color.warning"],
    ["danger", "themeEditor.color.danger"],
    ["info", "themeEditor.color.info"],
  ] as const;

  let progress = $state(0.62);
  let running = $state(false);
  let frame = 0;
  function play() {
    if (running) return;
    running = true;
    const started = performance.now();
    const step = (now: number) => {
      progress = Math.min(1, Math.max(0, now - started) / 1600);
      if (progress < 1) return void (frame = requestAnimationFrame(step));
      running = false;
      toasts.success(t("themeEditor.previewToast"));
    };
    frame = requestAnimationFrame(step);
  }
  onDestroy(() => cancelAnimationFrame(frame));
</script>

<div class="room">
  <div class="mini" data-side={nav.sidebar} data-look={nav.navLook} title={t("themeEditor.previewNote")}>
    <div class="menu" class:iconsOnly aria-hidden="true">
      {#each NAV.slice(0, 5) as item, i (item.id)}
        <span class:on={i === 0}
          ><Icon name={item.icon} size={Math.round(nav.navIconSize * 0.75)} />{#if !iconsOnly}<em
              class="truncate">{t(item.key)}</em
            >{/if}</span
        >
        {#if nav.navGaps.includes(item.id)}<i></i>{/if}
      {/each}
    </div>
    <div class="page-part">
      <div class="poster" style:background-image={picture ? `url("${picture}")` : undefined}>
        <strong class="truncate">{inst?.name ?? "Aerion"}</strong>
        <button class="btn primary sm" onclick={play} disabled={running}
          >{#if running}<span class="spinner"></span>{:else}<Icon name="play" size={14} />{/if}{t(
            "common.play",
          )}</button
        >
      </div>
      <div class="cards">
        {#each CARDS as [icon, name], i (name)}
          <div class="card">
            <span class="tile"><Icon name={icon} size={15} /></span>
            <span class="words">
              <b class="truncate">{t(name)}</b>
              <small class="truncate" class:faint={i % 2}
                >{t(`themeEditor.color.${i % 2 ? "textFaint" : "textMuted"}`)}</small
              >
            </span>
          </div>
        {/each}
      </div>
      <div class="labels">
        {#each LABELS as [kind, name] (kind)}<span style:--k="var(--c-{kind})">{t(name)}</span>{/each}
      </div>
      <ProgressBar value={progress} />
    </div>
  </div>
</div>

<style>
  .room {
    display: grid;
    min-width: 0;
    min-height: 0;
    container: preview / inline-size;
  }
  .mini {
    display: flex;
    gap: 0.7rem;
    min-width: 0;
    min-height: 0;
    padding: 0.75rem;
    overflow: hidden;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-bg) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .mini[data-side="right"] {
    flex-direction: row-reverse;
  }
  .mini[data-side="top"] {
    flex-direction: column;
  }
  .mini[data-side="bottom"] {
    flex-direction: column-reverse;
  }
  .menu {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: 2px;
    width: 7rem;
    padding: 0.35rem;
    border-radius: var(--r-md);
    background: var(--c-surface);
    font-size: 0.76rem;
    color: var(--c-text-muted);
  }
  .menu.iconsOnly {
    width: auto;
  }
  .menu span {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    min-width: 0;
    padding: 0.35rem 0.45rem;
    border-radius: var(--r-sm);
  }
  .menu em {
    font-style: normal;
  }
  .menu .on {
    background: color-mix(in srgb, var(--c-accent) 18%, transparent);
    color: var(--c-text);
  }
  .menu .on :global(.icon) {
    color: var(--c-accent);
  }
  .menu i {
    flex: none;
    align-self: stretch;
    height: 1px;
    background: var(--c-border);
  }
  :is([data-side="top"], [data-side="bottom"]) > .menu {
    flex-direction: row;
    align-self: center;
    width: auto;
    max-width: 100%;
  }
  :is([data-side="top"], [data-side="bottom"]) > .menu i {
    width: 1px;
    height: auto;
  }
  [data-look="clean"] > .menu {
    background: none;
  }
  [data-look="glass"] > .menu {
    background:
      linear-gradient(155deg, rgb(255 255 255 / 0.16), rgb(255 255 255 / 0.03) 55%),
      color-mix(in srgb, var(--c-surface) 45%, transparent);
    box-shadow: inset 0 0 0 1px rgb(255 255 255 / 0.16);
  }
  [data-look="neon"] > .menu {
    background: var(--c-bg);
    box-shadow:
      inset 0 0 0 1px var(--c-accent),
      0 0 12px color-mix(in srgb, var(--c-accent) 30%, transparent);
  }
  [data-look="float"] > .menu {
    box-shadow: 0 5px 14px rgb(0 0 0 / 0.4);
  }
  .page-part {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.6rem;
    min-width: 0;
    min-height: 0;
  }
  .poster {
    display: flex;
    flex: 1;
    align-items: flex-end;
    justify-content: space-between;
    gap: 0.6rem;
    min-height: 5rem;
    padding: 0.7rem;
    border-radius: var(--r-md);
    background: linear-gradient(135deg, var(--c-accent), var(--c-surface-3)) center / cover;
    box-shadow: inset 0 -5rem 3rem -2.5rem rgb(0 0 0 / 0.65);
    color: #fff;
  }
  .poster strong {
    font-family: var(--font-display);
    font-size: 1.35rem;
    font-weight: 800;
    line-height: 1.2;
    letter-spacing: -0.04em;
  }
  .poster .btn {
    flex: none;
  }
  .cards {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0.45rem;
  }
  .cards .card {
    display: flex;
    align-items: center;
    gap: 0.55rem;
    min-width: 0;
    padding: 0.45rem;
    border-radius: var(--r-md);
  }
  .tile {
    display: grid;
    flex: none;
    place-items: center;
    width: 1.9rem;
    height: 1.9rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-3);
    color: var(--c-accent);
  }
  .words {
    display: flex;
    flex-direction: column;
    min-width: 0;
    font-size: 0.82rem;
    line-height: 1.25;
  }
  .words small {
    font-size: 0.72rem;
    color: var(--c-text-muted);
  }
  .words small.faint {
    color: var(--c-text-faint);
  }
  .labels {
    display: flex;
    flex-wrap: wrap;
    gap: 0.35rem;
  }
  .labels span {
    padding: 0.12rem 0.55rem;
    border-radius: 99px;
    background: color-mix(in srgb, var(--k) 16%, transparent);
    color: var(--k);
    font-size: 0.72rem;
    font-weight: 620;
  }
  /* Little room: the menu keeps only its icons. */
  @container preview (max-width: 24rem) {
    .menu {
      width: auto;
    }
    .menu em {
      display: none;
    }
    .poster strong {
      font-size: 1.05rem;
    }
  }
</style>
