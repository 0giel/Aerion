<script lang="ts">
  // The instances like boxes of games on a shelf: one row that goes on past its edge, or, when
  // there are many, smaller ones in rows. A click chooses, a click on the chosen one opens it.
  import { remPx } from "../../rem";
  import CardShelf from "../../components/CardShelf.svelte";
  import Cover from "./Cover.svelte";
  import { coverSize } from "./covers";
  import { router } from "../../stores/router.svelte";
  import type { Instance } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { fillSize } from "../../places";

  let {
    list,
    chosen,
    rows,
    onchoose,
    onmenu,
  }: {
    list: Instance[];
    chosen: string;
    /** In rows, all of them; else in one row. */
    rows: boolean;
    onchoose: (id: string) => void;
    onmenu: (e: MouseEvent, inst: Instance) => void;
  } = $props();

  let width = $state(0);
  let height = $state(0);
  const size = $derived(coverSize(list.length, { width, height, window: window.innerHeight }, remPx()));

  /** Pictures as sharp as the covers in the row are big; the small ones in rows take a card's. */
  const fill = $derived(
    rows ? undefined : fillSize(size.width * devicePixelRatio, size.height * devicePixelRatio),
  );

  let shelf = $state<HTMLElement>();
  $effect(() => {
    if (rows) shelf?.querySelector(".chosen")?.scrollIntoView({ block: "nearest" });
  });
</script>

{#snippet cover(inst: Instance)}
  <Cover
    {inst}
    chosen={inst.id === chosen}
    {fill}
    onpick={() => onchoose(inst.id)}
    onopen={() => router.go("instance", { id: inst.id })}
    onmenu={(e) => onmenu(e, inst)}
  />
{/snippet}

<div
  class="room"
  bind:clientWidth={width}
  bind:clientHeight={height}
  style:--card-w="{size.width}px"
  style:--card-h="{size.height}px"
>
  {#if !list.length}
    <p class="muted">{t("instances.noResults")}</p>
  {:else if rows}
    <ul bind:this={shelf}>
      {#each list as inst, n (inst.id)}
        <li {@attach enter({ at: n, y: 14 })}>{@render cover(inst)}</li>
      {/each}
    </ul>
  {:else if height}
    <CardShelf items={list} keyOf={(i) => i.id} {chosen} onchoose={(i) => onchoose(i.id)} card={cover} />
  {/if}
</div>

<style>
  .room {
    flex: 1;
    min-height: 0;
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    align-content: center;
  }
  /* Rows of covers, which fade out at the lower edge where there are more. */
  ul {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(10rem, 1fr));
    gap: 0.75rem;
    align-content: start;
    height: 100%;
    margin: 0;
    padding: 3px 3px 2.5rem;
    overflow: hidden auto;
    scroll-padding-block: 3px 2.5rem;
    mask-image: linear-gradient(#000 calc(100% - 2.5rem), transparent);
    list-style: none;
    scrollbar-width: thin;
  }
  li {
    aspect-ratio: 0.8;
    min-width: 0;
  }
</style>
