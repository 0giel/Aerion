<script lang="ts">
  // Play for one instance: starts it, fills up while it starts, stops it while it runs.
  import Icon from "./Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { playState } from "../playState";
  import { t } from "../i18n/index.svelte";

  let { id }: { id: string } = $props();
  const play = $derived(playState(id));
  const label = $derived(t(play.running ? "common.stop" : play.starting ? "home.starting" : "common.play"));
</script>

<button
  class="play"
  class:running={play.running}
  class:starting={play.starting}
  class:unknown={play.starting && play.progress === null}
  style:--p={play.progress ?? 0}
  disabled={play.starting}
  title={play.stage || label}
  onclick={() => (play.running ? app.stop(id) : app.launch(id))}
>
  {#if play.starting}<span class="fill" aria-hidden="true"></span>{/if}
  <span class="face">
    <Icon name={play.running ? "stop" : "play"} size={19} />
    <span class="word">{label}</span>
  </span>
</button>

<style>
  .play {
    position: relative;
    flex: none;
    overflow: hidden;
    min-width: 0;
    height: var(--play-h, 3rem);
    padding: 0 1.4rem;
    border: 0;
    border-radius: var(--play-r, var(--r-md));
    /* The launcher's block: a solid accent with a darker lower edge. */
    background: var(--c-accent);
    color: var(--c-accent-text);
    box-shadow: inset 0 -4px 0 rgb(0 0 0 / 0.2);
    font-family: var(--font-display);
    font-size: var(--play-fs, 1rem);
    font-weight: 700;
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease),
      transform var(--dur) var(--ease);
  }
  .play:hover:not(:disabled) {
    background: var(--c-accent-hover);
  }
  /* Lifts like the launcher's other big buttons (app.css). */
  :global([data-spring="on"]) .play:hover:not(:disabled) {
    transform: translateY(-3px) scale(1.03);
  }
  .play:active:not(:disabled) {
    transform: translateY(1px);
  }
  .face {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 0.6rem;
  }
  .word {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .play.starting {
    background: color-mix(in srgb, var(--c-accent) 20%, var(--c-surface));
    color: var(--c-text);
    box-shadow: inset 0 -4px 0 color-mix(in srgb, var(--c-accent) 24%, transparent);
  }
  .play.running {
    background: color-mix(in srgb, var(--c-danger) 20%, var(--c-surface));
    color: var(--c-text);
    box-shadow: inset 0 -4px 0 color-mix(in srgb, var(--c-danger) 30%, transparent);
  }
  .play.running:hover {
    background: color-mix(in srgb, var(--c-danger) 34%, var(--c-surface));
  }
  .play.running :global(.icon) {
    color: var(--c-danger);
  }
  .play:disabled {
    cursor: default;
  }
  .fill {
    position: absolute;
    inset: 0 auto 0 0;
    width: calc(var(--p) * 100%);
    background: color-mix(in srgb, var(--c-accent) 45%, transparent);
    transition: width var(--dur-slow) var(--ease);
  }
  .unknown .fill {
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
</style>
