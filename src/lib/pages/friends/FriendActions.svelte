<script lang="ts">
  // What can be done with the chosen person: one big button for what comes next with them, and the
  // rest under "…".
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { people } from "../../stores/people.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import * as local from "./local";
  import type { Person } from "./people";
  import * as ties from "./ties";

  let { person: p }: { person: Person } = $props();

  const f = $derived(p.local);
  const inst = $derived(f ? local.instanceFor(f) : null);
  /** Without the chat everyone on the list may send an address; with it, friends. */
  const mayHost = $derived(!people.chatOn || p.chat === "friend");
  let more = $state<HTMLDetailsElement>();

  async function address(fromClipboard: boolean) {
    const set = await local.setAddress(f ?? local.entry(p.name, p.uuid), fromClipboard);
    if (set) void people.ping(set);
  }
  /** The menu closes on a click anywhere but its own button, and after choosing something. */
  function close(e: MouseEvent) {
    const target = e.target as Element | null;
    const inside = !!more?.contains(target);
    if (more && !(inside && target?.closest("summary, select"))) more.open = false;
  }
</script>

<svelte:window onclick={close} />

{#snippet item(icon: string, text: string, run: () => unknown, danger = false)}
  <button class="btn sm ghost" class:danger onclick={run}><Icon name={icon} size={15} />{text}</button>
{/snippet}

<div class="actions">
  {#if p.chat === "incoming"}
    <button class="btn primary xl" onclick={() => ties.accept(p)}
      ><Icon name="check" size={18} />{t("chat.accept")}</button
    >
    <button class="btn beside" onclick={() => ties.decline(p)}>{t("chat.decline")}</button>
  {:else if p.chat === "outgoing"}
    <button class="btn beside" onclick={() => ties.decline(p)}>{t("chat.cancelInvite")}</button>
  {:else if p.chat === "blocked"}
    <button class="btn beside" onclick={() => ties.unblock(p)}>{t("chat.unblock")}</button>
  {:else if f?.address}
    <button
      class="btn primary xl"
      disabled={!local.canJoin(f)}
      title={f.address}
      onclick={() => local.join(f)}><Icon name="play" size={18} />{t("friends.join")}</button
    >
  {:else if mayHost}
    <button class="btn beside" title={t("friends.pasteHint")} onclick={() => address(true)}
      ><Icon name="link" size={16} />{t("friends.paste")}</button
    >
  {:else if p.uuid}
    <button class="btn primary xl" onclick={() => local.inviteByName(p.name)}
      ><Icon name="plus" size={18} />{t("chat.invite")}</button
    >
  {/if}

  <details class="more" bind:this={more}>
    <summary class="icon-btn" title={t("common.more")} aria-label={t("common.more")}
      ><Icon name="more" size={18} /></summary
    >
    <div class="menu">
      {#if f?.address}{@render item("link", t("friends.paste"), () => address(true))}{/if}
      {@render item("pencil", t("friends.editAddress"), () => address(false))}
      {#if f?.address}
        {@render item("x", t("friends.clearAddress"), () => local.update(f, { address: null }))}
        {#if app.instances.length > 1}
          <select
            class="input sm"
            aria-label={t("friends.instance")}
            title={t("friends.instance")}
            value={inst?.id ?? ""}
            onchange={(e) => local.update(f, { instanceId: e.currentTarget.value })}
          >
            {#each app.instances as i (i.id)}<option value={i.id}>{i.name}</option>{/each}
          </select>
        {/if}
      {/if}
      {#if f?.uuid}{@render item("refresh", t("friends.refreshSkin"), () => local.refreshSkin(f))}{/if}
      {#if p.chat === "friend"}
        <hr class="divider" />
        {@render item("flag", t("chat.report"), () => ties.report(p))}
        {@render item("block", t("chat.block"), () => ties.block(p))}
        {@render item("x", t("chat.remove"), () => ties.endFriendship(p), true)}
      {:else if f && p.chat !== "outgoing"}
        <hr class="divider" />
        {@render item("trash", t("friends.removeLocal"), () => local.remove(f), true)}
        <span class="tiny faint">{t("friends.added", { when: formatRelative(f.added) })}</span>
      {/if}
    </div>
  </details>
</div>

<style>
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .btn.xl {
    min-width: 9rem;
  }
  .more {
    position: relative;
  }
  summary {
    list-style: none;
    cursor: pointer;
  }
  summary::-webkit-details-marker {
    display: none;
  }
  .menu {
    position: absolute;
    left: 0;
    /* Upwards: the buttons stand at the stage's lower edge. */
    bottom: calc(100% + 4px);
    z-index: 5;
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 14rem;
    padding: var(--sp-1);
    /* A solid panel: the players underneath must not show through. */
    background: var(--c-surface-2);
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    box-shadow: var(--shadow-md);
  }
  .menu .btn {
    justify-content: flex-start;
  }
  .menu .divider {
    width: 100%;
    margin: 2px 0;
  }
  .menu .faint {
    padding: 4px 8px 2px;
  }
</style>
