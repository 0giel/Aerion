<script lang="ts">
  // Friends: one list of people, and beside it the talk with the chosen one. The local list
  // (nicknames, hosting addresses; friends/local.ts) stays on this computer; the chat through the
  // Aerion server (friends/ChatBar.svelte, ChatTalk.svelte) is off until switched on. The two
  // are merged into one row per person (friends/people.ts).
  import Icon from "../components/Icon.svelte";
  import { chat } from "../stores/chat.svelte";
  import { app } from "../stores/app.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, DEFAULT_SKIN, errorMessage } from "../api";
  import type { ServerStatus_Serialize as ServerStatus } from "../bindings";
  import { formatRelative, t } from "../i18n/index.svelte";
  import ChatBar from "./friends/ChatBar.svelte";
  import ChatTalk from "./friends/ChatTalk.svelte";
  import FriendRow from "./friends/FriendRow.svelte";
  import * as local from "./friends/local";
  import { mergePeople, SECTIONS, sectionOf, sortPeople, type Person } from "./friends/people";

  const friends = $derived(app.settings?.friends ?? []);
  const server = $derived(!!app.settings?.aerionServer);
  const chatOn = $derived(server && !!chat.state?.enabled);
  const lists = $derived(chatOn ? chat.state!.lists : null);
  const talking = $derived(chatOn && !!chat.open);
  let name = $state("");
  let adding = $state(false);
  /** Live status per address: a status, `false` when nobody answers, absent while unknown. */
  let status = $state.raw<Record<string, ServerStatus | false>>({});

  const statusOf = (p: Person) => (p.local?.address ? status[p.local.address] : undefined);
  const unreadOf = (p: Person) => (p.uuid ? (chat.unread[p.uuid] ?? 0) : 0);
  const lastOf = (p: Person) => (chatOn && p.uuid ? chat.state?.last[p.uuid] : undefined);
  const people = $derived(
    sortPeople(
      mergePeople(friends, lists),
      unreadOf,
      (p) => !!statusOf(p),
      (p) => lastOf(p)?.sent ?? 0,
    ),
  );

  const run = (p: Promise<unknown>) => p.catch((e) => toasts.error(errorMessage(e)));

  const invite = (n: string) => local.inviteByName(n);

  /** One field. With the chat off it saves a nickname here; with it on it sends an invitation. */
  async function add(e?: Event) {
    e?.preventDefault();
    const n = name.trim();
    if (!n || adding) return;
    if (!local.validName(n)) {
      toasts.error(t("friends.badName"));
      return;
    }
    const known = people.find((p) => p.name.toLowerCase() === n.toLowerCase());
    // They asked first: adding them is the yes.
    if (known?.chat === "incoming") {
      name = "";
      await run(commands.chatAccept(known.uuid!));
      return;
    }
    if (known && (!chatOn || known.chat)) {
      toasts.info(t("friends.already", { name: n }));
      return;
    }
    adding = true;
    try {
      if (chatOn ? await invite(n) : await local.addByName(n)) name = "";
    } finally {
      adding = false;
    }
  }

  async function removeFromChat(p: Person) {
    const ok = await dialogs.confirm({
      title: t("chat.removeTitle", { name: p.name }),
      confirmLabel: t("chat.remove"),
      danger: true,
    });
    if (!ok) return;
    try {
      await commands.chatRemove(p.uuid!);
    } catch (e) {
      toasts.error(errorMessage(e));
      return;
    }
    if (p.local) await local.forget(p.local);
    if (chat.open === p.uuid) chat.open = null;
  }

  async function ping(address: string) {
    try {
      const s = await commands.serverStatus(address);
      // The e4mc relay answers for addresses nobody hosts right now, with 0 slots.
      status = { ...status, [address]: s.max > 0 ? s : false };
    } catch {
      status = { ...status, [address]: false };
    }
  }
  $effect(() => {
    const addresses = [...new Set(friends.map((f) => f.address).filter((a): a is string => !!a))];
    for (const a of addresses) void ping(a);
    const timer = setInterval(() => addresses.forEach((a) => void ping(a)), 30_000);
    return () => clearInterval(timer);
  });

  async function address(p: Person, fromClipboard: boolean) {
    const set = await local.setAddress(p.local ?? local.entry(p.name, p.uuid), fromClipboard);
    if (set) void ping(set);
  }

  /** Faces of chat people not on the local list, looked up once by name. */
  let looked = $state.raw<Record<string, string | null>>({});
  $effect(() => {
    for (const p of people) {
      if (p.local || !p.uuid || p.uuid in looked) continue;
      const uuid = p.uuid;
      looked = { ...looked, [uuid]: null };
      void commands
        .lookupPlayer(p.name)
        .then((x) => (looked = { ...looked, [uuid]: x?.skinUrl ?? null }))
        .catch(() => {});
    }
  });
  const skinOf = (p: Person) => p.local?.skinUrl ?? (p.uuid ? looked[p.uuid] : null) ?? DEFAULT_SKIN;
  const openPerson = $derived(people.find((p) => p.uuid === chat.open));

  /** The one line under a name: what matters most about this person right now. */
  function about(p: Person): { line: string; tone: "muted" | "ok" | "plain" } {
    if (p.chat === "incoming") return { line: t("chat.wantsFriend"), tone: "plain" };
    const st = statusOf(p);
    if (st)
      return { line: t("friends.hosting", { online: st.online, max: st.max, ping: st.pingMs }), tone: "ok" };
    const last = lastOf(p);
    if (p.chat === "friend")
      return last
        ? { line: last.text, tone: unreadOf(p) ? "plain" : "muted" }
        : { line: t("chat.sayHi"), tone: "muted" };
    if (p.chat === "outgoing") return { line: t("chat.invitedShort"), tone: "muted" };
    if (p.chat === "blocked") return { line: t("chat.isBlocked"), tone: "muted" };
    if (!p.local?.address) return { line: t("friends.noAddressShort"), tone: "muted" };
    return { line: st === false ? t("friends.notHosting") : p.local.address, tone: "muted" };
  }

  /** The "more" menu closes on a click anywhere but its own button (and after choosing an item). */
  function closeMenus(e: MouseEvent) {
    const target = e.target as Element | null;
    for (const d of document.querySelectorAll<HTMLDetailsElement>("details.more[open]")) {
      const onItsButton = !!target?.closest("summary") && d.contains(target);
      if (!onItsButton) d.open = false;
    }
  }
