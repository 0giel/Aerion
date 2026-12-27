<script lang="ts">
  // What waits for the player: mod updates, messages and invitations. Nothing waiting, nothing shown.
  // `beside`: they stand in one row with the page's big Play button.
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { router } from "../../stores/router.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { t } from "../../i18n/index.svelte";

  let { beside = false }: { beside?: boolean } = $props();

  const sum = (counts: (number | undefined)[]) => counts.reduce<number>((n, c) => n + (c ?? 0), 0);
  const updates = $derived(sum(app.instances.map((i) => app.contentUpdates[i.id])));
  const unread = $derived(Object.entries(chat.unread).filter(([, n]) => n));
  const invites = $derived(chat.state?.lists.incoming ?? []);
</script>

{#if updates || unread.length || invites.length}
  <div class="news" class:beside>
    {#if updates}
      <button class="btn solid" class:beside onclick={() => (ui.updateAllOpen = true)}
        ><Icon name="arrowUp" size={16} />{t("instances.modUpdates", {
          n: updates,
        })}</button
      >
    {/if}
    {#if unread.length}
      <button
        class="btn solid"
        class:beside
        onclick={() => (unread.length === 1 ? chat.show(unread[0][0]) : router.go("friends"))}
        ><Icon name="navFriends" size={16} />{unread.length === 1
          ? t("chat.from", { name: chat.name(unread[0][0]) })
          : t("home.news.messages", { n: sum(unread.map(([, n]) => n)) })}</button
      >
    {/if}
    {#if invites.length}
      <button class="btn solid" class:beside onclick={() => router.go("friends")}
        ><Icon name="navFriends" size={16} />{t("home.news.invites", {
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
  .news.beside {
    display: contents;
  }
  .btn > :global(.icon) {
    color: var(--c-accent);
  }
</style>
