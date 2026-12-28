<script lang="ts">
  // The accounts as players standing side by side: the one that plays is the biggest. At the end of
  // the row is the place for one more, under it what belongs to the accounts on Aerion's server.
  import Icon from "../components/Icon.svelte";
  import AccountPlace from "./accounts/AccountPlace.svelte";
  import AddPlace from "./accounts/AddPlace.svelte";
  import BadgePick from "./accounts/BadgePick.svelte";
  import ClientId from "./accounts/ClientId.svelte";
  import ServerData from "./accounts/ServerData.svelte";
  import { t } from "../i18n/index.svelte";
  import { app } from "../stores/app.svelte";

  const view = $derived(app.accounts);
  const accounts = $derived(view?.accounts ?? []);
</script>

<div class="page accounts-page">
  <h1>{t(accounts.length > 1 ? "accounts.who" : "accounts.title")}</h1>

  {#if app.info && !app.info.keyringAvailable}
    <div class="alert warning">
      <Icon name="key" size={18} />
      <div class="col gap-1 small">
        <span>{t("accounts.keyringMissing")}</span>
        <!-- The system's own words, for whoever helps: tucked away, as players can't use them. -->
        {#if app.info.keyringError}<details class="tiny faint">
            <summary>{t("accounts.keyringDetails")}</summary>
            <code>{app.info.keyringError}</code>
          </details>{/if}
      </div>
    </div>
  {/if}
  {#if view && !view.clientIdConfigured}<ClientId />{/if}

  <div class="board">
    {#if accounts.length}
      <ul>
        {#each accounts as a (a.id)}
          <AccountPlace account={a} active={view?.selected === a.id} />
        {/each}
      </ul>
    {/if}
    <AddPlace first={!accounts.length} />
  </div>

  <footer>
    {#if app.settings?.aerionServer}{#key accounts.length}<BadgePick />{/key}{/if}
    {#key view?.selected}<ServerData />{/key}
  </footer>
</div>

<style>
  .accounts-page {
    --page-w: 140rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  code {
    display: block;
    margin-top: 0.25rem;
    word-break: break-word;
    user-select: text;
  }
  .alert {
    flex: none;
  }
  .board {
    display: flex;
    flex: 1;
    gap: var(--sp-3);
    /* A lower window scrolls instead of squeezing it. */
    min-height: 27rem;
  }
  ul {
    display: flex;
    flex: 1;
    gap: var(--sp-3);
    min-width: 0;
    margin: 0;
    padding: 0;
    list-style: none;
    overflow: auto hidden;
  }
  footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--sp-3);
    padding: var(--sp-3) var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  /* Neither a badge nor data on the server. */
  footer:not(:has(*)) {
    display: none;
  }
</style>
