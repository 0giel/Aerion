<script lang="ts">
  import Icon from "./Icon.svelte";
  import { leave } from "../motion";
  // A drop-down where several values can be ticked (stored as "a,b"); the first row (`none`)
  // clears them. Used for the HUD modules' "show only" and "hide when" situations.
  let {
    label,
    none,
    values,
    value,
    labelOf,
    onchange,
  }: {
    label: string;
    none: string;
    values: readonly string[];
    value: string;
    labelOf: (v: string) => string;
    onchange: (value: string) => void;
  } = $props();

  let open = $state(false);
  let root: HTMLDivElement | undefined = $state();

  const picked = $derived(
    value
      .split(",")
      .map((v) => v.trim())
      .filter((v) => v && v !== "always" && v !== "never"),
  );
  const summary = $derived(
    picked.length === 0
      ? labelOf(none)
      : labelOf(picked[0]) + (picked.length > 1 ? ` +${picked.length - 1}` : ""),
  );

  function toggle(v: string) {
    let next: string[];
    if (v === none) next = [];
    else if (picked.includes(v)) next = picked.filter((p) => p !== v);
    else next = [...picked, v];
    onchange(next.length ? next.join(",") : none);
  }

  function outside(e: MouseEvent) {
    if (open && root && !root.contains(e.target as Node)) open = false;
  }
</script>

<svelte:window
  onclick={outside}
  onkeydown={(e) => {
    if (open && e.key === "Escape") open = false;
  }}
/>

<div class="field multi" bind:this={root}>
  <span class="label">{label}</span>
  <button
    type="button"
    class="select trigger"
    aria-haspopup="true"
    aria-expanded={open}
    onclick={() => (open = !open)}>{summary}</button
  >
  {#if open}
    <div class="list opens" role="menu" aria-label={label} out:leave>
      {#each [none, ...values] as v (v)}
        {@const on = v === none ? picked.length === 0 : picked.includes(v)}
        <button type="button" role="menuitemcheckbox" aria-checked={on} class="row" onclick={() => toggle(v)}>
          <span class="box" class:on
            >{#if on}<Icon name="check" size={11} stroke={3} />{/if}</span
          >{labelOf(v)}
        </button>
      {/each}
    </div>
  {/if}
</div>

<style>
  .multi {
    position: relative;
  }
  .trigger {
    text-align: left;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .list {
    position: absolute;
    z-index: 20;
    top: 100%;
    left: 0;
    right: 0;
    margin-top: 0.25rem;
    max-height: 16rem;
    overflow-y: auto;
    padding: 0.25rem;
    border-radius: var(--r-md);
    border: 1px solid var(--c-border);
    background: var(--c-surface);
    box-shadow: var(--shadow-lg);
  }
  .row {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    width: 100%;
    padding: 0.3rem 0.45rem;
    border: none;
    border-radius: var(--r-sm);
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .row:hover {
    background: var(--c-surface-3);
  }
  .box {
    flex: none;
    display: grid;
    place-items: center;
    width: 0.95rem;
    height: 0.95rem;
    border-radius: calc(var(--r-sm) / 2);
    border: 1px solid var(--c-border);
    background: var(--c-surface-3);
  }
  .box.on {
    border-color: var(--c-accent);
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
</style>
