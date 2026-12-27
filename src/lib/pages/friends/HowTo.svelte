<script lang="ts">
  // How two players get into one world, in three steps.
  import { t } from "../../i18n/index.svelte";

  let { open = false }: { open?: boolean } = $props();
</script>

<details {open}>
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
</style>
