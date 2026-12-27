<script lang="ts">
  // Friends standing together: the chosen one in the middle with what can be done, those who matter
  // most right now beside them (stage.ts says who and where).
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
</script>

<section class="stage" aria-label={chosen.name}>
  <ul>
    {#each standing as p, i (p.key)}
      <li class:chosen={p.key === chosen.key} animate:flip={{ duration: moving }} {@attach enter({ at: i })}>
        <Standing person={p} chosen={p.key === chosen.key} onchoose={() => onchoose(p.key)} />
      </li>
    {/each}
  </ul>
  <div class="actions"><FriendActions person={chosen} /></div>
</section>

<style>
  .stage {
    position: relative;
    z-index: 1;
    flex: 1;
    min-height: 0;
  }
  ul {
    position: absolute;
    inset: 0;
    display: flex;
    align-items: flex-end;
    justify-content: center;
    margin: 0;
    padding: 0 var(--sp-3);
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
  li {
    flex: 1 1 0;
    min-width: 0;
    max-width: 24rem;
    height: 78%;
  }
  li.chosen {
    z-index: 1;
    flex-grow: 1.35;
    max-width: 34rem;
    height: calc(100% - var(--sp-4));
  }
  .actions {
    position: absolute;
    z-index: 2;
    right: 0;
    bottom: var(--sp-4);
    left: 0;
    display: flex;
    justify-content: center;
    pointer-events: none;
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
