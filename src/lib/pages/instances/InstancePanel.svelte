<script lang="ts">
  // The chosen instance beside the list: its banner with the name, a few numbers and the buttons,
  // and under it what was there lately.
  import InstanceActions from "./InstanceActions.svelte";
  import InstanceBanner from "./InstanceBanner.svelte";
  import LatelyCards from "./LatelyCards.svelte";
  import { lately, type Lately } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import type { Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  const running = $derived(!!app.running[inst.id]);
  let read = $state.raw<Lately | null>(null);
  /** Until the next instance is read there is nothing: not the worlds of the one before. */
  const found = $derived(read?.id === inst.id ? read : null);
  // Read again for another instance, and when its game ends (a new world may be there).
  $effect(() => {
    void running;
    let stale = false;
    void lately(inst.id).then((l) => {
      if (!stale) read = l;
    });
    return () => {
      stale = true;
    };
  });
  const nothing = $derived(!!found && !found.worlds.length && !found.servers.length && !found.shots.length);

  const open = (tab?: Tab) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
</script>

<section class="panel" aria-label={inst.name}>
  <div class="head">
    <InstanceBanner {inst} mods={found?.mods} />
    <InstanceActions {inst} {onmenu} onopen={open} />
  </div>
  {#if nothing}
    <p class="sheet nothing">{t("instancePanel.nothing")}</p>
  {:else if found}
    <LatelyCards {inst} {found} onopen={open} />
  {/if}
</section>

<style>
  .panel {
    container-type: inline-size;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  .head {
    display: grid;
    gap: var(--sp-4);
    --play-h: calc(var(--xl) * 3.4);
  }
  .nothing {
    margin: 0;
    padding: var(--sp-4);
    color: var(--c-text-muted);
  }
  /* Room enough: the buttons stand on the banner, under the name, which makes room for them. */
  @container (min-width: 66rem) {
    .head {
      --banner-foot: calc(var(--play-h) + var(--sp-4));
    }
    .head > :global(*) {
      grid-area: 1 / 1;
    }
    .head > :global(.actions) {
      z-index: 1;
      align-self: end;
      justify-self: start;
      margin: 0 0 var(--sp-5) var(--sp-5);
    }
  }
</style>
