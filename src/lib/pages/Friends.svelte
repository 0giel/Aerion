<script lang="ts">
  // Friends, built like the Instances page: everyone in a list on the left, the chosen person on
  // the right with their player, the world they host, and the talk. The local list (nicknames,
  // hosting addresses; friends/local.ts) stays on this computer; the chat through the Aerion
  // server (friends/ChatBar.svelte, ties.ts) is off until switched on. The two are merged into
  // one row per person (stores/people.svelte.ts).
  import Icon from "../components/Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { chat } from "../stores/chat.svelte";
  import { people } from "../stores/people.svelte";
  import { t } from "../i18n/index.svelte";
  import AddFriend from "./friends/AddFriend.svelte";
  import ChatBar from "./friends/ChatBar.svelte";
  import ChatTalk from "./friends/ChatTalk.svelte";
  import FriendBanner from "./friends/FriendBanner.svelte";
  import FriendList from "./friends/FriendList.svelte";
  import HowTo from "./friends/HowTo.svelte";

  const server = $derived(!!app.settings?.aerionServer);
  people.follow();

  const person = $derived(people.all.find((p) => p.key === chat.open) ?? people.all[0]);
  // The order changes with every message; the one on screen stays.
  $effect(() => {
    if (person) chat.open = person.key;
  });
  const talks = $derived(person?.chat === "friend");
</script>

<div class="page enters">
  <div class="cols" class:alone={!person}>
    <div class="side">
      <h1>{t("friends.title")}</h1>
      <AddFriend />
      {#if person}
        <FriendList chosen={person.key} onchoose={(key) => (chat.open = key)} />
        <div class="foot">
          {#if people.chatOn}<ChatBar />{/if}
          {#if talks}<HowTo />{/if}
        </div>
      {/if}
    </div>
    <div class="main">
      {#if person}
        <FriendBanner {person} />
      {:else}
        <div class="empty card">
          <Icon name="user" size={32} />
          <p class="muted">{t("friends.empty")}</p>
        </div>
      {/if}
      {#if person && talks}
        {#key person.key}<ChatTalk uuid={person.uuid!} name={person.name} />{/key}
      {:else}
        {#if server && !people.chatOn}<ChatBar />{/if}
        <div class="card notes">
          {#if person && people.chatOn}<p class="muted">{t("friends.talkLater")}</p>{/if}
          <HowTo open />
        </div>
      {/if}
    </div>
  </div>
</div>

<style>
  /* Two panes have use for all of a wide window. */
  .page {
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    --side-w: clamp(17rem, 13vw, 26rem);
  }
  .cols {
    display: grid;
    flex: 1;
    grid-template-columns: var(--side-w) minmax(0, 1fr);
    gap: var(--sp-5);
    min-height: 0;
  }
  .side {
    display: flex;
    flex-direction: column;
    min-height: 0;
  }
  h1 {
    margin-bottom: var(--sp-4);
  }
  .foot {
    display: grid;
    gap: var(--sp-2);
    padding-left: 0.7rem;
  }
  .main {
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
    min-width: 0;
    min-height: 0;
    overflow: auto;
  }
  .empty {
    display: grid;
    justify-items: center;
    gap: var(--sp-2);
    padding: var(--sp-6);
    color: var(--c-text-faint);
  }
  .notes p {
    margin: 0 0 var(--sp-3);
  }
</style>
