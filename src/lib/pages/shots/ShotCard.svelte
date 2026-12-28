<script lang="ts">
  // One screenshot in a gallery: a click opens it, and under the mouse it can be copied, saved,
  // deleted or marked.
  import { screenshotCardUrl } from "../../api";
  import type { GalleryShot } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { copyShot, saveShots } from "./actions";

  let {
    shot: s,
    owner = false,
    marked = false,
    marking = false,
    onopen,
    onmark,
    ondelete,
  }: {
    shot: GalleryShot;
    /** Says which instance it is from. */
    owner?: boolean;
    marked?: boolean;
    /** Some are marked: a click marks this one too. */
    marking?: boolean;
    onopen: () => void;
    /** `range`: with everything since the one marked last. Without it there is no mark. */
    onmark?: (range: boolean) => void;
    ondelete: () => void;
  } = $props();

  let shown = $state(false);
  const when = $derived(formatRelative(s.taken));
</script>

{#snippet tool(icon: string, text: string, run: () => void)}
  <button class="icon-btn" title={text} aria-label={text} onclick={run}><Icon name={icon} size={17} /></button
  >
{/snippet}

<div class="shot" class:marked class:marking>
  <button
    class="open"
    title={s.name}
    aria-label="{s.instanceName} · {when}"
    onclick={(e) => (marking && onmark ? onmark(e.shiftKey) : onopen())}
  >
    <img
      class:shown
      src={screenshotCardUrl(s.instanceId, s.name)}
      alt=""
      loading="lazy"
      decoding="async"
      onload={() => (shown = true)}
    />
    <span class="words">
      {#if owner}<strong class="truncate">{s.instanceName}</strong>{/if}
      <span class="when">{when}</span>
    </span>
  </button>
  {#if onmark}
    <button
      class="mark"
      aria-pressed={marked}
      title={t("shots.mark")}
      aria-label={t("shots.mark")}
      onclick={(e) => onmark(e.shiftKey)}><Icon name="check" size={16} /></button
    >
  {/if}
  {#if !marking}
    <div class="tools">
      {@render tool("copy", t("shots.copy"), () => copyShot(s))}
      {@render tool("download", t("shots.saveAs"), () => saveShots([s]))}
      {@render tool("trash", t("common.delete"), ondelete)}
    </div>
  {/if}
</div>

<style>
  .shot {
    position: relative;
    overflow: hidden;
    aspect-ratio: 16 / 9;
    border-radius: var(--r-lg);
    background: var(--c-surface-2);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 12%, transparent);
    transition: box-shadow var(--dur) var(--ease);
  }
  .marked {
    box-shadow: 0 0 0 3px var(--c-accent);
  }
  .open {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: inherit;
    background: none;
    /* White in every theme: it stands on a shaded picture, not on the page. */
    color: #fff;
    text-align: left;
    cursor: zoom-in;
  }
  .marking .open {
    cursor: pointer;
  }
  .open:focus-visible {
    outline-offset: -3px;
  }
  img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    opacity: 0;
    transition:
      transform var(--dur-slow) var(--ease),
      opacity 0.25s ease;
  }
  .shown {
    opacity: 1;
  }
  .shot:hover img {
    transform: scale(1.03);
  }
  .words {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    padding: 2.6rem 0.9rem 0.65rem;
    background: linear-gradient(transparent, rgb(0 0 0 / 0.72));
    line-height: 1.3;
  }
  .when {
    font-size: 0.84rem;
  }
  .mark {
    position: absolute;
    top: 0.6rem;
    left: 0.6rem;
    display: grid;
    place-items: center;
    width: 1.9rem;
    height: 1.9rem;
    padding: 0;
    border: 2px solid rgb(255 255 255 / 0.8);
    border-radius: var(--r-md);
    background: rgb(0 0 0 / 0.45);
    color: transparent;
    cursor: pointer;
  }
  .mark:hover {
    color: #fff;
  }
  .mark[aria-pressed="true"] {
    border-color: var(--c-accent);
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .tools {
    position: absolute;
    right: 0.5rem;
    bottom: 0.5rem;
    display: flex;
    gap: 0.25rem;
  }
  /* The looks colour these buttons for the page; here they stand on a picture. */
  .tools.tools.tools .icon-btn {
    border-color: transparent;
    background: rgb(0 0 0 / 0.55);
    color: #fff;
  }
  .tools.tools.tools .icon-btn:hover {
    background: rgb(0 0 0 / 0.8);
  }
  .shot:not(.marking, :hover, :focus-within) :is(.mark, .tools) {
    opacity: 0;
  }
</style>
