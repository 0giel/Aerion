<script lang="ts">
  // How two players get into one world, in three steps.
  import { t } from "../../i18n/index.svelte";

  let {
    open = false,
    popup = false,
  }: { open?: boolean; /** The steps open over the page. */ popup?: boolean } = $props();
  let box = $state<HTMLDetailsElement>();
  /** Steps lying over the page close on a click beside them. */
  function close(e: MouseEvent) {
    if (popup && box && !box.contains(e.target as Node)) box.open = false;
  }
</script>

<svelte:window onclick={close} />

<details bind:this={box} {open} class:popup>
  <summary>{t("friends.howTitle")}</summary>
  <ol class="small muted">
    <li>{t("friends.how1")}</li>
    <li>{t("friends.how2")}</li>
    <li>{t("friends.how3")}</li>
  </ol>
</details>

<style>
  summary {
    font-size: 0.88rem;
    font-weight: 600;
    color: var(--c-text-muted);
    cursor: pointer;
  }
  ol {
    display: grid;
    gap: 0.3rem;
    margin: var(--sp-2) 0 0;
    padding-left: 1.2rem;
  }
  .popup {
    position: relative;
  }
  .popup ol {
    position: absolute;
    right: 0;
    z-index: 5;
    width: 24rem;
    max-width: 80vw;
    padding: var(--sp-3) var(--sp-3) var(--sp-3) 2rem;
    background: var(--c-surface-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    box-shadow: var(--shadow-md);
  }
</style>
