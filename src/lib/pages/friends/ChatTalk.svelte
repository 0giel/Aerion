<script lang="ts" module>
  /** What was typed and not sent, per friend: looking at someone else doesn't lose it. */
  // eslint-disable-next-line svelte/prefer-svelte-reactivity -- read only when a talk opens
  const drafts = new Map<string, string>();
</script>

<script lang="ts">
  // The talk with one friend: the history kept on this computer and a box to write. Messages are
  // plain text, never HTML.
  import { untrack } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { people } from "../../stores/people.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type ChatMessage } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { world } from "./about";
  import type { Person } from "./people";
  import { endsRun } from "./talk";

  let { person }: { person: Person } = $props();
  const uuid = $derived(person.uuid!);
  const name = $derived(person.name);
  const line = $derived(world(person));

  let messages = $state.raw<ChatMessage[]>([]);
  let text = $state(untrack(() => drafts.get(uuid)) ?? "");
  let list = $state<HTMLElement | null>(null);
  const MAX = 2000;

  async function load() {
    messages = await commands.chatHistory(uuid).catch(() => []);
    queueMicrotask(() => list?.scrollTo({ top: list.scrollHeight }));
  }
  $effect(() => {
    void uuid;
    void chat.tick;
    void load();
  });
  // The talk is on screen: nothing in it is unread.
  $effect(() => {
    if (chat.unread[uuid]) void commands.chatRead(uuid);
  });
  $effect(() => {
    drafts.set(uuid, text);
  });

  async function send(e?: Event) {
    e?.preventDefault();
    const body = text.trim();
    if (!body) return;
    try {
      await commands.chatSend(uuid, body);
      text = "";
      await load();
    } catch (err) {
      toasts.error(errorMessage(err));
    }
  }

  function keydown(e: KeyboardEvent) {
    if (e.key === "Enter" && !e.shiftKey) void send(e);
  }
</script>

<div class="talk card">
  <div class="head">
    <SkinFace skinUrl={people.skin(person)} size={40} />
    <div class="who">
      <span class="name truncate">{name}</span>
      <span class="small truncate {line.tone}">{line.text}</span>
    </div>
  </div>
  <div class="messages" bind:this={list}>
    {#each messages as m, i (m.id)}
      <div class="msg" class:mine={m.mine}>
        <span class="bubble selectable">{m.text}</span>
        {#if endsRun(m, messages[i + 1])}<span class="tiny faint"
            >{m.failed ? t("chat.notSent") : m.pending ? t("chat.waiting") : formatRelative(m.sent)}</span
          >{/if}
      </div>
    {:else}
      <p class="small muted none">{t("chat.noMessages", { name })}</p>
    {/each}
  </div>
  <form class="write row" onsubmit={send}>
    <textarea
      class="input grow"
      rows="1"
      bind:value={text}
      maxlength={MAX}
      placeholder={t("chat.writePlaceholder", { name })}
      aria-label={t("chat.writePlaceholder", { name })}
      onkeydown={keydown}></textarea>
    <button class="btn primary" title={t("chat.send")} aria-label={t("chat.send")} disabled={!text.trim()}
      ><Icon name="send" size={16} /></button
    >
  </form>
</div>

<style>
  .talk {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-height: 13rem;
  }
  .head {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding-bottom: var(--sp-3);
    border-bottom: 1px solid var(--c-border);
  }
  .who {
    display: grid;
    min-width: 0;
    line-height: 1.35;
  }
  .name {
    font-weight: 650;
  }
  .muted {
    color: var(--c-text-muted);
  }
  .ok {
    font-weight: 600;
    color: var(--c-success);
  }
  .messages {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 5px;
    min-height: 0;
    /* The scrollbar beside the messages, not over them. */
    margin-right: calc(-1 * var(--sp-2));
    padding-right: var(--sp-3);
    overflow-y: auto;
  }
  /* A short talk stands at the bottom, over the field. */
  .messages > :global(:first-child) {
    margin-top: auto;
  }
  .msg {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
    max-width: 80%;
  }
  .msg.mine {
    align-self: flex-end;
    align-items: flex-end;
  }
  .bubble {
    padding: 0.4rem 0.7rem;
    border-radius: var(--r-md);
    background: var(--c-surface-3);
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    user-select: text;
  }
  .mine .bubble {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .none {
    margin: auto;
    text-align: center;
  }
  .write {
    gap: var(--sp-2);
    align-items: flex-end;
  }
  textarea {
    resize: vertical;
    min-height: 2.4rem;
    padding-block: 0.55rem;
    max-height: 8rem;
  }
</style>
