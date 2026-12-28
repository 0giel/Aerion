<script lang="ts">
  // How two players get into one world, in three steps: big ones beside a friend there is no talk
  // with, or behind a small button over the page.
  import { t } from "../../i18n/index.svelte";

  let { popup = false }: { popup?: boolean } = $props();
  const STEPS = ["s1", "s2", "s3"] as const;

  let box = $state<HTMLDetailsElement>();
  /** Steps lying over the page close on a click beside them. */
  function close(e: MouseEvent) {
    if (box && !box.contains(e.target as Node)) box.open = false;
  }
</script>

<svelte:window onclick={close} />

{#snippet steps()}
  <ol>
    {#each STEPS as s, i (s)}
      <li>
        <span class="number" aria-hidden="true">{i + 1}</span>
        <strong>{t(`friends.howSteps.${s}.title`)}</strong>
        <span class="muted">{t(`friends.howSteps.${s}.text`)}</span>
      </li>
    {/each}
  </ol>
{/snippet}

{#if popup}
  <details bind:this={box}>
    <summary>{t("friends.howTitle")}</summary>
    {@render steps()}
  </details>
{:else}
  <section>
    <h3>{t("friends.howTitle")}</h3>
    {@render steps()}
  </section>
{/if}

<style>
  ol {
    display: grid;
    gap: var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    column-gap: var(--sp-3);
    line-height: 1.4;
  }
  .number {
    grid-row: span 2;
    font-family: var(--font-display);
    font-weight: 800;
    color: var(--c-accent);
  }
  .muted {
    font-size: 0.9rem;
  }
  section {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-5);
    justify-content: safe center;
  }
  section ol {
    gap: var(--sp-5);
  }
  section .number {
    width: 1.3ch;
    font-size: 2.6rem;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  section strong {
    font-size: 1.05rem;
  }
  details {
    position: relative;
  }
  summary {
    font-size: 0.88rem;
    font-weight: 600;
    color: var(--c-text-muted);
    cursor: pointer;
  }
  details ol {
    position: absolute;
    top: calc(100% + var(--sp-2));
    right: 0;
    z-index: 5;
    width: 24rem;
    max-width: 80vw;
    padding: var(--sp-4);
    background: var(--c-surface-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    box-shadow: var(--shadow-md);
  }
</style>
