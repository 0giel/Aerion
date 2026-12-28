<script lang="ts">
  // One of a few choices, all in sight.
  import Line from "./Line.svelte";

  let {
    label,
    value,
    choices,
    onchange,
  }: {
    label: string;
    value: string;
    choices: { value: string; name: string }[];
    onchange: (value: string) => void;
  } = $props();
</script>

<Line {label}>
  <div class="segmented wrap" role="group" aria-label={label}>
    {#each choices as c (c.value)}
      <button aria-pressed={value === c.value} onclick={() => onchange(c.value)}>{c.name}</button>
    {/each}
  </div>
</Line>
