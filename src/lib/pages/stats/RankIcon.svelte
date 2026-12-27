<script lang="ts">
  // The small picture of something ranked: the instance's or the mod's icon, else a symbol.
  import { imgUrl } from "../../api";
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import { app } from "../../stores/app.svelte";
  import type { Ranked } from "./rankings";

  let { item, symbol, size }: { item: Ranked; symbol: string; size: number } = $props();
  const inst = $derived(app.instances.find((i) => i.id === item.instance));
</script>

{#if inst}
  <InstanceIcon name={inst.name} loader={inst.loader} icon={inst.icon} id={inst.id} {size} />
{:else if item.icon}
  <img src={imgUrl(item.icon)} alt="" loading="lazy" style:width="{size}px" style:height="{size}px" />
{:else}
  <span style:width="{size}px" style:height="{size}px"><Icon name={symbol} size={size * 0.6} /></span>
{/if}

<style>
  img,
  span {
    flex: none;
    border-radius: 22%;
    object-fit: cover;
  }
  span {
    display: grid;
    place-items: center;
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
    color: var(--c-accent);
  }
</style>
