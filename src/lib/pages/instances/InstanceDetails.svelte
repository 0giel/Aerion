<script lang="ts">
  // The chosen instance under the covers, straight on the page like on a games console: its name, a
  // few numbers and the buttons, and at the right its last worlds and servers (the game can be
  // started right into them). The name opens it too.
  import Icon from "../../components/Icon.svelte";
  import InstanceActions from "./InstanceActions.svelte";
  import LatelyPlaces from "./LatelyPlaces.svelte";
  import { lately, type Lately } from "./lately";
  import { renameInstance } from "./rename";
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

<section class="details" aria-label={inst.name}>
  <div class="what">
    <div class="who" {@attach enter({ of: inst.id, x: -18, y: 0 })}>
      <button class="open" title={t("common.open")} aria-label={inst.name} onclick={() => open()}></button>
      <div class="name">
        <h2 class="truncate">{inst.name}</h2>
        <button
          class="icon-btn"
          title={t("instances.rename")}
          aria-label={t("instances.rename")}
          onclick={() => renameInstance(inst)}><Icon name="pencil" size={17} /></button
        >
      </div>
      <span class="about truncate">{about}</span>
    </div>
    <InstanceActions {inst} {onmenu} onopen={open} />
  </div>
  {#if found}<LatelyPlaces {inst} {found} onopen={open} />{/if}
</section>

<style>
  .details {
    --tile-h: 8.8rem;
    display: flex;
    flex: none;
    align-items: flex-end;
    gap: var(--sp-6);
    margin: var(--sp-3) 3px var(--sp-4);
    container: details / inline-size;
  }
  .what {
    display: grid;
    flex: 0 1 auto;
    gap: var(--sp-4);
    min-width: 0;
    max-width: 62%;
  }
  .who {
    position: relative;
    display: grid;
    min-width: 0;
  }
  /* The name and the line under it open the instance; the pencil stands over that button. */
  .open {
    position: absolute;
    inset: 0;
    padding: 0;
    border: 0;
    background: none;
    cursor: pointer;
  }
  h2,
  .about {
    pointer-events: none;
  }
  .name {
    display: flex;
    align-items: center;
    gap: var(--sp-1);
    min-width: 0;
    pointer-events: none;
  }
  .name .icon-btn {
    position: relative;
    flex: none;
    pointer-events: auto;
  }
  h2 {
    font-family: var(--font-display);
    font-size: clamp(1.8rem, 6vh, 4.8rem);
    font-weight: 800;
    letter-spacing: -0.035em;
    line-height: 1.2;
    transition: color var(--dur) var(--ease);
  }
  .open:hover + .name h2 {
    color: var(--c-accent);
  }
  .about {
    font-size: max(0.95rem, calc(var(--xl) * 0.74));
    color: var(--c-text-muted);
  }
  @media (max-height: 800px) {
    .details {
      --tile-h: 7rem;
      gap: var(--sp-4);
      margin-block: var(--sp-2) var(--sp-3);
    }
    .what {
      gap: var(--sp-2);
    }
  }
  @media (max-height: 680px) {
    .details {
      --tile-h: 4.6rem;
      margin-block: var(--sp-2);
    }
  }
</style>
