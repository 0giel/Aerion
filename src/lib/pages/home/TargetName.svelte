<script lang="ts">
  // The chosen place's or instance's name in big letters and one line about it.
  import Icon from "../../components/Icon.svelte";
  import { formatPlayTime, formatRelative, t } from "../../i18n/index.svelte";
  import { instanceVersionLabel } from "../../api";
  import type { Target } from "./targets";

  let {
    target,
    level = "h1",
    more = [],
  }: {
    target: Target | null;
    /** The heading's level on the page. */
    level?: "h1" | "h2";
    /** Other facts for the end of the line. */
    more?: string[];
  } = $props();

  const about = $derived.by(() => {
    if (!target) return t("home.noInstance");
    const { instance, place, lastPlayed } = target;
    const parts = [
      place
        ? t(place.kind === "world" ? "home.worldIn" : "home.serverIn", { name: instance.name })
        : instanceVersionLabel(instance),
      lastPlayed ? formatRelative(lastPlayed) : t("home.noPlayYet"),
    ];
    if (!place && instance.playTimeSecs)
      parts.push(t("home.playTime", { time: formatPlayTime(instance.playTimeSecs) }));
    return [...parts, ...more].join(" · ");
  });
  const name = $derived(target?.name ?? "Aerion");
</script>

<!-- A long name gets smaller letters, so that it stays whole for as long as it can be read. -->
<svelte:element this={level} class="big" style:--letters={Math.max(8, name.length)}>{name}</svelte:element>
<p>
  {#if target}<Icon
      name={!target.place ? "navInstances" : target.place.kind === "world" ? "globe" : "monitor"}
      size={17}
    />{/if}<span class="truncate">{about}</span>
</p>

<style>
  .big {
    margin: 0;
    font-family: var(--font-display);
    /* A letter is about 0.72 of its height wide; the box is a container (`100cqw`). `--biggest`
       comes from pages that want it bigger or smaller. */
    font-size: clamp(2rem, calc(128cqw / var(--letters)), var(--biggest, min(5.4rem, 13vh)));
    font-weight: 800;
    letter-spacing: -0.035em;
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
  p {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    min-width: 0;
    margin: 0;
    font-size: 1.05rem;
  }
</style>
