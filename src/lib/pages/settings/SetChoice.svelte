<script lang="ts">
  // A setting with a few values, all in sight: `SetRow` with a row of buttons.
  import type { ComponentProps } from "svelte";
  import SetRow from "./SetRow.svelte";

  let {
    items,
    value,
    onpick,
    ...row
  }: {
    /** Value and name of each. */
    items: string[][];
    value: string;
    onpick: (v: string) => void;
  } & Omit<ComponentProps<typeof SetRow>, "children" | "controlId"> = $props();
</script>

<SetRow {...row}>
  <div class="segmented wrap" role="group" aria-label={row.label}>
    {#each items as [v, name] (v)}
      <button type="button" aria-pressed={value === v} onclick={() => onpick(v)}>{name}</button>
    {/each}
  </div>
</SetRow>
