<script lang="ts">
  // The Start page's loud button: goes back to the chosen place, or starts the chosen instance by
  // itself, as the page wants it.
  // It fills up while the game starts, and stops it while it runs.
  import Icon from "../../components/Icon.svelte";
  import Sparks from "./Sparks.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { playState } from "../../playState";
  import { t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";

  let { into = true }: { /** Straight into the chosen world or server. */ into?: boolean } = $props();

  const target = $derived(start.chosen);
  const game = $derived(target ? playState(target.instance.id) : null);
  const label = $derived(
    !target
      ? t("home.createFirst")
      : game?.running
        ? t("common.stop")
        : game?.starting
          ? t("home.starting")
          : t(into && target.place ? "home.continue" : "common.play"),
  );

  function press() {
    if (!target) ui.newInstanceOpen = true;
    else if (game?.running) void app.stop(target.instance.id);
    else if (game?.starting) return;
    else if (into) start.play(target);
    else start.playInstance(target);
  }
</script>

<div class="go" data-tour="play">
  <button
    class="btn xl"
    class:primary={!game?.running && !game?.starting}
    class:danger={game?.running}
    class:unknown={game?.starting && game.progress === null}
    style:--p={game?.progress ?? 0}
    disabled={game?.starting}
    onclick={press}
  >
    {#if game?.starting}
      <span class="fill" aria-hidden="true"></span><span class="spinner sm"></span>
    {:else}
      <Icon name={game?.running ? "stop" : target ? "play" : "plus"} size={22} />
    {/if}
    <span class="word">{label}</span>
  </button>
  <Sparks running={!!game?.running} />
</div>
{#if !app.selectedAccount}
  <button class="link" onclick={() => router.go("accounts")}>{t("home.signInHint")}</button>
{:else if game?.starting}
  <span class="stage truncate" aria-live="polite">{game.stage}</span>
{/if}

<style>
  .go {
    position: relative;
    flex: none;
  }
  .btn {
    position: relative;
    overflow: hidden;
    min-width: 11.5em;
    font-weight: 700;
  }
  .btn:disabled {
    opacity: 1;
    cursor: default;
  }
  .word {
    font-size: 1.12em;
  }
  .word,
  .btn > :global(.icon),
  .spinner {
    position: relative;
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
  .link {
    border: 0;
    padding: 0;
    background: none;
    color: var(--c-accent);
    font-weight: 600;
    cursor: pointer;
  }
  /* Last in its row, so that its changing length moves no button. */
  .stage {
    order: 1;
    min-width: 0;
    font-size: calc(var(--xl) * 0.86);
  }
</style>
