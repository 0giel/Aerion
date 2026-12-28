<script lang="ts">
  // A colour: one of those with a name (from the theme, none…), or the player's own.
  import { t } from "../../i18n/index.svelte";
  import Line from "./Line.svelte";

  let {
    label,
    value,
    named,
    first = "#ffffff",
    onchange,
  }: {
    label: string;
    value: string;
    named: { value: string; name: string }[];
    /** The own colour to begin with. */
    first?: string;
    onchange: (value: string) => void;
  } = $props();
  const own = $derived(value.startsWith("#") && !named.some((n) => n.value === value));
</script>

<Line {label}>
  <div class="segmented wrap" role="group" aria-label={label}>
    {#each named as n (n.value)}
      <button aria-pressed={value === n.value} onclick={() => onchange(n.value)}>{n.name}</button>
    {/each}
    <button aria-pressed={own} onclick={() => !own && onchange(first)}>{t("hudEditor.style.custom")}</button>
  </div>
  {#if own}
    <input type="color" aria-label={label} {value} oninput={(e) => onchange(e.currentTarget.value)} />
  {/if}
</Line>

<style>
  input {
    width: 2.4rem;
    height: 1.9rem;
    padding: 0;
    border: 1px solid var(--c-border);
    border-radius: var(--r-sm);
    background: none;
    cursor: pointer;
  }
</style>
