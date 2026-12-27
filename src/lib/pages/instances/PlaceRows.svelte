<script lang="ts">
  // Worlds or servers of an instance, one under another. A click starts the game right there.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import type { PlaceKind } from "../../bindings";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Row } from "./lately";

  let { inst, kind, rows }: { inst: Instance; kind: PlaceKind; rows: Row[] } = $props();
</script>

<ul class="sheet {kind}">
  {#each rows as row (row.key)}
    {@const played = places.of(inst.id).find((p) => p.kind === kind && p.key === row.key)}
    {@const picture = (played?.view && places.picture(inst, played, true)) || row.icon}
    {@const when = row.lastPlayed || played?.lastPlayed}
    <li>
      <button
        disabled={app.isBusy(inst.id)}
        title={t("instancePanel.playHere", { name: row.name })}
        onclick={() => app.launch(inst.id, row.into)}
      >
        {#if picture}<img class:small={picture === row.icon} src={picture} alt="" decoding="async" />
        {:else}<span class="blank"><Icon name={kind === "world" ? "globe" : "monitor"} size={16} /></span
          >{/if}
        <span class="name truncate"
          >{row.name}{#if row.apart}<small>{row.apart}</small>{/if}</span
        >
        {#if when}<span class="when">{formatRelative(when)}</span>{/if}
        <span class="go"><Icon name="play" size={15} /></span>
      </button>
    </li>
  {/each}
</ul>

<style>
  ul {
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li + li {
    border-top: 1px solid var(--c-border);
  }
  button {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    padding: 0.5rem 0.75rem;
    border: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  button:hover:not(:disabled),
  button:focus-visible {
    background: var(--c-hover);
  }
  button:disabled {
    opacity: 0.6;
    cursor: default;
  }
  img,
  .blank {
    flex: none;
    width: 2.3rem;
    height: 2.3rem;
    border-radius: var(--r-sm);
    object-fit: cover;
  }
  /* A world is known by its view: wider than a server's icon. */
  .world :is(img, .blank) {
    width: 4.1rem;
  }
  /* The game's own icons are 64 pixels. */
  .small {
    image-rendering: pixelated;
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text-muted);
  }
  .name {
    flex: 1;
    min-width: 0;
  }
  small {
    margin-left: 0.5rem;
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  .when {
    flex: none;
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  .go {
    display: grid;
    color: var(--c-text-faint);
  }
  button:hover:not(:disabled) .go {
    color: var(--c-accent);
  }
</style>
