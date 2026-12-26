<script lang="ts">
  // The instances page: every instance in a list on the left, the chosen one beside it.
  // Built like an instance's own page (a column that stays, a panel that scrolls), so opening one
  // from here feels like going one step further in. Looking around doesn't change what Home plays.
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import InstancePanel from "./InstancePanel.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let {
    list,
    onmenu,
    tools,
  }: {
    list: Instance[];
    onmenu: (e: MouseEvent, inst: Instance) => void;
    /** Search, order and groups, over the list they narrow. */
    tools: Snippet;
  } = $props();

  let chosen = $state<string | null>(app.lastInstance?.id ?? null);
  // A search may hide the chosen one: then the first that is left.
  const inst = $derived(list.find((i) => i.id === chosen) ?? list[0]);
</script>

<div class="cols">
  <div class="side">
    <div class="tools">{@render tools()}</div>
    {#if !list.length}<p class="none small muted">{t("instances.noResults")}</p>{/if}
    <ul>
      {#each list as i (i.id)}
        {@const running = !!app.running[i.id]}
        <li class:chosen={i.id === inst?.id}>
          <button
            class="entry"
            aria-pressed={i.id === inst?.id}
            onclick={() => (chosen = i.id)}
            ondblclick={() => router.go("instance", { id: i.id })}
            oncontextmenu={(e) => {
              chosen = i.id;
              onmenu(e, i);
            }}
          >
            <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={40} />
            <span class="text">
              <span class="name">
                <span class="truncate">{i.name}</span>
                {#if i.favorite}<span class="fav"><Icon name="star" size={12} /></span>{/if}
              </span>
              {#if running}<span class="line live">{t("instancePanel.inGame")}</span>
              {:else}<span class="line truncate">{instanceVersionLabel(i)}</span>{/if}
            </span>
            {#if app.contentUpdates[i.id]}<span
                class="updates"
                title={t("instances.modUpdates", { n: app.contentUpdates[i.id] })}
                ><Icon name="arrowUp" size={12} />{app.contentUpdates[i.id]}</span
              >{/if}
          </button>
          <!-- Starting one needs no look at it first. -->
          <button
            class="icon-btn sm go"
            disabled={app.isBusy(i.id) && !running}
            title="{t(running ? 'common.stop' : 'common.play')} · {i.name}"
            aria-label="{t(running ? 'common.stop' : 'common.play')} · {i.name}"
            onclick={() => (running ? app.stop(i.id) : app.launch(i.id))}
            ><Icon name={running ? "stop" : "play"} size={16} /></button
          >
        </li>
      {/each}
    </ul>
  </div>
  {#if inst}<div class="main"><InstancePanel {inst} {onmenu} /></div>{/if}
</div>

<style>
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
  /* The page's toolbar in a narrow column: the search on a line of its own. */
  .tools :global(.toolbar) {
    margin-bottom: var(--sp-2);
  }
  .tools :global(.search) {
    width: 100%;
  }
  .tools :global(.sort) {
    height: auto;
    min-height: 0;
    margin-left: -0.2rem;
    padding-block: 0.25rem;
    padding-left: 0.4rem;
    border-color: transparent;
    background-color: transparent;
    font-size: 0.85rem;
    color: var(--c-text-muted);
  }
  .none {
    padding: var(--sp-3);
  }
  ul {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 2px;
    min-height: 0;
    margin: 0;
    padding: 0 0 var(--sp-4);
    overflow: auto;
    list-style: none;
    scrollbar-width: none;
  }
  li {
    position: relative;
    flex: none;
    border-radius: var(--r-md);
  }
  li:hover {
    background: var(--c-hover);
  }
  li.chosen {
    background: color-mix(in srgb, var(--c-text) 10%, transparent);
  }
  .entry {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    padding: 0.5rem 0.75rem 0.5rem 0.5rem;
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
    display: flex;
    align-items: center;
    gap: 0.35rem;
    font-weight: 620;
  }
  .line {
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  .live,
  .updates {
    font-weight: 600;
    color: var(--c-success);
  }
  .updates {
    display: inline-flex;
    align-items: center;
    gap: 0.15rem;
    font-size: 0.8rem;
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  .go {
    position: absolute;
    top: 50%;
    right: 0.5rem;
    background: var(--c-accent-soft);
    color: var(--c-accent);
    opacity: 0;
    transform: translateY(-50%);
  }
  li:hover .go,
  .go:focus-visible {
    opacity: 1;
  }
  li:hover .updates,
  li:has(.go:focus-visible) .updates {
    visibility: hidden;
  }
  /* The scrollbar beside the panel, not over it. */
  .main {
    min-width: 0;
    min-height: 0;
    margin-right: calc(-1 * var(--sp-4));
    padding: 0 var(--sp-4) var(--sp-4) 0;
    overflow: auto;
  }
</style>
