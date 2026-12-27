<script lang="ts">
  // The on/off knob by itself. `Switch` puts a name beside it, `SetSwitch` a whole row of Settings.
  let {
    id,
    label,
    checked = $bindable(false),
    disabled = false,
    onchange,
  }: {
    id?: string;
    label: string;
    checked?: boolean;
    disabled?: boolean;
    onchange?: (v: boolean) => void;
  } = $props();
</script>

<button
  {id}
  type="button"
  role="switch"
  aria-checked={checked}
  aria-label={label}
  {disabled}
  class="switch"
  onclick={() => {
    checked = !checked;
    onchange?.(checked);
  }}
>
  <span class="knob"></span>
</button>

<style>
  .switch {
    flex: none;
    position: relative;
    width: 2.6rem;
    height: 1.5rem;
    border-radius: 99px;
    border: 1px solid var(--c-border);
    background: var(--c-surface-3);
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  .switch[aria-checked="true"] {
    background: var(--c-accent);
  }
  :global([data-spring="on"]) .knob {
    transition: left var(--dur-slow) var(--spring);
  }
  :global([data-spring="on"]) .switch:active .knob {
    transform: scaleX(1.25);
  }
  .knob {
    position: absolute;
    top: 50%;
    left: 0.18rem;
    width: 1.1rem;
    height: 1.1rem;
    border-radius: 50%;
    background: #fff;
    transform: translateY(-50%);
    transition: left var(--dur) var(--ease);
    box-shadow: 0 1px 3px rgb(0 0 0 / 0.3);
  }
  .switch[aria-checked="true"] .knob {
    left: calc(100% - 1.28rem);
  }
</style>
