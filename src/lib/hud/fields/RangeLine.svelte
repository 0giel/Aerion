<script lang="ts">
  // A number to drag, or to type in the box beside it.
  import { typeable } from "../../actions/typeable";
  import Line from "./Line.svelte";

  let {
    label,
    value,
    min,
    max,
    step = 1,
    unit = "",
    onchange,
  }: {
    label: string;
    value: number;
    min: number;
    max: number;
    step?: number;
    unit?: string;
    onchange: (value: number) => void;
  } = $props();
</script>

<Line label={unit ? `${label} (${unit})` : label}>
  <div class="range">
    <input
      type="range"
      aria-label={label}
      use:typeable={value}
      {min}
      {max}
      {step}
      {value}
      oninput={(e) => onchange(Number(e.currentTarget.value))}
    />
  </div>
</Line>

<style>
  .range {
    width: 13rem;
    max-width: 100%;
  }
</style>
