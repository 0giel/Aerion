<script lang="ts">
  // One person on the stage: their name and what matters about them, and their player below. A click
  // chooses them: they grow where they stand. Only the chosen one moves and looks at the cursor: five moving players cost too much.
  import Figure from "../../components/Figure.svelte";
  import { imgUrl } from "../../api";
  import { hasThinArms } from "../../skinTexture";
  import { enter } from "../../motion";
  import { people } from "../../stores/people.svelte";
  import { about, tie, world } from "./about";
  import JoinNow from "./JoinNow.svelte";
  import type { Person } from "./people";

  let {
    person,
    chosen,
    edge,
    onchoose,
  }: {
    person: Person;
    chosen: boolean;
    /** They stand at this end of the stage: a long name reaches the other way. */
    edge: "left" | "right" | "";
    onchoose: () => void;
  } = $props();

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
  <button class="who" aria-pressed={chosen} onclick={onchoose} aria-label={person.name}></button>
  <div class="plate {edge}" {@attach enter({ of: chosen, y: chosen ? 10 : -10 })}>
    <span class="name"
      >{person.name}{#if unread}<span class="badge accent">{unread}</span>{/if}</span
    >
    {#if line}<span class="line truncate {line.tone}" title={line.text}>{line.text}</span>{/if}
  </div>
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
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: var(--r-lg);
    background: none;
    cursor: pointer;
  }
  .chosen .who {
    pointer-events: none;
  }
  .standing {
    /* What the chosen one's name and line take of the height, and how big the others are. */
    --name: clamp(1.4rem, 4.2vh, 3.2rem);
    --above: calc(var(--sp-4) + var(--name) * 1.2 + 1.9rem);
    --small: 0.72;
  }
  /* Everyone is drawn as big as the chosen one and only scaled down: growing costs no drawing. */
  .figure {
    position: absolute;
    inset: var(--above) -22% 0;
    transform: scale(var(--small));
    transform-origin: 50% 100%;
    filter: brightness(0.72);
    pointer-events: none;
    transition:
      transform calc(var(--dur) * 2) var(--ease),
      filter var(--dur) var(--ease);
  }
  .standing:hover .figure {
    filter: none;
  }
  .chosen .figure {
    transform: none;
    filter: none;
  }
  /* Right over the head of a small one; at the top over the chosen one. */
  .plate {
    position: absolute;
    right: 0;
    bottom: calc((100% - var(--above)) * var(--small) + var(--sp-2));
    left: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 0 var(--sp-2);
    line-height: 1.35;
    pointer-events: none;
  }
  .chosen .plate {
    top: var(--sp-4);
    bottom: auto;
  }
  .chosen .plate:is(.left, .right) {
    width: max-content;
    min-width: 100%;
  }
  .chosen .plate.left {
    right: auto;
  }
  .chosen .plate.right {
    left: auto;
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
    font-size: var(--name);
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
  /* Over the floor's shade. */
  .join {
    position: absolute;
    z-index: 1;
    bottom: var(--sp-5);
    left: 50%;
    transform: translateX(-50%);
  }
</style>
