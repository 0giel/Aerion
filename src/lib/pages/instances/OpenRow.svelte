<script lang="ts">
  // The chosen instance's row, open: how its last world looked (or the picture the player chose, or
  // its island) with the name, a few numbers and the buttons in front, and below them its worlds
  // and servers, into which the game can be started at once.
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import InstanceActions from "./InstanceActions.svelte";
  import LatelyPlaces from "./LatelyPlaces.svelte";
  import { lately, type Lately } from "./lately";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { enter } from "../../motion";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import type { Tab } from "../instance/InstanceRail.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  const running = $derived(!!app.running[inst.id]);
  let found = $state.raw<Lately | null>(null);
  // Read again when its game ends (a new world may be there).
  $effect(() => {
    void running;
    let stale = false;
    void lately(inst.id).then((l) => {
      if (!stale) found = l;
    });
    return () => {
      stale = true;
    };
  });

  let pictured = $state(false);
  let picking = $state(false);
  const picture = $derived(places.picture(inst, null));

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

<section class="open-row" aria-label={inst.name}>
  <div class="picture" aria-hidden="true">
    {#if !pictured}<InstanceArt {inst} scale={3} tinted />{/if}
    <FadePicture src={picture} onshown={(on) => (pictured = on)} />
  </div>
  <button
    class="icon-btn sm change"
    title={t("instance.banner.change")}
    aria-label={t("instance.banner.change")}
    onclick={() => (picking = true)}><Icon name="image" size={16} /></button
  >
  <div class="front" {@attach enter({ x: -18, y: 0 })}>
    <div>
      <h2 class="truncate">{inst.name}</h2>
      <p class="truncate">{about}</p>
    </div>
    <InstanceActions {inst} {onmenu} onopen={open} />
    {#if found}<LatelyPlaces {inst} {found} onopen={open} />{/if}
  </div>
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .open-row {
    position: relative;
    overflow: hidden;
    border-radius: inherit;
    background: var(--c-surface);
    box-shadow: 0 0 0 2px var(--c-accent);
    --glow-x: 80%;
    --island-top: -4%;
    --island-right: 9%;
  }
  .picture {
    position: absolute;
    inset: 0;
  }
  /* The text's side: solid under the letters, gone where the picture is to be seen. */
  .picture::after {
    content: "";
    position: absolute;
    inset: 0;
    background: linear-gradient(
      90deg,
      color-mix(in srgb, var(--c-bg) 95%, transparent) 22%,
      color-mix(in srgb, var(--c-bg) 62%, transparent) 48%,
      transparent 78%
    );
  }
  .change {
    position: absolute;
    top: var(--sp-3);
    right: var(--sp-3);
    z-index: 1;
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
  }
  .front {
    position: relative;
    display: grid;
    gap: var(--sp-4);
    padding: var(--sp-5);
  }
  .front > * {
    min-width: 0;
  }
  h2 {
    padding-right: 3rem;
    font-family: var(--font-display);
    font-size: clamp(2rem, 6.4vh, 5rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.15;
  }
  p {
    margin: 0.2rem 0 0;
    font-size: max(0.95rem, calc(var(--xl) * 0.8));
  }
</style>
