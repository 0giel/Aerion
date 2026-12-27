<script lang="ts">
  // The big Play button with the chosen instance, the list to choose another one from, and one
  // line about it. While the game starts, the button fills up and says what is being done.
  import Icon from "../../components/Icon.svelte";
  import InstancePicker from "./InstancePicker.svelte";
  import Sparks from "./Sparks.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { playState } from "../../playState";
  import { instanceTitle } from "../../api";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";

  const account = $derived(app.selectedAccount);
  const current = $derived(app.lastInstance);
  const game = $derived(current ? playState(current.id) : null);
  const running = $derived(!!game?.running);
  const starting = $derived(!!game?.starting);
  let pickerOpen = $state(false);
  let row = $state<HTMLElement>();

  // The Play button leans towards the cursor.
  let lean = $state({ x: 0, y: 0 });
  function onLean(e: PointerEvent) {
    if (document.documentElement.dataset.spring !== "on") return;
    const r = (e.currentTarget as HTMLElement).getBoundingClientRect();
    lean = {
      x: Math.max(-1, Math.min(1, (e.clientX - (r.left + r.width / 2)) / (r.width / 2))) * 6,
      y: Math.max(-1, Math.min(1, (e.clientY - (r.top + r.height / 2)) / (r.height / 2))) * 4,
    };
  }

  function press() {
    if (!current) {
      ui.newInstanceOpen = true;
      return;
    }
    if (running) void app.stop(current.id);
    else if (!starting) void app.launch(current.id);
  }
</script>

<div
  class="play-block"
  onpointermove={onLean}
  onpointerleave={() => (lean = { x: 0, y: 0 })}
  role="presentation"
>
  <div class="play-row" bind:this={row} data-tour="play" style:transform="translate({lean.x}px, {lean.y}px)">
    <button
      class="item play"
      class:running
      class:launching={starting}
      class:indeterminate={starting && game?.progress === null}
      style:--p={game?.progress ?? 0}
      onclick={press}
      disabled={starting}
    >
      <span class="fill" aria-hidden="true"></span>
      <span class="main-label">
        {#if starting}
          <span class="spinner sm"></span>{t("home.starting")}
        {:else}
          <Icon name={running ? "stop" : current ? "play" : "plus"} size={20} />
          {running ? t("common.stop") : current ? t("common.play") : t("home.createFirst")}
        {/if}
      </span>
      {#if starting}
        <span class="sub" aria-live="polite">{game?.stage}</span>
      {:else if current}<span class="sub">{instanceTitle(current)}</span>{/if}
    </button>
    {#if app.instances.length}
      <button
        class="item play chooser"
        onclick={() => (pickerOpen = !pickerOpen)}
        aria-expanded={pickerOpen}
        aria-label={t("home.chooseInstance")}
        title={t("home.chooseInstance")}><Icon name="chevronDown" size={18} /></button
      >
    {/if}
    <Sparks {running} />
    <InstancePicker anchor={row} bind:open={pickerOpen} />
  </div>
  <p class="status small faint">
    {#if !account}
      <button class="link" onclick={() => router.go("accounts")}>{t("home.signInHint")}</button>
    {:else if running}
      <span class="live"></span>{t("home.running")}
    {:else if current}
      {t("home.lastPlayed", {
        when: formatRelative(current.lastPlayed),
      })}{#if current.playTimeSecs > 0}&nbsp;· {t("home.playTime", {
          time: formatPlayTime(current.playTimeSecs),
        })}{/if}
    {/if}
  </p>
</div>

<style>
  .item {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.1rem;
    padding: 0.62rem 1rem;
    border: 0;
    border-radius: var(--r-md);
    background: transparent;
    color: var(--c-text);
    font-size: 1.12rem;
    font-weight: 560;
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      transform var(--dur) var(--ease);
  }
  .item:hover:not(:disabled),
  .item:focus-visible {
    background: color-mix(in srgb, var(--c-text) 13%, transparent);
  }
  .item:disabled {
    opacity: 0.55;
    cursor: default;
  }
  .item.play {
    font-size: 1.32rem;
    font-weight: 700;
    padding: 0.85rem 1rem;
    margin-bottom: 0.35rem;
    background: var(--c-accent);
    color: var(--c-accent-text);
    box-shadow: inset 0 -4px 0 rgb(0 0 0 / 0.2);
  }
  .item.play:hover:not(:disabled) {
    background: var(--c-accent-hover);
  }
  .item.play .sub {
    color: color-mix(in srgb, var(--c-accent-text) 72%, transparent);
  }
  .item.play.launching,
  .item.play.running {
    color: var(--c-text);
  }
  .item.play.launching {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 35%, transparent);
  }
  .item.play.launching .sub,
  .item.play.running .sub {
    color: var(--c-text-muted);
  }
  .item.play {
    position: relative;
    overflow: hidden;
  }
  /* While starting, the button fills with the accent as the launch advances. */
  .item.play .fill {
    position: absolute;
    inset: 0 auto 0 0;
    width: calc(var(--p) * 100%);
    background: color-mix(in srgb, var(--c-accent) 38%, transparent);
    transition: width var(--dur-slow) var(--ease);
    pointer-events: none;
  }
  .item.play.launching:disabled {
    opacity: 1;
  }
  .item.play.indeterminate .fill {
    width: 40%;
    animation: sweep 1.3s var(--ease) infinite;
  }
  @keyframes sweep {
    from {
      transform: translateX(-100%);
    }
    to {
      transform: translateX(260%);
    }
  }
  .item.play > :global(*:not(.fill)) {
    position: relative;
  }
  .item.play.running {
    background: color-mix(in srgb, var(--c-danger) 18%, transparent);
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-danger) 40%, transparent);
  }
  .main-label {
    display: inline-flex;
    align-items: center;
    gap: 0.55rem;
  }
  .play .main-label :global(.icon) {
    color: inherit;
  }
  .play.running .main-label :global(.icon) {
    color: var(--c-danger);
  }
  .play-block {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 0.4rem;
  }
  :global([data-spring="on"]) .play-row {
    transition: transform var(--dur-slow) var(--spring);
  }
  .play-row {
    position: relative;
    /* The row is moved (it leans towards the cursor), which makes it a layer of its own; it has
       to sit above the cards below it, or they cover the instance list that opens from it. */
    z-index: 6;
    display: flex;
    gap: 2px;
  }
  .play-row .play {
    flex: 1;
    margin-bottom: 0;
  }
  .play-row .play:first-child {
    border-top-right-radius: 0;
    border-bottom-right-radius: 0;
  }
  .play-row .chooser {
    flex: none;
    width: 3.2rem;
    border-top-left-radius: 0;
    border-bottom-left-radius: 0;
    justify-content: center;
  }
  .sub {
    font-size: 0.8rem;
    font-weight: 500;
    color: var(--c-text-muted);
  }
  .status {
    min-height: 1.4em;
    display: flex;
    align-items: center;
    gap: 0.4rem;
  }
  .link {
    border: 0;
    background: none;
    color: var(--c-accent);
    cursor: pointer;
    padding: 0;
  }
  .live {
    display: inline-block;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
    box-shadow: 0 0 0 3px color-mix(in srgb, var(--c-success) 25%, transparent);
  }
</style>
