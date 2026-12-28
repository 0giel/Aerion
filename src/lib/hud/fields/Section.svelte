<script lang="ts">
  // Settings behind their name; what they are set to is said beside it.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";

  let { title, says, children }: { title: string; says: string; children: Snippet } = $props();
</script>

<details>
  <summary>
    <span>{title}</span>
    <small class="truncate">{says}</small>
    <Icon name="chevronDown" size={16} />
  </summary>
  <div class="inside">{@render children()}</div>
</details>

<style>
  details:not(:first-child) {
    border-top: 1px solid var(--c-border);
  }
  summary {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    min-height: 2.6rem;
    list-style: none;
    cursor: pointer;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  summary > span {
    flex: 1;
  }
  small {
    max-width: 55%;
    font-size: 0.88rem;
    color: var(--c-text-muted);
  }
  summary :global(.icon) {
    flex: none;
    color: var(--c-text-faint);
    transition: transform var(--dur) var(--ease);
  }
  [open] > summary :global(.icon) {
    transform: rotate(180deg);
  }
  .inside {
    margin-bottom: var(--sp-2);
    padding: 0 var(--sp-3);
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 4%, transparent);
  }
</style>
