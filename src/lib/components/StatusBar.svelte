<script lang="ts">
  // A small strip over the page, only when something stands between the player and the game.
  import Icon from "./Icon.svelte";
  import { status } from "../stores/status.svelte";
  import { router } from "../stores/router.svelte";
  import { app } from "../stores/app.svelte";
  import { t } from "../i18n/index.svelte";
  import { leave } from "../motion";

  $effect(() => status.start());
  // A new or changed account is checked at once (signing in again clears the strip).
  $effect(() => {
    void app.selectedAccount?.id;
    void app.selectedAccount?.needsRelogin;
    void status.check();
  });

  const problem = $derived(status.problem);
  // The data folder in OneDrive & co.: said once, until closed (per folder).
  const SYNCED_KEY = "aerion.syncedDismissed";
  let syncedClosed = $state(localStorage.getItem(SYNCED_KEY) ?? "");
  const synced = $derived(app.info?.syncedBy && syncedClosed !== app.info.dataDir ? app.info.syncedBy : null);
  function closeSynced() {
    syncedClosed = app.info?.dataDir ?? "";
    localStorage.setItem(SYNCED_KEY, syncedClosed);
  }
  let checking = $state(false);

  async function retry() {
    checking = true;
    await status.check();
    checking = false;
  }
</script>

{#if problem && status.dismissed !== problem}
  <div
    class="status opens"
    role="status"
    out:leave={{ y: -4 }}
    class:bad={problem === "relogin" || problem === "offline"}
  >
    <Icon name={problem === "offline" ? "globe" : problem === "relogin" ? "user" : "alert"} size={15} />
    <span>{t(`status.${problem}`)}</span>
    {#if problem === "relogin"}
      <button class="btn sm primary" onclick={() => router.go("accounts")}>{t("accounts.signIn")}</button>
    {:else}
      <button class="btn sm ghost" disabled={checking} onclick={retry}
        >{#if checking}<span class="spinner"></span>{:else}<Icon name="refresh" size={14} />{/if}{t(
          "status.retry",
        )}</button
      >
    {/if}
    <button class="icon-btn sm" aria-label={t("common.close")} onclick={() => (status.dismissed = problem)}
      ><Icon name="x" size={14} /></button
    >
  </div>
{:else if synced && router.page !== "settings"}
  <div class="status opens" role="status" out:leave={{ y: -4 }}>
    <Icon name="alert" size={15} />
    <span>{t("status.synced", { service: synced })}</span>
    <button class="btn sm primary" onclick={() => router.go("settings", { section: "data" })}
      >{t("status.syncedMove")}</button
    >
    <button class="icon-btn sm" aria-label={t("common.close")} onclick={closeSynced}
      ><Icon name="x" size={14} /></button
    >
  </div>
{/if}

<style>
  .status {
    position: absolute;
    top: var(--sp-2);
    left: 50%;
    transform: translateX(-50%);
    z-index: 300;
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    max-width: calc(100% - 2 * var(--sp-4));
    padding: 0.3rem 0.4rem 0.3rem 0.8rem;
    border-radius: 999px;
    font-size: 0.85rem;
    background: color-mix(in srgb, var(--c-warning) 16%, var(--c-surface));
    border: 1px solid color-mix(in srgb, var(--c-warning) 45%, transparent);
    box-shadow: var(--shadow-md, 0 6px 20px rgb(0 0 0 / 0.35));
  }
  .status.bad {
    background: color-mix(in srgb, var(--c-danger) 16%, var(--c-surface));
    border-color: color-mix(in srgb, var(--c-danger) 45%, transparent);
  }
  .status > :global(.icon) {
    color: var(--c-warning);
    flex: none;
  }
  .status.bad > :global(.icon) {
    color: var(--c-danger);
  }
  span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
</style>
