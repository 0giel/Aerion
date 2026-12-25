<script lang="ts">
  // The new layout's instance list: names on the left, and beside them the chosen one with its
  // island and the things done most often. Everything else is in the card's usual right-click
  // menu, also reachable with "More".
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import InstancePreview from "./InstancePreview.svelte";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let { list, onmenu }: { list: Instance[]; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  let chosen = $state<string | null>(app.lastInstance?.id ?? null);
  // A search or a filter may hide the chosen one: then the first that is left.
  const inst = $derived(list.find((i) => i.id === chosen) ?? list[0]);
  function open(i: Instance) {
    router.go("instance", { id: i.id });
  }
</script>

<div class="wrap-split">
  <div class="split">
    <ul class="list">
      {#each list as i (i.id)}
        <li>
          <button
            class="entry"
            aria-pressed={i.id === inst?.id}
            onclick={() => (chosen = i.id)}
            ondblclick={() => open(i)}
            oncontextmenu={(e) => {
              chosen = i.id;
              onmenu(e, i);
            }}
          >
            <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={38} />
            <span class="text">
              <span class="truncate strong">{i.name}</span>
              <span class="truncate sub">{instanceVersionLabel(i)}</span>
            </span>
            {#if app.contentUpdates[i.id]}<span
                class="badge success"
                title={t("instances.modUpdates", { n: app.contentUpdates[i.id] })}
                ><Icon name="arrowUp" size={11} />{app.contentUpdates[i.id]}</span
              >{/if}
            {#if app.running[i.id]}<span class="live"></span>{/if}
            {#if i.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
          </button>
        </li>
      {/each}
    </ul>

    {#if inst}
      <div class="side">
        <InstancePreview {inst} {onmenu} />
      </div>
    {/if}
  </div>
</div>

<style>
  .wrap-split {
    container-type: inline-size;
  }
  .split {
    display: grid;
    grid-template-columns: minmax(15rem, 2fr) minmax(0, 3fr);
    align-items: start;
    gap: var(--sp-4);
  }
  .list {
    display: flex;
    flex-direction: column;
    gap: var(--sp-1);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .entry {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    width: 100%;
    padding: 0.55rem 0.7rem;
    border: 1px solid transparent;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 70%, transparent);
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .entry:hover {
    background: var(--c-hover);
  }
  .entry[aria-pressed="true"] {
    border-color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 14%, var(--c-surface));
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
  }
  .strong {
    font-weight: 600;
  }
  .sub {
    font-size: 0.82rem;
    color: var(--c-text-muted);
  }
  .live {
    flex: none;
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  /* Stays in view while a long list scrolls beside it. */
  .side {
    position: sticky;
    top: 0;
    min-width: 0;
  }
  @container (max-width: 680px) {
    .split {
      grid-template-columns: 1fr;
    }
    .side {
      position: static;
      order: -1;
    }
  }
</style>
