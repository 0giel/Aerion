<script lang="ts">
  // What can be done with the chosen person: one big button for what comes next with them, and the
  // rest under "…".
  import Icon from "../../components/Icon.svelte";
  import MoreMenu from "../../components/MoreMenu.svelte";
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

  async function address(fromClipboard: boolean) {
    const set = await local.setAddress(f ?? local.entry(p.name, p.uuid), fromClipboard);
    if (set) void people.ping(set);
  }
</script>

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

  <MoreMenu>
    {#snippet children(item)}
      {#if f?.address}
        {@render item({ icon: "link", text: t("friends.paste"), run: () => address(true) })}
      {/if}
      {@render item({ icon: "pencil", text: t("friends.editAddress"), run: () => address(false) })}
      {#if f?.address}
        {@render item({
          icon: "x",
          text: t("friends.clearAddress"),
          run: () => local.update(f, { address: null }),
        })}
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
      {#if f?.uuid}
        {@render item({ icon: "refresh", text: t("friends.refreshSkin"), run: () => local.refreshSkin(f) })}
      {/if}
      {#if p.chat === "friend"}
        <hr class="divider" />
        {@render item({ icon: "flag", text: t("chat.report"), run: () => ties.report(p) })}
        {@render item({ icon: "block", text: t("chat.block"), run: () => ties.block(p) })}
        {@render item({ icon: "x", text: t("chat.remove"), run: () => ties.endFriendship(p), danger: true })}
      {:else if f && p.chat !== "outgoing"}
        <hr class="divider" />
        {@render item({
          icon: "trash",
          text: t("friends.removeLocal"),
          run: () => local.remove(f),
          danger: true,
        })}
        <span class="tiny faint">{t("friends.added", { when: formatRelative(f.added) })}</span>
      {/if}
    {/snippet}
  </MoreMenu>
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
  /* It stands on the player's legs, which are dark in a light theme too. */
  .actions :global(.more > .icon-btn) {
    background: color-mix(in srgb, var(--c-surface) 82%, transparent);
  }
</style>
