<script lang="ts">
  // The worlds at the page's side: those in the cloud, by instance or as one list, then those that
  // are not in it.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import type { CloudRow } from "../../stores/cloud.svelte";
  import StateMark from "./StateMark.svelte";
  import { lookOf } from "./words";
  import { pictureOf, type CloudWorlds, type Sort } from "./worlds.svelte";

  let { worlds }: { worlds: CloudWorlds } = $props();

  /** From so many on there is a search. */
  const MANY = 8;
  const SORTS: [Sort, string][] = [
    ["instance", "cloud.sortInstance"],
    ["size", "cloud.sortSize"],
    ["new", "cloud.sortNew"],
  ];
  /** With nothing in the cloud, or while searching, what is not in it is the list. */
  const showOutside = $derived(!worlds.groups.length || !!worlds.query);
</script>

{#snippet row(r: CloudRow, about = "")}
  {@const picture = pictureOf(r, true)}
  <li>
    <button
      class="world"
      aria-pressed={worlds.chosen?.key === r.key}
      title="{r.name} · {r.instanceName || t('cloud.noInstance')}"
      onclick={() => worlds.choose(r)}
    >
      <span class="picture"
        >{#if picture}<img src={picture} alt="" loading="lazy" decoding="async" />{:else}<Icon
            name="globe"
            size={20}
          />{/if}</span
      >
      <span class="words">
        <strong class="truncate">{r.name}</strong>
        <span class="state"
          >{#if about}<span class="truncate">{about}</span>{:else}<StateMark
              look={lookOf(r, worlds.uploadOf(r))}
            />{/if}</span
        >
      </span>
    </button>
  </li>
{/snippet}

{#if worlds.count >= MANY}
  <input
    class="input"
    bind:value={worlds.query}
    data-page-search
    placeholder={t("cloud.find")}
    aria-label={t("cloud.find")}
  />
{/if}
<div class="segmented" role="group" aria-label={t("cloud.sort")}>
  {#each SORTS as [key, name] (key)}
    <button aria-pressed={worlds.sort === key} onclick={() => (worlds.sort = key)}>{t(name)}</button>
  {/each}
</div>
<div class="tab-scroll list">
  {#each worlds.groups as g (`${g.instance}/${g.name}`)}
    {#if g.name}
      <div class="head">
        <span class="truncate">{g.name}</span>
        {#if g.instance}
          {@const id = g.instance}
          {@const on = worlds.everyOn(id)}
          <button
            aria-pressed={on}
            title={t("cloud.everyHint")}
            disabled={worlds.busy}
            onclick={() => worlds.toggleEvery(id)}
            ><Icon name={on ? "check" : "plus"} size={13} />{t("cloud.every")}</button
          >
        {/if}
      </div>
    {/if}
    <ul>
      {#each g.rows as r (r.key)}{@render row(r)}{/each}
    </ul>
  {/each}
  {#if worlds.outside.length}
    <details open={showOutside}>
      <summary><Icon name="chevronDown" size={14} />{t("cloud.outside")} · {worlds.outside.length}</summary>
      <ul>
        {#each worlds.outside as r (r.key)}{@render row(r, r.instanceName)}{/each}
      </ul>
    </details>
  {/if}
  {#if !worlds.groups.length && !worlds.outside.length}
    <p class="small muted">{t("cloud.nothingFound")}</p>
  {/if}
</div>

<style>
  .segmented {
    display: flex;
  }
  .segmented button {
    flex: 1;
    padding-inline: 0.3rem;
  }
  .list {
    display: flex;
    flex-direction: column;
    gap: 0.2rem;
  }
  ul {
    display: grid;
    gap: 2px;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .world {
    display: grid;
    grid-template-columns: 4.6rem minmax(0, 1fr);
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    padding: 0.35rem;
    border: 0;
    border-radius: var(--r-md);
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .world:hover {
    background: var(--c-hover);
  }
  .world[aria-pressed="true"] {
    background: color-mix(in srgb, var(--c-accent) 18%, transparent);
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 70%, transparent);
  }
  .picture {
    display: grid;
    place-items: center;
    height: 2.7rem;
    overflow: hidden;
    border-radius: calc(var(--r-md) - 0.2rem);
    background: color-mix(in srgb, var(--c-accent) 14%, var(--c-surface-2));
    color: var(--c-accent);
  }
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .words {
    display: grid;
    min-width: 0;
  }
  .state {
    display: flex;
    min-width: 0;
    color: var(--c-text-muted);
    font-size: 0.84rem;
  }
  .head,
  summary {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    padding: 0.1rem 0.35rem;
    color: var(--c-text-muted);
    font-size: 0.84rem;
    font-weight: 600;
  }
  .head > span {
    flex: 1;
  }
  .head button {
    display: inline-flex;
    flex: none;
    align-items: center;
    gap: 0.25rem;
    padding: 0.15rem 0.45rem;
    border: 0;
    border-radius: var(--r-sm);
    background: none;
    color: inherit;
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }
  /* Said once for all under the mouse; the chosen world's menu has it too. */
  .head:not(:hover, :focus-within) button[aria-pressed="false"] {
    opacity: 0;
  }
  .head button:hover {
    background: var(--c-hover);
    color: var(--c-text);
  }
  .head button[aria-pressed="true"] {
    color: var(--c-accent);
  }
  summary {
    list-style: none;
    cursor: pointer;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  details:not([open]) summary :global(svg) {
    transform: rotate(-90deg);
  }
  p {
    margin: 0.4rem;
  }
</style>
