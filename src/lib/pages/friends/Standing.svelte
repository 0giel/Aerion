<script lang="ts">
  // One person on the stage: their name and what matters about them, and their player below. A click
  // chooses them. Only the chosen one moves and looks at the cursor: five moving players cost too much.
  import Figure from "../../components/Figure.svelte";
  import { imgUrl } from "../../api";
  import { hasThinArms } from "../../skinTexture";
  import { people } from "../../stores/people.svelte";
  import { about, tie, world } from "./about";
  import JoinNow from "./JoinNow.svelte";
  import type { Person } from "./people";

  let { person, chosen, onchoose }: { person: Person; chosen: boolean; onchoose: () => void } = $props();

  const line = $derived(chosen ? (tie(person) ?? world(person)) : about(person));
  const unread = $derived(chosen ? 0 : people.unread(person));
  const skin = $derived(people.skin(person));
  /** Only an account's own skin comes with its kind of arms; here the picture has to tell. */
  let slim = $state(false);
  $effect(() => {
    let stale = false;
    void hasThinArms(imgUrl(skin)).then((thin) => {
      if (!stale) slim = thin;
    });
    return () => (stale = true);
  });
</script>

<div class="standing" class:chosen>
  <div class="figure"><Figure skinUrl={skin} {slim} still={!chosen} /></div>
  <button class="who" aria-pressed={chosen} onclick={onchoose}>
    <span class="name"
      >{person.name}{#if unread}<span class="badge accent">{unread}</span>{/if}</span
    >
    <span class="line truncate {line.tone}" title={line.text}>{line.text}</span>
  </button>
  {#if !chosen}<span class="join"><JoinNow {person} /></span>{/if}
</div>

<style>
  .standing {
    position: relative;
    height: 100%;
  }
  /* The whole place is the button; the player stands behind it. */
  .who {
    position: absolute;
    inset: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    width: 100%;
    padding: 0 var(--sp-2);
    border: 0;
    border-radius: var(--r-lg);
    background: none;
    color: var(--c-text);
    line-height: 1.35;
    cursor: pointer;
  }
  .chosen .who {
    pointer-events: none;
  }
  .name {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    font-size: 1.15rem;
    font-weight: 650;
    white-space: nowrap;
  }
  .chosen .name {
    font-family: var(--font-display);
    font-size: clamp(1.4rem, 4.2vh, 3.2rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.2;
  }
  .line {
    max-width: 100%;
    font-size: 0.9rem;
  }
  .chosen .line {
    max-width: none;
    overflow: visible;
    font-size: 1rem;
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
  .figure {
    position: absolute;
    inset: 3.4rem 0 0;
    filter: brightness(0.72);
    transition: filter var(--dur) var(--ease);
  }
  .chosen .figure {
    inset: calc(clamp(1.4rem, 4.2vh, 3.2rem) * 1.2 + 1.9rem) 0 0;
    filter: none;
    pointer-events: none;
  }
  .standing:hover .figure {
    filter: none;
  }
  /* Over the floor's shade. */
  .join {
    position: absolute;
    z-index: 1;
    bottom: var(--sp-5);
    left: 50%;
    transform: translateX(-50%);
  }
</style>
