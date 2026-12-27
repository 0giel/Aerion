<script lang="ts">
  // Where the copy of a world stands: an icon in its colour and the words.
  import Icon from "../../components/Icon.svelte";
  import type { Look } from "./words";

  let { look }: { look: Look } = $props();
</script>

<span class="mark {look.tone}"
  >{#if look.tone === "busy"}<span class="spinner sm"></span>{:else}<Icon
      name={look.icon}
      size={16}
    />{/if}<span class="truncate">{look.label}</span></span
>

<style>
  .mark {
    display: inline-flex;
    align-items: center;
    gap: 0.4rem;
    min-width: 0;
  }
  .ok > :global(.icon) {
    color: var(--c-success);
  }
  .warn > :global(.icon) {
    color: var(--c-warning);
  }
</style>
