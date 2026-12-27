<script lang="ts">
  // The chosen instance under the covers: its name, a few numbers and the buttons, and beside them
  // its last worlds and servers, into which the game can be started at once.
  import InstanceActions from "./InstanceActions.svelte";
  import LatelyPlaces from "./LatelyPlaces.svelte";
  import { lately, type Lately } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { enter } from "../../motion";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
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

<section class="details" aria-label={inst.name}>
  <div class="who" {@attach enter({ of: inst.id, x: -18, y: 0 })}>
    <h2 class="truncate">{inst.name}</h2>
    <p class="truncate">{about}</p>
  </div>
  <div class="do"><InstanceActions {inst} {onmenu} onopen={open} /></div>
  <div class="where">
    {#if found}<LatelyPlaces {inst} {found} onopen={open} />{/if}
  </div>
</section>

<style>
  .details {
    container-type: inline-size;
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.1fr);
    grid-template-areas: "who where" "do where";
    flex: none;
    align-items: center;
    gap: var(--sp-3) var(--sp-6);
    padding: var(--sp-4) 3px var(--sp-5);
  }
  .who {
    grid-area: who;
    min-width: 0;
  }
  .do {
    grid-area: do;
  }
  /* As tall with one world as with four, so that the covers don't change their size. */
  .where {
    grid-area: where;
    min-height: 7.6rem;
    display: grid;
    align-content: center;
  }
  h2 {
    font-family: var(--font-display);
    font-size: clamp(1.8rem, 5.6vh, 4.6rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.15;
  }
  p {
    margin: 0.2rem 0 0;
    font-size: max(0.95rem, calc(var(--xl) * 0.8));
  }
  /* Narrow or low: the places in one line under the rest. */
  @media (max-width: 1240px), (max-height: 760px) {
    .details {
      grid-template-columns: minmax(0, 1fr) auto;
      grid-template-areas: "who do" "where where";
      padding: var(--sp-3) 3px var(--sp-4);
    }
    .where {
      min-height: 3.5rem;
    }
  }
</style>
