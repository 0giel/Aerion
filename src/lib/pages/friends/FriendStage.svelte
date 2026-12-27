<script lang="ts">
  // Friends standing together: the chosen one bigger, with what can be done; the others are
  // those who matter most right now (stage.ts says who and where).
  import { flip } from "svelte/animate";
  import { enter, moving } from "../../motion";
  import FriendActions from "./FriendActions.svelte";
  import Standing from "./Standing.svelte";
  import type { Person } from "./people";

  let {
    standing,
    chosen,
    onchoose,
  }: {
    /** From left to right. */
    standing: Person[];
    chosen: Person;
    onchoose: (key: string) => void;
  } = $props();

  const edge = (i: number) =>
    standing.length === 1 ? "" : i === 0 ? "left" : i === standing.length - 1 ? "right" : "";
</script>

<section class="stage" aria-label={chosen.name}>
  <ul>
    {#each standing as p, i (p.key)}
      <li class:chosen={p.key === chosen.key} animate:flip={{ duration: moving }} {@attach enter({ at: i })}>
        <Standing person={p} chosen={p.key === chosen.key} edge={edge(i)} onchoose={() => onchoose(p.key)} />
      </li>
    {/each}
  </ul>
  <!-- Its own layer in the same columns: a menu may reach out of the stage. -->
  <div class="layer">
    {#each standing as p, i (p.key)}
      <div class="column {edge(i)}">
        {#if p.key === chosen.key}
          <div class="actions" {@attach enter()}><FriendActions person={chosen} /></div>
        {/if}
      </div>
    {/each}
  </div>
</section>

<style>
  .stage {
    position: relative;
    z-index: 1;
    flex: 1;
    min-height: 0;
  }
  ul,
  .layer {
    position: absolute;
    inset: 0;
    display: flex;
    justify-content: center;
    margin: 0;
    /* Room for whoever grows at one of the ends. */
    padding: 0 max(var(--sp-3), 4.5%);
  }
  ul {
    border-radius: var(--r-lg);
    background:
      radial-gradient(60% 75% at 50% 60%, color-mix(in srgb, var(--c-accent) 40%, transparent), transparent),
      color-mix(in srgb, color-mix(in srgb, var(--c-accent) 8%, var(--c-surface)) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    list-style: none;
    overflow: hidden;
  }
  /* The floor's shade: the players come out of it, and the buttons stand on it. */
  ul::after {
    content: "";
    position: absolute;
    inset: auto 0 0;
    height: 38%;
    background: linear-gradient(transparent, color-mix(in srgb, var(--c-bg) 92%, transparent) 90%);
    pointer-events: none;
  }
  /* All as wide: whoever is chosen grows over the neighbours, and nobody moves. */
  li,
  .column {
    flex: 1 1 0;
    min-width: 0;
    max-width: 36rem;
  }
  li.chosen {
    z-index: 1;
  }
  .layer {
    z-index: 2;
    align-items: flex-end;
    pointer-events: none;
  }
  .column {
    display: flex;
    justify-content: center;
    padding-bottom: var(--sp-4);
  }
  /* Wide buttons at an end of the stage reach the other way. */
  .column.left {
    justify-content: flex-start;
  }
  .column.right {
    justify-content: flex-end;
  }
  .actions {
    display: flex;
    flex: none;
    justify-content: center;
    min-width: 100%;
  }
  .actions > :global(*) {
    pointer-events: auto;
  }
  /* Buttons without a colour of their own stand on the player's legs: they need a ground. */
  .actions :global(:is(.btn.beside, summary.icon-btn)) {
    /* Over what the menus' looks (neon, glass) say about buttons. */
    background: var(--c-surface-2) !important;
  }
</style>
