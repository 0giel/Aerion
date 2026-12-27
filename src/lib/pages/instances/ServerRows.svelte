<script lang="ts">
  // The saved servers of an instance, one under another in a box as tall as the cards beside it.
  // A click starts the game right there.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import type { Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import type { Row } from "./lately";

  let { inst, rows }: { inst: Instance; rows: Row[] } = $props();

  /** The game doesn't note when a server was joined; the launcher does. */
  const joined = (address: string) =>
    places.of(inst.id).find((p) => p.kind === "server" && p.key === address)?.lastPlayed;
</script>

<!-- Room for three: a single server doesn't become one huge row. -->
<ul class="sheet" style:--rows={Math.max(3, rows.length)}>
  {#each rows as row (row.key)}
    {@const when = joined(row.key)}
    <li>
      <button
        disabled={app.isBusy(inst.id)}
        title={t("instancePanel.playHere", { name: row.name })}
        onclick={() => app.launch(inst.id, row.into)}
      >
        {#if row.icon}<img src={row.icon} alt="" decoding="async" />
        {:else}<span class="blank"><Icon name="monitor" size={16} /></span>{/if}
        <span class="text">
          <span class="truncate">{row.name}</span>
          {#if row.apart || when}
            <small class="truncate"
              >{[row.apart, when && formatRelative(when)].filter(Boolean).join(" · ")}</small
            >
          {/if}
        </span>
        <span class="go"><Icon name="play" size={15} /></span>
      </button>
    </li>
  {/each}
</ul>

<style>
  ul {
    display: grid;
    grid-template-rows: repeat(var(--rows), minmax(3rem, 1fr));
    height: 100%;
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
    height: 100%;
    padding: 0.4rem 0.9rem;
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
  }
  .blank {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    color: var(--c-text-muted);
  }
  .text {
    display: grid;
    flex: 1;
    min-width: 0;
  }
  small {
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
