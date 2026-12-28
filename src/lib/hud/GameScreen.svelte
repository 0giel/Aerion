<script lang="ts">
  // The game's screen with the HUD on it, over a picture of the player's last world. Modules are
  // dragged into place here; the arrow keys move the chosen one.
  import { tick } from "svelte";
  import FadePicture from "../components/FadePicture.svelte";
  import { t } from "../i18n/index.svelte";
  import { app } from "../stores/app.svelte";
  import { followPlaces, places } from "../stores/places.svelte";
  import { drag, NO_GUIDES, nudge } from "./drag";
  import type { Hud } from "./hud.svelte";
  import { boxStyle } from "./look";
  import { MODULE_IDS } from "./modules";
  import ModuleSample from "./ModuleSample.svelte";
  import { columns, type Rect, type Stood } from "./place";

  let { hud }: { hud: Hud } = $props();

  followPlaces();
  const picture = $derived.by(() => {
    for (const place of places.all) {
      const inst = app.instances.find((i) => i.id === place.instanceId);
      const url = inst && place.view && places.picture(inst, place);
      if (url) return url;
    }
    return undefined;
  });

  let screen = $state<HTMLElement>();
  let width = $state(0);
  /** A 1280×720 window at GUI scale 3 is 427 of the game's pixels wide. */
  const k = $derived(width / 427);
  let guides = $state.raw(NO_GUIDES);

  /** Places of the modules in columns, measured once the others stand. */
  let stacked = $state.raw<ReturnType<typeof columns>>({});
  async function stack() {
    await tick();
    if (!screen || !hud.cfg) return;
    const frame = screen.getBoundingClientRect();
    const rects: Record<string, Rect> = {};
    for (const el of screen.querySelectorAll<HTMLElement>("[data-id]")) {
      const r = el.getBoundingClientRect();
      rects[el.dataset.id!] = { x: r.left - frame.left, y: r.top - frame.top, w: r.width, h: r.height };
    }
    const all: Record<string, Stood> = {};
    for (const [id, m] of Object.entries(hud.cfg.modules))
      all[id] = {
        leader: hud.leaderOf(id),
        gap: Number(m.options.gap ?? 2) * k,
        rect: rects[id],
        at: { x: (m.x / 1000) * frame.width, y: (m.y / 1000) * frame.height },
      };
    stacked = columns(all, frame.width, frame.height);
  }
  $effect(() => {
    // Again whenever a module, their shared look or the size of the picture changes.
    void JSON.stringify([hud.cfg?.modules, hud.cfg?.style, width]);
    void stack();
  });

  function press(e: PointerEvent, id: string) {
    if (e.button !== 0 || !screen) return;
    const together = hud.picked.length ? hud.picked : [hud.selected];
    if (e.shiftKey) {
      // It joins or leaves those picked together.
      hud.picked = together.includes(id) ? together.filter((p) => p !== id) : [...together, id];
    } else if (!hud.picked.includes(id)) hud.picked = [];
    hud.select(id);
    const several = hud.picked.length > 1;
    if (several && !hud.picked.includes(id)) return;
    // A locked one stays where it is; of several, those in a column follow their leader.
    const ids = (several ? hud.picked : [id]).filter((x) => !hud.locked(x) && !(several && hud.leaderOf(x)));
    drag(hud, ids, e, e.currentTarget as HTMLElement, screen, (g) => (guides = g));
  }
</script>

<div class="screen" class:off={!hud.cfg?.enabled} bind:this={screen} bind:clientWidth={width}>
  <FadePicture src={picture} />
  <div class="crosshair"></div>
  <div class="hotbar" style:--px="{k}px">
    {#each { length: 9 }, i}<span class:held={i === 0}></span>{/each}
  </div>
  {#if guides.x !== null}<div class="guide v" style:left="{guides.x}px"></div>{/if}
  {#if guides.y !== null}<div class="guide h" style:top="{guides.y}px"></div>{/if}
  {#each MODULE_IDS as id (id)}
    {@const m = hud.module(id)}
    {#if m?.enabled}
      <button
        class="box"
        class:chosen={hud.selected === id || (hud.picked.length > 1 && hud.picked.includes(id))}
        class:locked={hud.locked(id)}
        style={boxStyle(hud, m, k, hud.leaderOf(id) ? stacked[id] : undefined)}
        data-id={id}
        title={t(`hudEditor.modules.${id}`)}
        aria-label={t(`hudEditor.modules.${id}`)}
        onpointerdown={(e) => press(e, id)}
        onkeydown={(e) => nudge(hud, id, e)}
        onfocus={() => hud.selected !== id && hud.select(id)}><ModuleSample {hud} {id} /></button
      >
    {/if}
  {/each}
  {#if !hud.on.length}<p>{t("hudEditor.noneOn")}</p>{/if}
</div>

<style>
  .screen {
    position: relative;
    flex: none;
    aspect-ratio: 16 / 9;
    overflow: hidden;
    border-radius: var(--r-lg);
    /* Sky and grass, until there is a picture of a world. */
    background:
      linear-gradient(#78a7ff, #a8c8ff 48%, transparent 48%),
      linear-gradient(#5f9a3c 48%, #4b7d2e 70%, #3d5f27);
    box-shadow: 0 0 0 1px var(--c-border);
    user-select: none;
  }
  .off .box {
    opacity: 0.35;
  }
  .crosshair {
    position: absolute;
    inset: 0;
    width: 0.9rem;
    height: 0.9rem;
    margin: auto;
    background:
      linear-gradient(#fff, #fff) center / 2px 100% no-repeat,
      linear-gradient(#fff, #fff) center / 100% 2px no-repeat;
    opacity: 0.85;
  }
  .hotbar {
    position: absolute;
    bottom: 0;
    left: 50%;
    display: flex;
    transform: translateX(-50%);
    border: var(--px) solid rgb(0 0 0 / 0.6);
  }
  .hotbar span {
    width: calc(var(--px) * 20);
    height: calc(var(--px) * 20);
    border: var(--px) solid rgb(150 150 150 / 0.55);
    background: rgb(0 0 0 / 0.42);
  }
  .hotbar .held {
    outline: calc(var(--px) * 1.4) solid #e2e2e2;
    z-index: 1;
  }
  .guide {
    position: absolute;
    z-index: 5;
    background: var(--c-accent);
    pointer-events: none;
  }
  .v {
    top: 0;
    bottom: 0;
    width: 1px;
  }
  .h {
    left: 0;
    right: 0;
    height: 1px;
  }
  .box {
    position: absolute;
    display: flex;
    flex-direction: column;
    margin: 0;
    border-radius: var(--box-r);
    font-size: calc(var(--px) * 8);
    line-height: calc(var(--px) * 10);
    white-space: pre;
    cursor: grab;
    touch-action: none;
  }
  .box:active {
    cursor: grabbing;
  }
  .box.locked {
    cursor: default;
  }
  .box.chosen,
  .box:focus-visible {
    outline: 2px solid var(--c-accent);
    outline-offset: 3px;
  }
  /* Over the crosshair, however many lines it takes. */
  p {
    position: absolute;
    inset: auto 10% 56%;
    margin: 0;
    font-size: 0.95rem;
    font-weight: 600;
    text-align: center;
    color: #fff;
    text-shadow: 0 1px 3px rgb(0 0 0 / 0.7);
  }
</style>
