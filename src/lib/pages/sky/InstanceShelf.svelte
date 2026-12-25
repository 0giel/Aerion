<script lang="ts">
  // The "sky" instances page: the chosen instance on a stage, and under it every instance as an
  // island of its own. Choosing one here chooses it for the whole launcher (home, the dock).
  import type { Snippet } from "svelte";
  import Icon from "../../components/Icon.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import InstanceStage from "./InstanceStage.svelte";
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
    /** Search, order and groups: between the stage and the shelf they sort. */
    tools: Snippet;
  } = $props();

  const chosen = $derived(app.lastInstance);
  function choose(i: Instance) {
    if (i.id !== chosen?.id) void app.saveSettings({ lastInstance: i.id });
  }
</script>

{#if chosen}<InstanceStage inst={chosen} {onmenu} />{/if}

<div class="tools">{@render tools()}</div>
{#if !list.length}<div class="empty"><p>{t("instances.noResults")}</p></div>{/if}

<ul class="shelf">
  {#each list as i (i.id)}
    <li class="tile" class:chosen={i.id === chosen?.id}>
      <InstanceArt inst={i} scale={1.3} tinted />
      <button
        class="pick"
        aria-pressed={i.id === chosen?.id}
        onclick={() => choose(i)}
        ondblclick={() => router.go("instance", { id: i.id })}
        oncontextmenu={(e) => onmenu(e, i)}
      >
        <span class="name">{i.name}</span>
        <span class="sub truncate">{instanceVersionLabel(i)}</span>
        <span class="marks">
          {#if app.running[i.id]}<span class="mark live">{t("sky.inGame")}</span>{/if}
          {#if i.favorite}<span class="fav"><Icon name="star" size={13} /></span>{/if}
          {#if app.contentUpdates[i.id]}<span
              class="mark"
              title={t("instances.modUpdates", { n: app.contentUpdates[i.id] })}
              ><Icon name="arrowUp" size={11} />{app.contentUpdates[i.id]}</span
            >{/if}
        </span>
      </button>
    </li>
  {/each}
</ul>

<style>
  .tools {
    margin-top: var(--sp-4);
  }
  .shelf {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(17.5rem, 1fr));
    gap: var(--sp-3);
    /* Room for the chosen tile's frame, with the tiles still in line with the page. */
    margin: 0 -3px;
    padding: 3px;
    list-style: none;
  }
  .tile {
    position: relative;
    height: 6rem;
    border-radius: var(--r-lg);
    --glow-x: 82%;
    --island-top: -0.7rem;
    --island-right: 0.4rem;
  }
  .tile::before {
    content: "";
    position: absolute;
    inset: 0;
    z-index: 1;
    border-radius: inherit;
    background: linear-gradient(90deg, var(--c-surface) 30%, transparent 78%);
    opacity: 0.82;
    transition: opacity var(--dur) var(--ease);
  }
  .tile:hover::before {
    opacity: 0.6;
  }
  .chosen {
    box-shadow: 0 0 0 2px var(--c-accent);
  }
  .pick {
    position: relative;
    z-index: 2;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: flex-start;
    gap: 0.1rem;
    width: 100%;
    height: 100%;
    padding: 0 8.6rem 0 var(--sp-4);
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .name {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
    font-size: 1.02rem;
    font-weight: 650;
    line-height: 1.25;
  }
  .sub {
    max-width: 100%;
    font-size: 0.8rem;
    color: var(--c-text-muted);
  }
  .marks {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    margin-top: 0.2rem;
    font-size: 0.74rem;
  }
  .marks:empty {
    display: none;
  }
  .mark {
    display: inline-flex;
    align-items: center;
    gap: 0.2rem;
    color: var(--c-success);
    font-weight: 600;
  }
  .live::before {
    content: "";
    width: 0.5rem;
    height: 0.5rem;
    border-radius: 50%;
    background: currentColor;
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
</style>
