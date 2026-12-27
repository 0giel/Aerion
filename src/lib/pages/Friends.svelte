<script lang="ts">
  // Friends: the chosen person and those who matter most standing together on a stage, everyone else
  // as tiles under it, and the talk beside. The local list (nicknames, hosting addresses;
  // friends/local.ts) stays on this computer; the chat through the Aerion server
  // (friends/ChatBar.svelte, ties.ts) is off until switched on. The two are merged into one entry
  // per person (stores/people.svelte.ts).
  import { untrack } from "svelte";
  import Icon from "../components/Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { chat } from "../stores/chat.svelte";
  import { people } from "../stores/people.svelte";
  import { t } from "../i18n/index.svelte";
  import AddFriend from "./friends/AddFriend.svelte";
  import ChatBar from "./friends/ChatBar.svelte";
  import ChatTalk from "./friends/ChatTalk.svelte";
  import FriendStage from "./friends/FriendStage.svelte";
  import FriendTiles from "./friends/FriendTiles.svelte";
  import HowTo from "./friends/HowTo.svelte";
  import { MANY, onStage, stageSize } from "./friends/stage";

  const server = $derived(!!app.settings?.aerionServer);
  people.follow();

  const person = $derived(people.all.find((p) => p.key === chat.open) ?? people.all[0]);
  // The order changes with every message; the one on screen stays.
  $effect(() => {
    if (person) chat.open = person.key;
  });
  const choose = (key: string) => (chat.open = key);
  const talks = $derived(person?.chat === "friend");

  let width = $state(0);
  const size = $derived(stageSize(width, parseFloat(getComputedStyle(document.documentElement).fontSize)));
  /** Who is on the stage, from left to right. Kept, so that they don't change places on their own. */
  let places = $state.raw<string[]>([]);
  $effect.pre(() => {
    const keys = people.all.map((p) => p.key);
    const urgent = people.all.filter((p) => people.matters(p)).map((p) => p.key);
    const before = untrack(() => places);
    if (person) places = onStage(keys, person.key, size, urgent, before);
  });
  const standing = $derived(places.flatMap((key) => people.all.find((p) => p.key === key) ?? []));

  let query = $state("");
  const many = $derived(people.all.length > MANY);
  const wanted = $derived(many ? query.trim().toLowerCase() : "");
  const tiles = $derived(
    people.all.filter((p) => (wanted ? p.name.toLowerCase().includes(wanted) : !places.includes(p.key))),
  );
</script>

<div class="page enters">
  <header>
    <h1>{t("friends.title")}</h1>
    <AddFriend />
    {#if many}
      <label class="search">
        <Icon name="search" size={16} />
        <input
          class="input"
          bind:value={query}
          data-page-search
          onkeydown={(e) => e.key === "Enter" && wanted && tiles[0] && choose(tiles[0].key)}
          placeholder={t("friends.search", { n: people.all.length })}
          aria-label={t("friends.search", { n: people.all.length })}
        />
      </label>
    {/if}
    <div class="end">
      {#if people.chatOn}<ChatBar />{/if}
      {#if talks}<HowTo popup />{/if}
    </div>
  </header>

  <div class="cols">
    <div class="people" bind:clientWidth={width}>
      {#if person}
        {#if width}<FriendStage {standing} chosen={person} onchoose={choose} />{/if}
        {#if wanted && !tiles.length}
          <p class="muted none">{t("friends.noneFound")}</p>
        {:else if tiles.length}
          <FriendTiles list={tiles} chosen={person.key} steady={many} onchoose={choose} />
        {/if}
      {:else}
        <div class="empty card">
          <Icon name="user" size={32} />
          <p class="muted">{t("friends.empty")}</p>
        </div>
      {/if}
    </div>
    <div class="side">
      {#if person && talks}
        {#key person.key}<ChatTalk {person} />{/key}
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
  /* The stage and the talk have use for all of a wide window. */
  .page {
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  h1 {
    margin: 0;
  }
  .search {
    position: relative;
    display: flex;
    flex: 0 1 16rem;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.7rem;
  }
  .search .input {
    width: 100%;
    padding-left: 2.2rem;
  }
  .end {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    margin-left: auto;
  }
  .cols {
    display: grid;
    flex: 1;
    grid-template-columns: minmax(0, 1fr) clamp(18rem, 26vw, 40rem);
    grid-template-rows: minmax(0, 1fr);
    gap: var(--sp-5);
    min-height: 0;
  }
  .people,
  .side {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  .side {
    overflow: auto;
  }
  .empty {
    display: grid;
    flex: 1;
    align-content: center;
    justify-items: center;
    gap: var(--sp-2);
    color: var(--c-text-faint);
  }
  /* As high as the tiles would be. */
  .none {
    flex: 0 0 38%;
    margin: 0;
    text-align: center;
  }
  .notes p {
    margin: 0 0 var(--sp-3);
  }
</style>
