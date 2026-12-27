<script lang="ts">
  // Everyone in a list beside the chosen one, in parts while the chat is on. Built like the list of
  // instances: a click chooses, the button on a row joins without looking first.
  import { flip } from "svelte/animate";
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { people } from "../../stores/people.svelte";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { enter, moving } from "../../motion";
  import { about } from "./about";
  import * as local from "./local";
  import { SECTIONS, sectionOf, type Person } from "./people";

  let { chosen, onchoose }: { chosen: string; onchoose: (key: string) => void } = $props();

  const parts = $derived(
    people.chatOn
      ? SECTIONS.map((s) => ({
          title: t(`friends.section.${s}`),
          list: people.all.filter((p) => sectionOf(p) === s),
        })).filter((part) => part.list.length)
      : [{ title: "", list: people.all }],
  );
  /** The place of each person in the whole list: they come in one after another. */
  const order = $derived(parts.flatMap((part) => part.list.map((p) => p.key)));
</script>

{#snippet row(p: Person)}
  {@const line = about(p)}
  {@const last = people.last(p)}
  {@const unread = people.unread(p)}
  {@const hosts = !!people.hosts(p)}
  {@const join = `${t("friends.join")} · ${p.name}`}
  <button class="entry" aria-pressed={p.key === chosen} onclick={() => onchoose(p.key)}>
    <SkinFace skinUrl={people.skin(p)} size={40} />
    <span class="text">
      <span class="name truncate">{p.name}</span>
      <span class="line truncate {line.tone}" title={line.text}>{line.text}</span>
    </span>
    {#if unread && p.key !== chosen}<span class="badge accent">{unread}</span>
    {:else if last && !hosts}<span class="when">{formatRelative(last.sent)}</span>{/if}
  </button>
  {#if hosts && p.local}
    {@const f = p.local}
    <button
      class="icon-btn sm go"
      disabled={!local.canJoin(f)}
      title={join}
      aria-label={join}
      onclick={() => local.join(f)}><Icon name="play" size={16} /></button
    >
  {/if}
{/snippet}

<div class="list">
  {#each parts as part (part.title)}
    <!-- One part alone needs no title: the page has one. -->
    {#if part.title && parts.length > 1}<h2 class="section-title">{part.title}</h2>{/if}
    <ul>
      {#each part.list as p (p.key)}
        <li
          class:chosen={p.key === chosen}
          animate:flip={{ duration: moving }}
          {@attach enter({ at: order.indexOf(p.key), x: -14, y: 0 })}
        >
          {@render row(p)}
        </li>
      {/each}
    </ul>
  {/each}
</div>

<style>
  .list {
    flex: 1;
    min-height: 0;
    padding-bottom: var(--sp-4);
    mask-image: linear-gradient(#000 calc(100% - var(--sp-4)), transparent);
    overflow: auto;
    scrollbar-width: none;
  }
  h2 {
    margin: var(--sp-3) 0 var(--sp-1) 0.7rem;
  }
  h2:first-child {
    margin-top: 0;
  }
  ul {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 4px;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    position: relative;
    height: 4rem;
    border-radius: var(--r-md);
    transition: background var(--dur) var(--ease);
  }
  li:not(.chosen):hover {
    background: var(--c-hover);
  }
  .chosen {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
  }
  .chosen::before {
    content: "";
    position: absolute;
    inset: 22% auto 22% 0;
    width: 3px;
    border-radius: 3px;
    background: var(--c-accent);
  }
  .entry {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    height: 100%;
    padding: 0 0.7rem;
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.35;
  }
  .name {
    font-size: 1.02rem;
    font-weight: 620;
  }
  .line {
    font-size: 0.84rem;
  }
  .muted,
  .when {
    color: var(--c-text-muted);
  }
  .plain {
    font-weight: 600;
  }
  .ok {
    font-weight: 600;
    color: var(--c-success);
  }
  .when {
    flex: none;
    align-self: flex-start;
    margin-top: 0.85rem;
    font-size: 0.75rem;
  }
  .go {
    position: absolute;
    top: 50%;
    right: 0.5rem;
    background: color-mix(in srgb, var(--c-accent) 24%, var(--c-surface));
    color: var(--c-accent);
    opacity: 0;
    transform: translateY(-50%) scale(0.8);
    transition:
      opacity var(--dur) var(--ease),
      transform var(--dur) var(--ease);
  }
  li:hover .go,
  .go:focus-visible {
    opacity: 1;
    transform: translateY(-50%);
  }
  li:hover:has(.go) .badge {
    visibility: hidden;
  }
</style>