</script>

<svelte:window onclick={closeMenus} />

<div class="page friends">
  <div class="inner" class:talking>
    <header class="page-header">
      <h1>{t("friends.title")}</h1>
      <span class="small muted">{chatOn ? t("friends.subtitleChat") : t("friends.subtitle")}</span>
    </header>

    <div class="columns">
      <div class="side col">
        <form class="add card row gap-2" onsubmit={add}>
          <input
            class="input grow"
            bind:value={name}
            maxlength="16"
            placeholder={t("friends.namePlaceholder")}
            aria-label={t("friends.namePlaceholder")}
            autocomplete="off"
            spellcheck="false"
          />
          <button class="btn" class:primary={!talking} disabled={!name.trim() || adding}>
            {#if adding}<span class="spinner sm"></span>{:else}<Icon name="plus" size={15} />{/if}
            {chatOn ? t("chat.invite") : t("friends.add")}
          </button>
        </form>

        {#if chatOn}<ChatBar />{/if}

        {#snippet row(p: Person)}
          {@const f = p.local}
          {@const st = statusOf(p)}
          {@const inst = f ? local.instanceFor(f) : null}
          {@const info = about(p)}
          <FriendRow
            name={p.name}
            skinUrl={skinOf(p)}
            line={info.line}
            tone={info.tone}
            dot={f?.address ? (st ? "on" : st === false ? "off" : "unknown") : null}
            unread={unreadOf(p)}
            active={talking && chat.open === p.uuid}
            compact={talking}
            onopen={p.chat === "friend" ? () => chat.show(p.uuid!) : undefined}
          >
            {#snippet actions()}
              {#if p.chat === "incoming" && !talking}
                <button class="btn sm" onclick={() => run(commands.chatAccept(p.uuid!))}
                  >{t("chat.accept")}</button
                >
                <button class="btn sm ghost" onclick={() => run(commands.chatRemove(p.uuid!))}
                  >{t("chat.decline")}</button
                >
              {:else if p.chat === "incoming"}
                <button
                  class="icon-btn"
                  title={t("chat.accept")}
                  aria-label={t("chat.accept")}
                  onclick={() => run(commands.chatAccept(p.uuid!))}><Icon name="check" size={14} /></button
                >
                <button
                  class="icon-btn"
                  title={t("chat.decline")}
                  aria-label={t("chat.decline")}
                  onclick={() => run(commands.chatRemove(p.uuid!))}><Icon name="x" size={14} /></button
                >
              {:else if !talking}
                {#if p.chat === "friend"}
                  <button class="btn sm" onclick={() => chat.show(p.uuid!)}
                    ><Icon name="chat" size={14} />{t("chat.write")}</button
                  >
                {/if}
                {#if p.chat === "outgoing"}
                  <button class="btn sm ghost" onclick={() => run(commands.chatRemove(p.uuid!))}
                    >{t("chat.cancelInvite")}</button
                  >
                {:else if chatOn && !p.chat && f?.uuid}
                  <button class="btn sm" onclick={() => invite(p.name)}
                    ><Icon name="plus" size={14} />{t("chat.invite")}</button
                  >
                {/if}
                {#if f?.address}
                  <button
                    class="btn sm"
                    disabled={!inst || app.isBusy(inst.id)}
                    onclick={() => local.join(f)}
                    title={f.address}><Icon name="play" size={14} />{t("friends.join")}</button
                  >
                {:else if !chatOn || p.chat === "friend"}
                  <button class="btn sm ghost" onclick={() => address(p, true)} title={t("friends.pasteHint")}
                    ><Icon name="link" size={14} />{t("friends.paste")}</button
                  >
                {/if}
              {:else if f?.address}
                <button
                  class="icon-btn"
                  disabled={!inst || app.isBusy(inst.id)}
                  onclick={() => local.join(f)}
                  title={t("friends.join")}
                  aria-label={t("friends.join")}><Icon name="play" size={14} /></button
                >
              {/if}
            {/snippet}
            {#snippet menu()}
              <!-- Without an address the row itself offers to paste one (unless compact). -->
              {#if talking || f?.address}
                <button class="btn sm ghost" onclick={() => address(p, true)} title={t("friends.pasteHint")}
                  ><Icon name="link" size={14} />{t("friends.paste")}</button
                >
              {/if}
              <button class="btn sm ghost" onclick={() => address(p, false)}
                ><Icon name="pencil" size={14} />{t("friends.editAddress")}</button
              >
              {#if f?.address}
                <button class="btn sm ghost" onclick={() => local.update(f, { address: null })}
                  ><Icon name="x" size={14} />{t("friends.clearAddress")}</button
                >
                {#if app.instances.length > 1}
                  <select
                    class="input sm"
                    aria-label={t("friends.instance")}
                    value={inst?.id ?? ""}
                    onclick={(e) => e.stopPropagation()}
                    onchange={(e) => local.update(f, { instanceId: e.currentTarget.value })}
                  >
                    {#each app.instances as i (i.id)}<option value={i.id}>{i.name}</option>{/each}
                  </select>
                {/if}
              {/if}
              {#if f?.uuid}
                <button class="btn sm ghost" onclick={() => local.refreshSkin(f)}
                  ><Icon name="refresh" size={14} />{t("friends.refreshSkin")}</button
                >
              {/if}
              {#if p.chat === "friend"}
                <button class="btn sm ghost danger" onclick={() => removeFromChat(p)}
                  ><Icon name="x" size={14} />{t("chat.remove")}</button
                >
              {:else if p.chat === "blocked"}
                <button class="btn sm ghost" onclick={() => run(commands.chatBlock(p.uuid!, false))}
                  ><Icon name="block" size={14} />{t("chat.unblock")}</button
                >
              {/if}
              <!-- A friend or a waiting invitation is ended on the server, above or in the row. -->
              {#if f && p.chat !== "friend" && p.chat !== "outgoing"}
                <button class="btn sm ghost danger" onclick={() => local.remove(f)}
                  ><Icon name="trash" size={14} />{t("friends.removeLocal")}</button
                >
                <span class="tiny faint">{t("friends.added", { when: formatRelative(f.added) })}</span>
              {/if}
            {/snippet}
          </FriendRow>
        {/snippet}

        <div class="people">
          {#if !people.length}
            <div class="empty card">
              <Icon name="user" size={32} />
              <p class="muted">{t("friends.empty")}</p>
            </div>
          {:else if !chatOn}
            <div class="rows sheet">
              {#each people as p (p.key)}{@render row(p)}{/each}
            </div>
          {:else}
            {#each SECTIONS as section (section)}
              {@const here = people.filter((p) => sectionOf(p) === section)}
              {#if here.length}
                <h2 class="section-title">{t(`friends.section.${section}`)} · {here.length}</h2>
                <div class="rows sheet">
                  {#each here as p (p.key)}{@render row(p)}{/each}
                </div>
              {/if}
            {/each}
          {/if}
        </div>

        {#if server && !chatOn}<ChatBar />{/if}

        <details class="how card" open={!people.length}>
          <summary class="section-title">{t("friends.howTitle")}</summary>
          <ol class="small muted">
            <li>{t("friends.how1")}</li>
            <li>{t("friends.how2")}</li>
            <li>{t("friends.how3")}</li>
          </ol>
        </details>
      </div>

      {#if talking}
        {#key chat.open}
          <ChatTalk
            uuid={chat.open!}
            name={openPerson?.name ?? chat.name(chat.open!)}
            skinUrl={openPerson ? skinOf(openPerson) : DEFAULT_SKIN}
          />
        {/key}
      {/if}
    </div>
  </div>
</div>

<style>
  /* A readable column in the middle; with a talk open, the list and the talk side by side. */
  .inner {
    max-width: 54rem;
    margin-inline: auto;
    container-type: inline-size;
  }
  .inner.talking {
    max-width: 72rem;
  }
  .page-header {
    flex-wrap: wrap;
    align-items: baseline;
  }
  .columns {
    display: grid;
    gap: var(--sp-4);
    align-items: start;
  }
  .talking .columns {
    grid-template-columns: minmax(15rem, 22rem) minmax(0, 1fr);
  }
  /* Too narrow for both: the talk takes the list's place (closing it brings the list back). */
  @container (max-width: 44rem) {
    .talking .columns {
      grid-template-columns: minmax(0, 1fr);
    }
    .talking .side {
      display: none;
    }
  }
  .side {
    min-width: 0;
  }
  .add {
    padding: var(--sp-2);
  }
  .add input {
    min-width: 0;
  }
  .empty {
    display: grid;
    justify-items: center;
    gap: var(--sp-2);
    padding: var(--sp-5);
    color: var(--c-text-faint);
  }
  .how summary {
    cursor: pointer;
  }
  .how ol {
    margin: var(--sp-2) 0 0;
    padding-left: 1.2rem;
    display: flex;
    flex-direction: column;
    gap: 0.3rem;
  }

  .people,
  .rows {
    display: contents;
  }
  /* "Sky" pages: the friends on one sheet, and adding, the chat and the how-to in a column beside
     them. With a talk open the list becomes that column. */
  :global(:root[data-pages="sky"]) .inner {
    max-width: none;
  }
  :global(:root[data-pages="sky"]) .talking .columns {
    grid-template-columns: 20rem minmax(0, 1fr);
  }
  :global(:root[data-pages="sky"]) .people {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    min-width: 0;
  }
  :global(:root[data-pages="sky"]) .talking .people {
    order: -1;
  }
  :global(:root[data-pages="sky"]) .people .section-title:not(:first-child) {
    margin-top: var(--sp-3);
  }
  @container (min-width: 56rem) {
    :global(:root[data-pages="sky"]) .inner:not(.talking) .side {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 26rem;
      grid-template-rows: auto auto auto 1fr;
      gap: var(--sp-3) var(--sp-4);
      align-items: start;
    }
    :global(:root[data-pages="sky"]) .inner:not(.talking) .side > :global(*) {
      grid-column: 2;
    }
    :global(:root[data-pages="sky"]) .inner:not(.talking) .side > .people {
      grid-column: 1;
      grid-row: 1 / span 4;
    }
  }
</style>
