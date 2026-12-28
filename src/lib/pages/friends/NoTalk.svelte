<script lang="ts">
  // Beside someone there is no talk with (yet): why, and how to play together without it.
  import Icon from "../../components/Icon.svelte";
  import { people } from "../../stores/people.svelte";
  import { t } from "../../i18n/index.svelte";
  import HowTo from "./HowTo.svelte";
  import PersonHead from "./PersonHead.svelte";
  import type { Person } from "./people";

  let { person }: { person: Person | undefined } = $props();
</script>

<div class="card">
  {#if person}<PersonHead {person} />{/if}
  <HowTo />
  {#if person && people.chatOn}
    <p class="later"><Icon name="chat" size={18} />{t("friends.talkLater")}</p>
  {/if}
</div>

<style>
  .card {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-4);
  }
  .later {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    margin: 0;
    padding-top: var(--sp-3);
    border-top: 1px solid var(--c-border);
    font-size: 0.9rem;
    color: var(--c-text-muted);
  }
  .later :global(.icon) {
    flex: none;
  }
</style>
