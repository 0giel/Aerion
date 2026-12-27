<script lang="ts">
  // The chosen person like on Start: their player big behind the slanted cut, and in front the name,
  // the world they host and what can be done.
  import Figure from "../../components/Figure.svelte";
  import Slant from "../../components/Slant.svelte";
  import { people } from "../../stores/people.svelte";
  import { enter } from "../../motion";
  import { hasThinArms } from "../../skinTexture";
  import { imgUrl } from "../../api";
  import { tie, world } from "./about";
  import FriendActions from "./FriendActions.svelte";
  import type { Person } from "./people";

  let { person }: { person: Person } = $props();

  const line = $derived(tie(person) ?? world(person));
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
  let height = $state(0);
</script>

<section class="banner" aria-label={person.name}>
  <div class="art" bind:clientHeight={height} style:--slant-lean="{height * 0.3}px">
    <div class="figure" {@attach enter({ of: person.key, x: 30, y: 0 })}>
      <Figure skinUrl={skin} {slim} />
    </div>
    <Slant />
  </div>
  <div class="front" {@attach enter({ of: person.key, x: -18, y: 0 })}>
    <h2 class="truncate">{person.name}</h2>
    <p class={line.tone}>{line.text}</p>
    <FriendActions {person} />
  </div>
</section>

<style>
  .banner {
    position: relative;
    z-index: 1;
    flex: none;
    height: clamp(11.5rem, 34vh, 30rem);
    --slant-top: 66%;
  }
  .art {
    position: absolute;
    inset: 0;
    overflow: hidden;
    border-radius: var(--r-lg);
    background:
      radial-gradient(
        closest-side at 82% 50%,
        color-mix(in srgb, var(--c-accent) 34%, transparent),
        transparent
      ),
      linear-gradient(color-mix(in srgb, var(--c-accent) 16%, var(--c-surface-2)), var(--c-surface-2));
  }
  .figure {
    position: absolute;
    inset: 7% 2% 0 66%;
  }
  .front {
    position: absolute;
    left: var(--sp-5);
    right: 42%;
    bottom: var(--sp-5);
  }
  h2 {
    font-family: var(--font-display);
    font-size: clamp(1.5rem, 6vh, 4.6rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.2;
  }
  p {
    margin: 0 0 var(--sp-3);
    font-size: max(0.95rem, calc(var(--xl) * 0.8));
  }
  .muted {
    color: var(--c-text-muted);
  }
  .ok {
    font-weight: 600;
    color: var(--c-success);
  }
</style>
