<script lang="ts">
  // Friends' chat on the Friends page: off until the player switches it on; then invites, the
  // friends on the chat with their newest message, and the open talk beside them.
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, DEFAULT_SKIN, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import ChatTalk from "./ChatTalk.svelte";

  let { skins }: { skins: Record<string, string | null> } = $props();

  let name = $state("");
  let busy = $state(false);
  const s = $derived(chat.state);
  const lists = $derived(s?.lists);
  const openName = $derived(chat.open ? chat.name(chat.open) : "");

  async function setEnabled(on: boolean) {
    busy = true;
    try {
      await commands.chatSetEnabled(on);
      await chat.refresh();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }

  async function invite(e?: Event) {
    e?.preventDefault();
    const n = name.trim();
    if (!n || busy) return;
    if (!/^[A-Za-z0-9_]{1,16}$/.test(n)) {
      toasts.error(t("friends.badName"));
      return;
    }
    busy = true;
    try {
      const real = await commands.chatInvite(n);
      toasts.success(t("chat.invited", { name: real }));
      name = "";
    } catch (err) {
      toasts.error(errorMessage(err));
    } finally {
      busy = false;
    }
  }

  const run = (p: Promise<unknown>) => p.catch((e) => toasts.error(errorMessage(e)));
  const face = (uuid: string) => skins[uuid] ?? DEFAULT_SKIN;
</script>

<section class="card col gap-3 chat">
  <div class="row">
    <Icon name="chat" size={20} />
    <h3 class="grow">{t("chat.title")}</h3>
    {#if s?.enabled}
      <span class="tiny" class:ok={s.online} class:muted={!s.online}
        >{s.online ? t("chat.online") : t("chat.connecting")}</span
      >
      <button class="btn sm ghost" disabled={busy} onclick={() => setEnabled(false)}
        >{t("chat.turnOff")}</button
      >
    {/if}
  </div>

  {#if !s?.enabled}
    <p class="small muted">{t("chat.intro")}</p>
    {#if s && !s.possible}
      <p class="small muted"><Icon name="info" size={14} /> {t("chat.needsMicrosoft")}</p>
    {/if}
    <div class="row">
      <button class="btn" disabled={busy || !s?.possible} onclick={() => setEnabled(true)}
        ><Icon name="chat" size={15} />{t("chat.turnOn")}</button
      >
    </div>
    <span class="hint">{t("chat.privacy")}</span>
  {:else}
    <form class="row gap-2" onsubmit={invite}>
      <input
        class="input grow"
        bind:value={name}
        maxlength="16"
        placeholder={t("chat.invitePlaceholder")}
        aria-label={t("chat.invitePlaceholder")}
        autocomplete="off"
        spellcheck="false"
      />
      <button class="btn" disabled={!name.trim() || busy}
        ><Icon name="plus" size={15} />{t("chat.invite")}</button
      >
    </form>

    {#each lists?.incoming ?? [] as p (p.uuid)}
      <div class="invite row">
        <SkinFace skinUrl={face(p.uuid)} size={30} />
        <span class="grow small"><strong>{p.name ?? p.uuid}</strong> {t("chat.wantsFriend")}</span>
        <button class="btn sm" onclick={() => run(commands.chatAccept(p.uuid))}>{t("chat.accept")}</button>
        <button class="btn sm ghost" onclick={() => run(commands.chatRemove(p.uuid))}
          >{t("chat.decline")}</button
        >
      </div>
    {/each}

    <div class="body" class:talking={!!chat.open}>
      <div class="people col">
        {#each lists?.friends ?? [] as p (p.uuid)}
          {@const last = s?.last[p.uuid]}
          {@const unread = chat.unread[p.uuid] ?? 0}
          <button class="person row" class:active={chat.open === p.uuid} onclick={() => chat.show(p.uuid)}>
            <SkinFace skinUrl={face(p.uuid)} size={34} />
            <span class="col min0 grow">
              <strong class="truncate">{p.name ?? p.uuid}</strong>
              <span class="tiny muted truncate">{last ? last.text : t("chat.sayHi")}</span>
            </span>
            {#if unread}<span class="badge accent">{unread}</span>{/if}
          </button>
        {:else}
          <p class="small muted">{t("chat.noFriends")}</p>
        {/each}
        {#each lists?.outgoing ?? [] as p (p.uuid)}
          <div class="row tiny muted waiting">
            <span class="grow truncate"
              >{t("chat.invitedWaiting", { name: p.name ?? chat.name(p.uuid) })}</span
            >
            <button class="btn sm ghost" onclick={() => run(commands.chatRemove(p.uuid))}
              >{t("chat.cancel")}</button
            >
          </div>
        {/each}
        {#if lists?.blocked.length}
          <details class="tiny muted">
            <summary>{t("chat.blocked", { n: lists.blocked.length })}</summary>
            {#each lists.blocked as uuid (uuid)}
              <div class="row">
                <span class="grow truncate">{chat.name(uuid)}</span>
                <button class="btn sm ghost" onclick={() => run(commands.chatBlock(uuid, false))}
                  >{t("chat.unblock")}</button
                >
              </div>
            {/each}
          </details>
        {/if}
      </div>
      {#if chat.open}
        {#key chat.open}<ChatTalk uuid={chat.open} name={openName} />{/key}
      {/if}
    </div>
  {/if}
</section>

<style>
  .ok {
    color: var(--c-success);
  }
  .invite {
    gap: var(--sp-2);
    padding: var(--sp-2);
    border-radius: var(--r-md);
    background: var(--c-accent-soft);
  }
  .body {
    display: grid;
    gap: var(--sp-3);
  }
  .body.talking {
    grid-template-columns: minmax(11rem, 15rem) 1fr;
  }
  @media (max-width: 760px) {
    .body.talking {
      grid-template-columns: 1fr;
    }
  }
  .people {
    gap: 2px;
    min-width: 0;
  }
  .person {
    gap: var(--sp-2);
    padding: var(--sp-2);
    border-radius: var(--r-md);
    text-align: left;
    background: none;
    border: 1px solid transparent;
    color: inherit;
    cursor: pointer;
  }
  .person:hover {
    background: var(--c-surface-2);
  }
  .person.active {
    background: var(--c-surface-2);
    border-color: var(--c-border);
  }
  .min0 {
    min-width: 0;
  }
  .waiting {
    padding: 0 var(--sp-2);
  }
</style>
