<script lang="ts">
  // Shows a page loaded on demand. When it can't be loaded or drawn, a message says so and
  // offers another try, instead of an empty window.
  import { onMount, type Component } from "svelte";
  import Icon from "./Icon.svelte";
  import { errorMessage } from "../api";
  import { t } from "../i18n/index.svelte";
  import { note } from "../watchdog";

  type Page = Component<Record<string, never>>;
  let { load }: { load?: () => Promise<{ default: Page }> } = $props();

  let Shown = $state.raw<Page | null>(null);
  let error = $state.raw<unknown>(null);

  function report(e: unknown) {
    console.error("page failed", e);
    note(`page failed: ${errorMessage(e)}`);
  }
  // Not an {#await} block: a page that breaks while it is drawn from one never reaches the
  // boundary below, and the window stays empty.
  async function open() {
    error = null;
    try {
      Shown = (await load?.())?.default ?? null;
    } catch (e) {
      report(e);
      error = e;
    }
  }
  onMount(() => void open());
</script>

{#snippet message(e: unknown, retry: () => void)}
  <div class="page">
    <div class="empty" role="alert">
      <Icon name="alert" size={32} />
      <h3>{t("app.pageFailed")}</h3>
      <p class="small muted">{errorMessage(e)}</p>
      <div class="row gap-2">
        <button class="btn primary" onclick={retry}>{t("common.retry")}</button>
        <button class="btn ghost" onclick={() => location.reload()}>{t("app.reload")}</button>
      </div>
    </div>
  </div>
{/snippet}

<svelte:boundary onerror={report}>
  {#if error}
    {@render message(error, open)}
  {:else if Shown}
    <Shown />
  {/if}
  {#snippet failed(e, reset)}
    {@render message(e, reset)}
  {/snippet}
</svelte:boundary>
