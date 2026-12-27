<script lang="ts">
  // One section of Settings: its groups under each other. Its name is the page's big title; it is
  // written here only in the search results, where many sections stand together.
  import type { Snippet } from "svelte";
  import { t } from "../../i18n/index.svelte";
  import type { SectionId } from "./sections";

  let { id, lead, children }: { id: SectionId; lead?: string; children: Snippet } = $props();
</script>

<section id="set-{id}" data-set-page>
  <h2>{t(`settings.sections.${id}`)}</h2>
  {#if lead}<p class="lead">{lead}</p>{/if}
  {@render children()}
</section>

<style>
  section {
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  h2 {
    display: none;
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.5rem;
    letter-spacing: -0.02em;
  }
  :global(.searching) h2 {
    display: block;
  }
  .lead {
    max-width: 60rem;
    margin: 0;
    color: var(--c-text-muted);
  }
  :global(.searching) .lead {
    display: none;
  }
</style>
