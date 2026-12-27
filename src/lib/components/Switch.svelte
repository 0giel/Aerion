<script lang="ts">
  import ResetButton from "../pages/settings/ResetButton.svelte";
  import Toggle from "./Toggle.svelte";

  let {
    checked = $bindable(false),
    label,
    hint,
    disabled = false,
    onchange,
    isDefault = true,
    onreset,
  }: {
    checked?: boolean;
    label: string;
    hint?: string;
    disabled?: boolean;
    onchange?: (v: boolean) => void;
    /** With `onreset`: a "put the default back" shows while the value isn't the default. */
    isDefault?: boolean;
    onreset?: () => void;
  } = $props();
  const id = `sw-${Math.random().toString(36).slice(2, 9)}`;
</script>

<div class="switch-row" class:disabled>
  <div class="text">
    <label for={id}>{label}</label>
    {#if hint}<span class="hint">{hint}</span>{/if}
  </div>
  {#if onreset}<span class="grow"></span><ResetButton {isDefault} {onreset} />{/if}
  <Toggle {id} {label} bind:checked {disabled} {onchange} />
</div>

<style>
  .switch-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 1rem;
    padding: 0.35rem 0;
  }
  .grow {
    flex: 1;
  }
  .switch-row.disabled {
    opacity: 0.5;
  }
  .text {
    display: flex;
    flex-direction: column;
    gap: 0.1rem;
  }
  label {
    cursor: pointer;
  }
</style>
