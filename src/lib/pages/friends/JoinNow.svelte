<script lang="ts">
  // The small button that joins a friend's world without choosing them first. Nothing when they
  // host none.
  import Icon from "../../components/Icon.svelte";
  import { people } from "../../stores/people.svelte";
  import { t } from "../../i18n/index.svelte";
  import * as local from "./local";
  import type { Person } from "./people";

  let { person }: { person: Person } = $props();
  const label = $derived(`${t("friends.join")} · ${person.name}`);
</script>

{#if person.local && people.hosts(person)}
  {@const f = person.local}
  <button
    class="icon-btn sm join"
    disabled={!local.canJoin(f)}
    title={label}
    aria-label={label}
    onclick={() => local.join(f)}><Icon name="play" size={16} /></button
  >
{/if}

<style>
  .join {
    background: color-mix(in srgb, var(--c-accent) 24%, var(--c-surface));
    color: var(--c-accent);
  }
</style>
