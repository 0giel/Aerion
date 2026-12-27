<script lang="ts">
  // The chosen instance: a big card with a picture from its last world, its name, Play, and the
  // worlds and servers played last in it. A click on one of those starts the game right there.
  // Without a picture the instance's floating island stands on the card.
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import PictureCard from "../../components/PictureCard.svelte";
  import PlayButton from "../../components/PlayButton.svelte";
  import { ISLAND } from "../../components/SkyIsland.svelte";
  import BannerPicker from "../instance/BannerPicker.svelte";
  import InstanceArt from "../instance/InstanceArt.svelte";
  import TargetName from "../home/TargetName.svelte";
  import { ofInstance } from "../home/targets";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import type { Place } from "../../bindings";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let { inst, onmenu }: { inst: Instance; onmenu: (e: MouseEvent, inst: Instance) => void } = $props();

  /** As many places as a wide window has room for; narrower ones hide the last. */
  const PLACES = 3;
  const recent = $derived(places.of(inst.id).slice(0, PLACES));
  const updates = $derived(app.contentUpdates[inst.id]);

  let pictured = $state(false);
  let picking = $state(false);
  let height = $state(0);
  // The island is a little taller than the card, so its rock runs out of the picture.
  const scale = $derived(Math.max(2, Math.round(((height * 1.12) / ISLAND.height) * 4) / 4));

  /** How many mods are switched on; counted again when they changed while another page was open. */
  let mods = $state<{ of: string; n: number }>();
  $effect(() => {
    const id = inst.id;
    let stale = false;
    commands.listContent(id).then(
      (all) => {
        if (!stale) mods = { of: id, n: all.filter((c) => c.kind === "mod" && c.enabled).length };
      },
      () => {},
    );
    return () => {
      stale = true;
    };
  });
  const facts = $derived(mods?.of === inst.id && mods.n ? [t("instances.mods", { n: mods.n })] : []);

  const open = (tab?: string) => router.go("instance", { id: inst.id, ...(tab ? { tab } : {}) });
  const play = (p: Place) =>
    void app.launch(inst.id, p.kind === "world" ? { world: p.key } : { server: p.key });
</script>

<section class="hero cover" aria-label={inst.name} bind:clientHeight={height}>
  {#if !pictured}<div class="isle"><InstanceArt {inst} {scale} tinted /></div>{/if}
  <FadePicture src={places.picture(inst, null)} onshown={(on) => (pictured = on)} />
  <span class="shade" class:pictured></span>

  <button
    class="icon-btn change"
    title={t("instance.banner.change")}
    aria-label={t("instance.banner.change")}
    onclick={() => (picking = true)}><Icon name="image" size={17} /></button
  >

  <div class="about">
    <TargetName target={ofInstance(inst)} level="h2" more={facts} />
    <div class="actions">
      <PlayButton id={inst.id} />
      <button class="btn open" onclick={() => open()}
        >{t("common.open")}<Icon name="arrowRight" size={16} /></button
      >
      <button
        class="icon-btn"
        class:on={inst.favorite}
        aria-pressed={inst.favorite}
        title={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        aria-label={t(inst.favorite ? "instances.unfavorite" : "instances.favorite")}
        onclick={() => app.toggleFavorite(inst.id)}><Icon name="star" size={18} /></button
      >
      <button
        class="icon-btn"
        title={t("common.openFolder")}
        aria-label={t("common.openFolder")}
        onclick={() =>
          commands.openFolder({ kind: "gameDir", id: inst.id }).catch((e) => toasts.error(errorMessage(e)))}
        ><Icon name="folder" size={18} /></button
      >
      <button
        class="icon-btn"
        aria-haspopup="menu"
        title={t("common.more")}
        aria-label={t("common.more")}
        onclick={(e) => onmenu(e, inst)}><Icon name="more" size={18} /></button
      >
      {#if updates}<button class="updates" onclick={() => open("content")}
          ><Icon name="arrowUp" size={14} />{t("instances.modUpdates", { n: updates })}</button
        >{/if}
    </div>
  </div>

  {#if recent.length}
    <ul class="places">
      {#each recent as p (p.kind + p.key)}
        <li>
          <PictureCard
            {inst}
            picture={places.picture(inst, p, true)}
            name={p.name}
            about={`${t(p.kind === "world" ? "instances.world" : "instances.server")} · ${formatRelative(p.lastPlayed)}`}
            busy={app.isBusy(inst.id)}
            onpick={() => play(p)}
            onplay={() => play(p)}
          />
        </li>
      {/each}
    </ul>
  {/if}
</section>

{#if picking}
  <BannerPicker {inst} onclose={() => (picking = false)} />
{/if}

<style>
  .hero {
    container-type: size;
    position: relative;
    display: flex;
    align-items: flex-end;
    gap: var(--sp-5);
    padding: var(--sp-5);
    overflow: hidden;
    border-radius: var(--r-xl, var(--r-lg));
    background: var(--c-surface);
  }
  .isle,
  .shade {
    position: absolute;
    inset: 0;
  }
  .isle {
    --glow-x: 74%;
    --island-top: -4%;
    --island-right: 10%;
  }
  /* In the theme's background colour, so its text colour reads on any picture. */
  .shade {
    background: linear-gradient(
      78deg,
      color-mix(in srgb, var(--c-surface) 76%, transparent),
      transparent 58%
    );
  }
  .shade.pictured {
    background:
      linear-gradient(0deg, color-mix(in srgb, var(--c-bg) 88%, transparent), transparent 72%),
      linear-gradient(90deg, color-mix(in srgb, var(--c-bg) 62%, transparent), transparent 62%);
  }
  .change {
    position: absolute;
    top: var(--sp-3);
    right: var(--sp-3);
    z-index: 1;
  }
  .icon-btn {
    background: color-mix(in srgb, var(--c-surface) 74%, transparent);
  }
  .icon-btn:hover {
    background: var(--c-surface);
  }
  .icon-btn.on {
    color: var(--c-warning);
  }
  .icon-btn.on :global(svg) {
    fill: currentColor;
  }
  .about {
    container-type: inline-size;
    position: relative;
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-2);
    min-width: 0;
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
    margin-top: var(--sp-3);
    --play-h: 3.4rem;
    --play-r: 999px;
  }
  .actions > :global(.play) {
    min-width: 11.5rem;
  }
  .open {
    height: 3.4rem;
    padding-inline: 1.5rem;
    border-radius: 999px;
    border-color: transparent;
    background: color-mix(in srgb, var(--c-surface) 84%, transparent);
  }
  .open:hover {
    background: var(--c-surface);
  }
  :global(:root[data-cards="block"]) .actions {
    --play-r: var(--r-md);
  }
  :global(:root[data-cards="block"]) .open {
    border-radius: var(--r-md);
  }
  .updates {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
    height: 2.2rem;
    padding: 0 0.8rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-surface) 82%, transparent);
    color: var(--c-success);
    font-size: 0.86rem;
    font-weight: 600;
    cursor: pointer;
  }
  .updates:hover {
    background: var(--c-surface);
  }
  .places {
    position: relative;
    display: flex;
    flex: none;
    gap: 0.75rem;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  .places li {
    width: 12rem;
    height: 7rem;
  }
  @container (max-width: 72rem) {
    .places li:nth-child(3) {
      display: none;
    }
  }
  @container (max-width: 58rem) {
    .places li:nth-child(2) {
      display: none;
    }
  }
  @container (max-width: 42rem) {
    .places {
      display: none;
    }
  }
</style>
