<script lang="ts">
  import Toggle from "../../components/Toggle.svelte";
  import Line from "./Line.svelte";

  let {
    label,
    hint,
    value,
    onchange,
  }: { label: string; hint?: string; value: boolean; onchange: (on: boolean) => void } = $props();
</script>

<Line {label} {hint}><Toggle {label} checked={value} {onchange} /></Line>
