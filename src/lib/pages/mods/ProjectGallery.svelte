<script lang="ts">
  // A project's pictures; a click shows one over the whole window, the arrows go through them.
  import { providerImg, type ProjectDetails, type ProjectSummary } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { toBody } from "../../toBody";

  let { provider, pictures }: { provider: ProjectSummary["provider"]; pictures: ProjectDetails["gallery"] } =
    $props();

  let big = $state<number>();

  const STEPS: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1 };
  /** Before anyone else hears of the key: Escape closes the picture, not what is under it. */
  function onkey(e: KeyboardEvent) {
    if (big === undefined) return;
    if (e.key === "Escape") big = undefined;
    else if (STEPS[e.key]) big = (big + STEPS[e.key] + pictures.length) % pictures.length;
    else return;
    e.preventDefault();
    e.stopPropagation();
  }
</script>

<svelte:window onkeydowncapture={onkey} />

<ul>
  {#each pictures as g, i (g.url)}
    <li>
      <button onclick={() => (big = i)}>
        <img src={providerImg(provider, g.thumbnailUrl ?? g.url)} alt={g.title ?? ""} loading="lazy" />
        {#if g.title}<span class="truncate">{g.title}</span>{/if}
      </button>
    </li>
  {/each}
</ul>

{#if big !== undefined}
  <button class="over" use:toBody onclick={() => (big = undefined)} aria-label={t("common.close")}>
    <img src={providerImg(provider, pictures[big].url)} alt={pictures[big].title ?? ""} />
  </button>
{/if}

<style>
  ul {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(18rem, 1fr));
    gap: var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li button {
    display: grid;
    gap: 0.35rem;
    width: 100%;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-text-muted);
    font: inherit;
    font-size: 0.9rem;
    text-align: left;
    cursor: zoom-in;
  }
  li img {
    width: 100%;
    aspect-ratio: 16 / 9;
    object-fit: cover;
    border-radius: var(--r-lg);
    background: var(--c-surface-3);
  }
  li button:hover {
    color: var(--c-text);
  }
  .over {
    position: fixed;
    inset: 0;
    z-index: 120;
    display: grid;
    place-items: center;
    padding: 3rem;
    border: 0;
    background: rgb(0 0 0 / 0.86);
    cursor: zoom-out;
  }
  .over img {
    min-width: 0;
    max-width: 100%;
    min-height: 0;
    max-height: calc(100vh - 6rem);
    border-radius: var(--r-md);
  }
</style>
