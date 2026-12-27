<script lang="ts">
  // The chosen place's or instance's name in big letters and one line about it.
  import Icon from "../../components/Icon.svelte";
  import { enter } from "../../motion";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import type { Target } from "./targets";

  let { target }: { target: Target | null } = $props();

  /** The version and loader; the version is left out when the big name says it already. */
  function versionBeside(instance: Instance): string {
    const label = instanceVersionLabel(instance);
    const start = `${instance.gameVersion} · `;
    return instance.name.includes(instance.gameVersion) && label.startsWith(start)
      ? label.slice(start.length)
      : label;
  }
  const about = $derived.by(() => {
    if (!target) return t("home.noInstance");
    const { instance, place, lastPlayed } = target;
    const parts = [
      place
        ? t(place.kind === "world" ? "home.worldIn" : "home.serverIn", { name: instance.name })
        : versionBeside(instance),
      lastPlayed ? formatRelative(lastPlayed) : t("home.noPlayYet"),
    ];
    if (!place && instance.playTimeSecs)
      parts.push(t("home.playTime", { time: formatPlayTime(instance.playTimeSecs) }));
    return parts.join(" · ");
  });
  const place = $derived(target?.place);
  const name = $derived(target?.name ?? "Aerion");
  /** How wide the name is in letters of 100 px, and the room there is for it. Both are measured: an
   *  "m" takes four times an "i", and WebKit makes letters sized in `cqw` too big in a zoomed page. */
  let wide = $state(0);
  let room = $state(0);
  /** The letters with which the name fills the room; a hair less, so that rounding can't break it. */
  const fill = $derived(wide && room ? (99 * room) / wide : 0);
</script>

<!-- A long name gets smaller letters, so that it stays in one line for as long as it can be read. -->
<div class="fitted" bind:clientWidth={room} {@attach enter({ of: target?.key, at: 1, x: -22, y: 0 })}>
  <h1 class="big" style:--fill="{fill}px">{name}</h1>
  <span class="ruler" aria-hidden="true"><span bind:clientWidth={wide}>{name}</span></span>
</div>
<p {@attach enter({ of: target?.key, at: 2, x: -22, y: 0 })}>
  {#if target}<Icon
      name={!place ? "navInstances" : place.kind === "world" ? "globe" : "monitor"}
      size={17}
    />{/if}<span class="truncate">{about}</span>
</p>

<style>
  .fitted {
    position: relative;
    min-width: 0;
  }
  .big,
  .ruler {
    font-family: var(--font-display);
    font-weight: 800;
    letter-spacing: -0.035em;
  }
  .big {
    margin: 0;
    /* `--biggest` comes from pages that want it bigger or smaller. */
    font-size: clamp(2rem, var(--fill), var(--biggest, min(5.4rem, 13vh)));
    line-height: 1.05;
    overflow-wrap: anywhere;
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    overflow: hidden;
    /* Room for the tails of letters, which the cut above would take off. */
    padding-bottom: 0.12em;
  }
  .ruler {
    position: absolute;
    top: 0;
    width: 0;
    height: 0;
    overflow: hidden;
    visibility: hidden;
  }
  .ruler span {
    display: inline-block;
    font-size: 100px;
    white-space: pre;
  }
  p {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    min-width: 0;
    margin: 0;
    font-size: 1.05rem;
  }
</style>
