<script lang="ts">
  // A card that is a picture with a name on it: a world, a server or an instance. A click chooses it and its
  // small button starts the game; where there is nothing to choose, a click starts it too. It fills
  // the box it is put in.
  import Icon from "./Icon.svelte";
  import InstanceArt from "../pages/instance/InstanceArt.svelte";
  import type { Instance } from "../api";
  import { t } from "../i18n/index.svelte";

  let {
    inst,
    picture,
    tiny = false,
    name,
    about,
    chosen = false,
    busy = false,
    hint,
    favorite = false,
    onfavorite,
    onpick,
    onopen,
    onplay,
  }: {
    /** Whose island is shown when there is no picture. */
    inst: Instance;
    picture: string | undefined;
    /** The picture has few pixels (the game's own icon of a world): shown as blocks, not as a blur. */
    tiny?: boolean;
    name: string;
    /** One quiet line under the name. */
    about: string;
    chosen?: boolean;
    /** It can't be started now. */
    busy?: boolean;
    /** What the button that starts it says; without it: that it goes right into this place. */
    hint?: string;
    favorite?: boolean;
    /** With it the card has a star, and its buttons show only on the chosen card and under the mouse. */
    onfavorite?: () => void;
    /** Without it the whole card is one button that starts the game. */
    onpick?: () => void;
    /** A double click. */
    onopen?: () => void;
    onplay: () => void;
  } = $props();

  const play = $derived(hint ?? t("instancePanel.playHere", { name }));
  const mark = $derived(t(favorite ? "instances.unfavorite" : "instances.favorite"));
</script>

<div class="picture-card" class:chosen class:quiet={onfavorite}>
  <button
    class="pick"
    title={onpick ? undefined : play}
    aria-pressed={onpick ? chosen : undefined}
    disabled={!onpick && busy}
    onclick={onpick ?? onplay}
    ondblclick={onopen}
  >
    {#if picture}<img class:tiny src={picture} alt="" loading="lazy" decoding="async" />
    {:else}<InstanceArt {inst} scale={1.75} tinted />{/if}
    <span class="names">
      <span class="name truncate">{name}</span>
      <span class="about truncate">{about}</span>
    </span>
  </button>
  {#if onpick}
    <button class="go" title={play} aria-label={play} disabled={busy} onclick={onplay}
      ><Icon name="play" size={15} /></button
    >
  {:else}
    <span class="go" class:off={busy} aria-hidden="true"><Icon name="play" size={15} /></span>
  {/if}
  {#if onfavorite}
    <button
      class="star"
      class:on={favorite}
      title={mark}
      aria-label={mark}
      aria-pressed={favorite}
      onclick={onfavorite}><Icon name="star" size={15} /></button
    >
  {/if}
</div>

<style>
  .picture-card {
    position: relative;
    height: 100%;
    min-width: 0;
    overflow: hidden;
    border-radius: var(--r-lg);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    background: var(--c-surface);
    --island-top: -18%;
    --island-right: 6%;
    transition: box-shadow var(--dur) var(--ease);
  }
  .chosen {
    box-shadow: 0 0 0 2px var(--c-accent);
  }
  .pick {
    position: absolute;
    inset: 0;
    width: 100%;
    border: 0;
    padding: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .pick:disabled {
    cursor: default;
  }
  .pick:focus-visible {
    outline-offset: -3px;
  }
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform var(--dur-slow) var(--ease);
  }
  .tiny {
    image-rendering: pixelated;
  }
  .picture-card:hover img {
    transform: scale(1.04);
  }
  .names {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    padding: 1.8rem 0.8rem 0.5rem;
    background: linear-gradient(transparent, rgb(0 0 0 / 0.78) 70%);
    /* White in every theme: it stands on a shaded picture, not on the page. */
    color: #fff;
  }
  .name {
    font-size: 0.96rem;
    font-weight: 600;
  }
  .about {
    font-size: 0.78rem;
  }
  .go,
  .star {
    position: absolute;
    top: 0.5rem;
    display: grid;
    place-items: center;
    width: 2rem;
    height: 2rem;
    border: 0;
    border-radius: var(--r-md);
    background: rgb(0 0 0 / 0.55);
    color: #fff;
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  .go {
    right: 0.5rem;
  }
  .star {
    left: 0.5rem;
  }
  .star:is(:hover, .on) {
    color: #ffc53d;
  }
  .star.on :global(svg) {
    fill: currentColor;
  }
  .quiet:not(.chosen, :hover, :focus-within) :is(.go, .star:not(.on)) {
    opacity: 0;
  }
  span.go {
    pointer-events: none;
  }
  .go:hover:not(:disabled),
  .go:focus-visible,
  .pick:is(:hover, :focus-visible):not(:disabled) + span.go {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .go:is(:disabled, .off) {
    opacity: 0.4;
    cursor: default;
  }
</style>
