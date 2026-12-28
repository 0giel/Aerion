<script lang="ts">
  // Who the column beside the stage is about: the face, the name and the world they host.
  import SkinFace from "../../components/SkinFace.svelte";
  import { people } from "../../stores/people.svelte";
  import { tie, world } from "./about";
  import type { Person } from "./people";

  let { person }: { person: Person } = $props();
  const line = $derived(tie(person) ?? world(person));
</script>

<div class="head">
  <SkinFace skinUrl={people.skin(person)} size={40} />
  <div class="who">
    <span class="name truncate">{person.name}</span>
    <span class="small truncate {line.tone}">{line.text}</span>
  </div>
</div>

<style>
  .head {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding-bottom: var(--sp-3);
    border-bottom: 1px solid var(--c-border);
  }
  .who {
    display: grid;
    min-width: 0;
    line-height: 1.35;
  }
  .name {
    font-weight: 650;
  }
  .muted {
    color: var(--c-text-muted);
  }
  .ok {
    font-weight: 600;
    color: var(--c-success);
  }
</style>
