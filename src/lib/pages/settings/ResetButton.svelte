<script lang="ts">
  // A small "put the default back", shown only while a setting differs from it.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";

  let { isDefault, onreset }: { isDefault: boolean; onreset: () => void } = $props();
</script>

{#if !isDefault}
  <button
    type="button"
    class="reset"
    title={t("settings.resetDefault")}
    aria-label={t("settings.resetDefault")}
    onclick={onreset}><Icon name="undo" size={14} /></button
  >
{/if}

<style>
  .reset {
    flex: none;
    display: inline-grid;
    place-items: center;
    width: 1.6rem;
    height: 1.6rem;
    border: 0;
    border-radius: 6px;
    background: none;
    color: var(--c-text-faint);
    cursor: pointer;
  }
  .reset:hover {
    color: var(--c-text);
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
  }
</style>
