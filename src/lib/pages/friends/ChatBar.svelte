<script lang="ts">
  // The chat's switch on the Friends page: what turning it on means, then its state once on.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let busy = $state(false);
  const s = $derived(chat.state);
  const blocked = $derived(s?.enabled ? s.lists.blocked : []);

  async function setEnabled(on: boolean) {
    busy = true;
    try {
      await app.saveSettings({ chat: on });
      await chat.refresh();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
  const hidden = $derived(app.settings?.chatHidden ?? false);
  const hide = (on: boolean) =>
    app.saveSettings({ chatHidden: on }).catch((e) => toasts.error(errorMessage(e)));
  const unblock = (uuid: string) =>
    commands.chatBlock(uuid, false).catch((e) => toasts.error(errorMessage(e)));
</script>

{#if !s?.enabled}
  <section class="card offer">
    <span class="tile"><Icon name="chat" size={20} /></span>
    <div class="what">
      <h3>{t("chat.title")}</h3>
      <p class="small muted">{t("chat.intro")}</p>
      {#if s && !s.possible}
        <p class="small muted">{t("chat.needsMicrosoft")}</p>
      {/if}
      <p class="hint">{t("chat.privacy")}</p>
    </div>
    <button class="btn" disabled={busy || !s?.possible} onclick={() => setEnabled(true)}
      >{t("chat.turnOn")}</button
    >
  </section>
{:else}
  <div class="status row small">
    <span class="light" class:on={s.online}></span>
    <span class="muted">{t(s.online ? "chat.online" : "chat.connecting")}</span>
    {#if blocked.length}
      <details class="blocked muted">
        <summary>{t("chat.blocked", { n: blocked.length })}</summary>
        <div class="list">
          {#each blocked as uuid (uuid)}
            <div class="row">
              <span class="grow truncate">{chat.name(uuid)}</span>
              <button class="btn sm ghost" onclick={() => unblock(uuid)}>{t("chat.unblock")}</button>
            </div>
          {/each}
        </div>
      </details>
    {/if}
    <span class="grow"></span>
    <button
      class="btn sm ghost"
      aria-pressed={!hidden}
      title={t(hidden ? "chat.hiddenHint" : "chat.seenHint")}
      onclick={() => hide(!hidden)}
      ><Icon name={hidden ? "eyeOff" : "eye"} size={15} />{t(hidden ? "chat.hidden" : "chat.seen")}</button
    >
    <button class="btn sm ghost" disabled={busy} onclick={() => setEnabled(false)}>{t("chat.turnOff")}</button
    >
  </div>
{/if}

<style>
  .offer {
    display: flex;
    flex-wrap: wrap;
    align-items: flex-start;
    gap: var(--sp-3);
  }
  .what {
    flex: 1 1 18rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-1);
    min-width: 0;
  }
  .what p {
    margin: 0;
  }
  /* The block on a tile, as in the launcher's empty states. */
  .tile {
    display: grid;
    place-items: center;
    width: 2.4rem;
    height: 2.4rem;
    border-radius: var(--r-md);
    background: var(--c-accent-soft);
    color: var(--c-accent);
    box-shadow: inset 0 -3px 0 rgb(0 0 0 / 0.2);
  }
  .status {
    flex-wrap: wrap;
    min-height: var(--control-h);
  }
  .light {
    width: 8px;
    height: 8px;
    border-radius: var(--r-sm);
    background: var(--c-warning);
  }
  .light.on {
    background: var(--c-success);
  }
  .blocked summary {
    cursor: pointer;
  }
  .blocked {
    position: relative;
  }
  .blocked .list {
    position: absolute;
    right: 0;
    z-index: 5;
    padding: var(--sp-2);
    background: var(--c-surface-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    box-shadow: var(--shadow-md);
    min-width: 14rem;
  }
</style>
