<script lang="ts">
  // What waits for the player: mod updates, messages and invitations. Nothing waiting, nothing shown.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { t } from "../../i18n/index.svelte";

  const sum = (counts: (number | undefined)[]) => counts.reduce<number>((n, c) => n + (c ?? 0), 0);
  const updates = $derived(sum(app.instances.map((i) => app.contentUpdates[i.id])));
  const unread = $derived(Object.entries(chat.unread).filter(([, n]) => n));
  const invites = $derived(chat.state?.lists.incoming ?? []);
</script>

{#if updates || unread.length || invites.length}
  <div class="news">
    {#if updates}
      <button onclick={() => (ui.updateAllOpen = true)}
        ><span class="mark"><Icon name="arrowUp" size={14} /></span>{t("instances.modUpdates", {
          n: updates,
        })}</button
      >
    {/if}
    {#if unread.length}
      <button onclick={() => (unread.length === 1 ? chat.show(unread[0][0]) : router.go("friends"))}
        ><span class="mark"><Icon name="navFriends" size={14} /></span>{unread.length === 1
          ? t("chat.from", { name: chat.name(unread[0][0]) })
          : t("home.news.messages", { n: sum(unread.map(([, n]) => n)) })}</button
      >
    {/if}
    {#if invites.length}
      <button onclick={() => router.go("friends")}
        ><span class="mark"><Icon name="navFriends" size={14} /></span>{t("home.news.invites", {
          n: invites.length,
        })}</button
      >
    {/if}
  </div>
{/if}

<style>
  .news {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  button {
    display: flex;
    align-items: center;
    gap: 0.45rem;
    padding: 0.3rem 0.75rem 0.3rem 0.35rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 82%, transparent);
    color: var(--c-text);
    font-size: 0.84rem;
    font-weight: 500;
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  button:hover {
    background: var(--c-surface);
  }
  .mark {
    display: grid;
    place-items: center;
    width: 1.5rem;
    height: 1.5rem;
    border-radius: var(--r-sm);
    background: var(--c-accent-soft);
    color: var(--c-accent);
  }
</style>
