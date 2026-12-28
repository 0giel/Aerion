<script lang="ts">
  // The nine places a module can be kept at: corners, edges and the middle of the screen. The chosen one
  // pressed again lets it stand anywhere.
  import { t } from "../i18n/index.svelte";

  let { value, onpick }: { value: string; onpick: (anchor: string) => void } = $props();
  const PLACES = ["tl", "t", "tr", "l", "c", "r", "bl", "b", "br"];
</script>

<div class="grid" role="group" aria-label={t("hudEditor.behavior.anchor")}>
  {#each PLACES as p (p)}
    <button
      aria-pressed={value === p}
      title={t(`hudEditor.behavior.anchors.${p}`)}
      aria-label={t(`hudEditor.behavior.anchors.${p}`)}
      onclick={() => onpick(value === p ? "free" : p)}
    ></button>
  {/each}
</div>

<style>
  .grid {
    display: grid;
    flex: none;
    grid-template-columns: repeat(3, 1.7rem);
    gap: 0.2rem;
    padding: 0.3rem;
    border-radius: var(--r-md);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  button {
    height: 1rem;
    padding: 0;
    border: 0;
    border-radius: 3px;
    background: color-mix(in srgb, var(--c-text) 15%, transparent);
    cursor: pointer;
  }
  button:hover {
    background: color-mix(in srgb, var(--c-text) 32%, transparent);
  }
  button[aria-pressed="true"] {
    background: var(--c-accent);
  }
</style>
