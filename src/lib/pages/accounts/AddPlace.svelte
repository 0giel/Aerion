<script lang="ts">
  // The place for one more account, at the end of the row: Microsoft in the browser or with a code,
  // and an offline one. While somebody signs in, it shows how that goes.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import Icon from "../../components/Icon.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { signing } from "./signing.svelte";

  let { first }: { first: boolean } = $props();

  const [SHORTEST, LONGEST] = [3, 16];
  let name = $state("");
  const view = $derived(app.accounts);
  const code = $derived(signing.code);

  async function addOffline(e: SubmitEvent) {
    e.preventDefault();
    try {
      await commands.addOfflineAccount(name.trim());
      name = "";
      await app.refreshAccounts();
    } catch (error) {
      toasts.error(errorMessage(error));
    }
  }

  async function copyCode() {
    await navigator.clipboard.writeText(code?.userCode ?? "");
    toasts.success(t("common.copied"));
  }
</script>

<section class="add" class:first class:busy={signing.waiting || code}>
  {#if code}
    <h2>{t("accounts.codeTitle")}</h2>
    <p>{t("accounts.codeText", { url: code.verificationUri })}</p>
    <div class="row code">
      <span class="mono selectable">{code.userCode}</span>
      <button class="icon-btn" aria-label={t("common.copy")} title={t("common.copy")} onclick={copyCode}
        ><Icon name="copy" /></button
      >
    </div>
    <button class="btn primary" onclick={() => openUrl(code.verificationUri)}
      ><Icon name="external" size={16} />{t("accounts.codeOpen")}</button
    >
    <p class="row"><span class="spinner"></span>{t("accounts.codeWaiting")}</p>
    <button class="btn ghost" onclick={signing.cancel}>{t("common.cancel")}</button>
  {:else if signing.waiting}
    <span class="spinner big"></span>
    <h2>{t("accounts.signingIn")}</h2>
    <p>{t("accounts.signInHint")}</p>
    <button class="btn" onclick={signing.cancel}>{t("common.cancel")}</button>
  {:else}
    <span class="plus"><Icon name="plus" size={52} /></span>
    <h2>{t(first ? "accounts.empty" : "accounts.add")}</h2>
    <button
      class="btn"
      class:primary={first}
      class:lg={first}
      disabled={!view?.clientIdConfigured}
      title={t("accounts.signInHint")}
      onclick={signing.inBrowser}><Icon name="user" size={17} />{t("accounts.signIn")}</button
    >
    <button class="btn ghost" disabled={!view?.clientIdConfigured} onclick={signing.withCode}
      ><Icon name="key" size={16} />{t("accounts.useCode")}</button
    >
    <hr />
    {#if view?.offlineAllowed}
      <form onsubmit={addOffline}>
        <label for="offline-name">{t("accounts.offline")}</label>
        <div class="row">
          <input
            id="offline-name"
            class="input"
            bind:value={name}
            placeholder={t("accounts.offlineName")}
            maxlength={LONGEST}
          />
          <button
            class="icon-btn"
            aria-label={t("accounts.offlineAdd")}
            title={t("accounts.offlineAdd")}
            disabled={name.trim().length < SHORTEST}><Icon name="plus" size={18} /></button
          >
        </div>
        <p>{t("accounts.offlineHint")}</p>
        {#if app.info?.devOffline}<p class="dev">{t("accounts.devOffline")}</p>{/if}
      </form>
    {:else}
      <p><Icon name="shield" size={15} /> {t("accounts.offlineLocked")}</p>
    {/if}
  {/if}
</section>

<style>
  .add {
    display: flex;
    flex: none;
    flex-direction: column;
    align-items: center;
    /* "safe": what doesn't fit is scrolled to, not cut off at the top. */
    justify-content: safe center;
    gap: var(--sp-3);
    width: clamp(15.5rem, 19%, 24rem);
    padding: var(--sp-4);
    border: 2px dashed var(--c-border);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 72%, transparent);
    text-align: center;
    overflow-y: auto;
  }
  .add.busy {
    width: clamp(20rem, 26%, 30rem);
    border-color: var(--c-accent);
  }
  .add.first {
    flex: 1;
  }
  /* What is too tall for the place starts at its top instead of being cut there. */
  .add > :first-child {
    margin-top: auto;
  }
  .add > :last-child {
    margin-bottom: auto;
  }
  h2 {
    margin: 0;
    font-size: 1.35rem;
    font-weight: 750;
  }
  p {
    margin: 0;
    max-width: 24rem;
    color: var(--c-text-muted);
    font-size: 0.88rem;
  }
  .plus {
    color: var(--c-text-muted);
  }
  .add > .btn {
    max-width: 100%;
    padding-inline: var(--sp-3);
    height: auto;
    padding-block: var(--sp-2);
    line-height: 1.2;
    white-space: normal;
  }
  hr {
    flex: none;
    width: 100%;
    max-width: 22rem;
    margin: var(--sp-1) 0;
    border: 0;
    border-top: 1px solid var(--c-border);
  }
  form {
    display: grid;
    gap: var(--sp-2);
    width: 100%;
    max-width: 22rem;
  }
  label {
    font-weight: 650;
  }
  .input {
    flex: 1;
    min-width: 0;
  }
  .dev {
    color: var(--c-warning);
  }
  .code {
    padding: 0.3rem 0.4rem 0.3rem 1rem;
    border-radius: var(--r-md);
    background: var(--c-surface-3);
  }
  .code .mono {
    font-size: 1.6rem;
    font-weight: 700;
    letter-spacing: 0.12em;
  }
  .spinner {
    flex: none;
    width: 16px;
    height: 16px;
    border: 2px solid var(--c-accent-soft);
    border-top-color: var(--c-accent);
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
  }
  .spinner.big {
    width: 44px;
    height: 44px;
    border-width: 4px;
  }
</style>
