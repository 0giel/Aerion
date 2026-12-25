<script lang="ts">
  // The talk with one friend: the history kept on this computer, a box to write, and report and
  // block (removing is in the friend's row). Messages are plain text, never HTML.
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type ChatMessage } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let { uuid, name, skinUrl }: { uuid: string; name: string; skinUrl: string } = $props();

  let messages = $state.raw<ChatMessage[]>([]);
  let text = $state("");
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

  async function report() {
    const reason = await dialogs.prompt({
      title: t("chat.reportTitle", { name }),
      text: t("chat.reportText"),
      value: "",
      placeholder: t("chat.reportPlaceholder"),
    });
    if (reason === null) return;
    // The last 20 of the friend's messages go with it: the server keeps none.
    const ids = messages
      .filter((m) => !m.mine)
      .slice(-20)
      .map((m) => m.id);
    try {
      await commands.chatReport(uuid, reason, ids);
      toasts.success(t("chat.reported"));
    } catch (err) {
      toasts.error(errorMessage(err));
    }
  }

  async function block() {
    const ok = await dialogs.confirm({
      title: t("chat.blockTitle", { name }),
      text: t("chat.blockText"),
      confirmLabel: t("chat.block"),
      danger: true,
    });
    if (!ok) return;
    await commands.chatBlock(uuid, true).catch((err) => toasts.error(errorMessage(err)));
    chat.open = null;
  }
</script>

<div class="talk card col">
  <div class="head row">
    <SkinFace {skinUrl} size={30} />
    <strong class="grow truncate">{name}</strong>
    <button class="icon-btn" title={t("chat.report")} aria-label={t("chat.report")} onclick={report}
      ><Icon name="flag" size={16} /></button
    >
    <button class="icon-btn" title={t("chat.block")} aria-label={t("chat.block")} onclick={block}
      ><Icon name="block" size={16} /></button
    >
    <button
      class="icon-btn"
      title={t("common.close")}
      aria-label={t("common.close")}
      onclick={() => (chat.open = null)}><Icon name="x" size={16} /></button
    >
  </div>
  <div class="messages" bind:this={list}>
    {#each messages as m (m.id)}
      <div class="msg" class:mine={m.mine}>
        <span class="bubble selectable">{m.text}</span>
        <span class="tiny faint"
          >{m.failed ? t("chat.notSent") : m.pending ? t("chat.waiting") : formatRelative(m.sent)}</span
        >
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
    <button class="btn primary" disabled={!text.trim()}><Icon name="send" size={15} />{t("chat.send")}</button
    >
  </form>
</div>

<style>
  .talk {
    gap: var(--sp-2);
    min-width: 0;
  }
  .head {
    gap: var(--sp-2);
  }
  .messages {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    /* What is left under the page's title and over a bottom menu: the field stays in view. */
    height: clamp(10rem, calc(100vh - 21rem), 40rem);
    overflow-y: auto;
    padding: var(--sp-2);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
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
    background: var(--c-accent-soft);
  }
  .none {
    margin: auto;
  }
  .write {
    gap: var(--sp-2);
    align-items: flex-end;
  }
  textarea {
    resize: vertical;
    min-height: 2.4rem;
    max-height: 8rem;
  }

  /* "Sky" pages: the messages on the card itself, between two lines, instead of a box in a box. */
  :global(:root[data-pages="sky"]) .messages {
    height: clamp(10rem, calc(100vh - 21.5rem), 60rem);
    padding: var(--sp-3) 0;
    border-block: 1px solid var(--c-border);
    border-radius: 0;
    background: none;
  }
</style>
