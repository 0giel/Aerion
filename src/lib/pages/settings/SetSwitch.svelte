<script lang="ts">
  // A setting that is on or off: `SetRow` with a knob. Spread `dflt("key")` for the reset button.
  import Toggle from "../../components/Toggle.svelte";
  import SetRow from "./SetRow.svelte";

  let {
    icon,
    label,
    hint,
    checked,
    disabled = false,
    isDefault = true,
    onreset,
    onchange,
  }: {
    icon: string;
    label: string;
    hint?: string;
    checked: boolean;
    disabled?: boolean;
    isDefault?: boolean;
    onreset?: () => void;
    onchange: (v: boolean) => void;
  } = $props();
  const id = $props.id();
</script>

<SetRow
  {icon}
  {label}
  {hint}
  controlId="set-{id}"
  dim={disabled}
  reset={onreset ? { isDefault, onreset } : undefined}
>
  <Toggle id="set-{id}" {label} {checked} {disabled} {onchange} />
</SetRow>
