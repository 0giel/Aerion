<script lang="ts">
  // The chosen instance on a bar under the covers: its name and a few numbers, its last worlds and
  // servers (the game can be started right into them), and the buttons. The name opens it too.
  import InstanceActions from "./InstanceActions.svelte";
  import LatelyPlaces from "./LatelyPlaces.svelte";
  import { lately, type Lately } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { enter } from "../../motion";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceTabs.svelte";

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

  const about = $derived(
    [
      instanceVersionLabel(inst),
      inst.group,
      inst.lastPlayed ? formatRelative(inst.lastPlayed) : t("home.noPlayYet"),
      inst.playTimeSecs && t("home.playTime", { time: formatPlayTime(inst.playTimeSecs) }),
      found?.mods && `${t("nav.mods")}: ${found.mods}`,
    ]
      .filter(Boolean)
      .join(" · "),
  );
  const open = (tab?: Tab) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
</script>

<section class="details sheet" aria-label={inst.name}>
  <button
    class="who"
    title={t("common.open")}
    onclick={() => open()}
    {@attach enter({ of: inst.id, x: -18, y: 0 })}
  >
    <h2 class="truncate">{inst.name}</h2>
    <span class="about truncate">{about}</span>
  </button>
  <div class="where">
    {#if found}<LatelyPlaces {inst} {found} onopen={open} />{/if}
  </div>
  <InstanceActions {inst} {onmenu} onopen={open} />
</section>

<style>
  .details {
    --tile-h: 6.4rem;
    display: grid;
    grid-template-columns: minmax(auto, max-content) minmax(0, 1fr) auto;
    flex: none;
    align-items: center;
    gap: var(--sp-3) var(--sp-5);
    margin: var(--sp-3) 3px var(--sp-4);
    padding: var(--sp-3) var(--sp-4);
  }
  .who {
    display: grid;
    min-width: 0;
    max-width: 42rem;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  h2 {
    font-family: var(--font-display);
    font-size: clamp(1.6rem, 4.8vh, 3.8rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.2;
    transition: color var(--dur) var(--ease);
  }
  .who:hover h2 {
    color: var(--c-accent);
  }
  .about {
    font-size: max(0.9rem, calc(var(--xl) * 0.74));
    color: var(--c-text-muted);
  }
  /* As tall without a world as with four, so that the covers don't change their size. */
  .where {
    display: grid;
    align-content: center;
    min-width: 0;
    min-height: var(--tile-h);
  }
  /* Narrow: the places in a line of their own under the rest. */
  @media (max-width: 1500px) {
    .details {
      --tile-h: 4.4rem;
      grid-template-columns: minmax(0, 1fr) auto;
    }
    .who {
      max-width: none;
    }
    .where {
      grid-area: 2 / 1 / auto / span 2;
    }
  }
  @media (max-height: 680px) {
    .details {
      --tile-h: 3.4rem;
      margin-block: var(--sp-2);
      padding-block: var(--sp-2);
    }
  }
</style>
