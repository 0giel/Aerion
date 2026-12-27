<script lang="ts">
  // Everyone who isn't on the stage, as small tiles in rows. A click brings them there.
  import { flip } from "svelte/animate";
  import SkinFace from "../../components/SkinFace.svelte";
  import { people } from "../../stores/people.svelte";
  import { enter, moving } from "../../motion";
  import { about } from "./about";
  import JoinNow from "./JoinNow.svelte";
  import type { Person } from "./people";

  let {
    list,
    chosen,
    steady,
    onchoose,
  }: {
    list: Person[];
    /** Only a search shows the chosen one here too. */
    chosen: string;
    /** The same height however many there are: a search must not move the stage. */
    steady: boolean;
    onchoose: (key: string) => void;
  } = $props();
</script>

<ul class:steady>
  {#each list as p, i (p.key)}
    {@const line = about(p)}
    {@const unread = people.unread(p)}
    <li class:chosen={p.key === chosen} animate:flip={{ duration: moving }} {@attach enter({ at: i })}>
      <button class="entry" aria-pressed={p.key === chosen} onclick={() => onchoose(p.key)}>
        <SkinFace skinUrl={people.skin(p)} size={40} />
        <span class="text">
          <span class="name truncate">{p.name}</span>
          {#if line}<span class="line truncate {line.tone}" title={line.text}>{line.text}</span>{/if}
        </span>
        {#if unread}<span class="badge accent">{unread}</span>{/if}
      </button>
      <JoinNow person={p} />
    </li>
  {/each}
</ul>

<style>
  ul {
    display: grid;
    flex: 0 1 auto;
    grid-template-columns: repeat(auto-fill, minmax(13.5rem, 1fr));
    grid-auto-rows: 4rem;
    gap: var(--sp-2);
    max-height: 38%;
    margin: 0;
    padding: 1px var(--sp-3) var(--sp-3) 1px;
    list-style: none;
    mask-image: linear-gradient(#000 calc(100% - var(--sp-4)), transparent);
    overflow: auto;
    scrollbar-width: thin;
  }
  .steady {
    flex: 0 0 38%;
  }
  li {
    display: flex;
    align-items: center;
    padding-right: 0.7rem;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 74%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    transition: background var(--dur) var(--ease);
  }
  li:hover {
    background: var(--c-hover);
  }
  li.chosen {
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  .entry {
    display: flex;
    flex: 1;
    align-items: center;
    gap: 0.75rem;
    min-width: 0;
    height: 100%;
    padding: 0 0 0 0.7rem;
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.35;
  }
  .name {
    font-weight: 620;
  }
  .line {
    font-size: 0.84rem;
  }
  .muted {
    color: var(--c-text-muted);
  }
  .plain {
    font-weight: 600;
  }
  .ok {
    font-weight: 600;
    color: var(--c-success);
  }
</style>
