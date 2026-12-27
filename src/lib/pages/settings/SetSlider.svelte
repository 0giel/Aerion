<script lang="ts">
  // A setting on a scale: `SetRow` with a slider and its value beside it.
  import type { ComponentProps } from "svelte";
  import SetRow from "./SetRow.svelte";

  let {
    value = $bindable(),
    min,
    max,
    step = 1,
    show = String,
    onslide,
    ...row
  }: {
    value: number;
    min: number;
    max: number;
    step?: number;
    /** The value in words, e.g. "10 px". */
    show?: (v: number) => string;
    /** Instead of just setting `value`. */
    onslide?: (v: number) => void;
  } & Omit<ComponentProps<typeof SetRow>, "children" | "below" | "controlId"> = $props();
  const id = $props.id();
</script>

<SetRow {...row} controlId="set-{id}">
  <input
    id="set-{id}"
    type="range"
    {min}
    {max}
    {step}
    {value}
    oninput={(e) => {
      const v = e.currentTarget.valueAsNumber;
      if (onslide) onslide(v);
      else value = v;
    }}
  />
  <strong>{show(value)}</strong>
</SetRow>

<style>
  input {
    width: 9rem;
  }
  strong {
    min-width: 3.2rem;
    font-size: 0.9rem;
    font-variant-numeric: tabular-nums;
    text-align: right;
  }
</style>
