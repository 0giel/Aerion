<script lang="ts">
  // Something to know about the instance's mods, with one thing to do about it.
  import Icon from "../../components/Icon.svelte";

  let {
    icon,
    title,
    text,
    action,
    actionIcon,
    busy = false,
    onaction,
  }: {
    icon: string;
    title: string;
    text: string;
    action: string;
    actionIcon?: string;
    busy?: boolean;
    onaction: () => unknown;
  } = $props();
</script>

<div class="notice card row" aria-live="polite">
  <span class="sign"><Icon name={icon} size={18} /></span>
  <div class="col grow words">
    <strong class="small">{title}</strong>
    <span class="tiny muted">{text}</span>
  </div>
  <button class="btn sm" disabled={busy} onclick={onaction}
    >{#if busy}<span class="spinner sm"></span>{:else if actionIcon}<Icon
        name={actionIcon}
        size={15}
      />{/if}{action}</button
  >
</div>

<style>
  .notice {
    align-items: center;
    gap: var(--sp-3);
    padding: var(--sp-2) var(--sp-3);
  }
  .words {
    min-width: 0;
  }
  .sign {
    display: grid;
    place-items: center;
    width: 2.1rem;
    height: 2.1rem;
    flex: none;
    border-radius: var(--r-sm);
    background: var(--c-accent-soft);
    color: var(--c-accent);
  }
</style>
