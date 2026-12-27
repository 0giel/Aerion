<script lang="ts">
  // A card that is a picture with a name on it: a world or a server. A click chooses it, its small
  // button starts the game. It fills the box it is put in.
  import Icon from "./Icon.svelte";
  import InstanceArt from "../pages/instance/InstanceArt.svelte";
  import type { Instance } from "../api";
  import { t } from "../i18n/index.svelte";

  let {
    inst,
    picture,
    name,
    about,
    chosen = false,
    busy = false,
    onpick,
    onopen,
    onplay,
  }: {
    /** Whose island is shown when there is no picture. */
    inst: Instance;
    picture: string | undefined;
    name: string;
    /** One quiet line under the name. */
    about: string;
    chosen?: boolean;
    /** It can't be started now. */
    busy?: boolean;
    onpick: () => void;
    /** A double click. */
    onopen?: () => void;
    onplay: () => void;
  } = $props();

  const play = $derived(t("instancePanel.playHere", { name }));
</script>

<div class="picture-card" class:chosen>
  <button class="pick" aria-pressed={chosen} onclick={onpick} ondblclick={onopen}>
    {#if picture}<img src={picture} alt="" loading="lazy" decoding="async" />
    {:else}<InstanceArt {inst} scale={1.75} tinted />{/if}
    <span class="names">
      <span class="name truncate">{name}</span>
      <span class="about truncate">{about}</span>
    </span>
  </button>
  <button class="go" title={play} aria-label={play} disabled={busy} onclick={onplay}
    ><Icon name="play" size={15} /></button
  >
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
  .picture-card:hover img {
    transform: scale(1.04);
  }
  .names {
    position: absolute;
    inset: auto 0 0;
    display: grid;
    padding: 1.8rem 0.8rem 0.5rem;
    background: linear-gradient(transparent, color-mix(in srgb, var(--c-bg) 88%, transparent) 70%);
  }
  .name {
    font-size: 0.96rem;
    font-weight: 600;
  }
  .about {
    font-size: 0.78rem;
  }
  .go {
    position: absolute;
    top: 0.5rem;
    right: 0.5rem;
    display: grid;
    place-items: center;
    width: 2rem;
    height: 2rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-bg) 76%, transparent);
    color: var(--c-text);
    cursor: pointer;
    transition:
      background var(--dur) var(--ease),
      color var(--dur) var(--ease);
  }
  .go:hover:not(:disabled),
  .go:focus-visible {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .go:disabled {
    opacity: 0.4;
    cursor: default;
  }
</style>
