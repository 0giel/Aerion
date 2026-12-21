<script lang="ts">
  // A short guided tour over Home: dims the window, lights up one control at a time and says in
  // one sentence what it does. Controls are found by their `data-tour` names, so it works in
  // every menu look; a step whose control isn't on screen is left out.
  import { tick } from "svelte";
  import Icon from "./Icon.svelte";
  import { ui } from "../stores/ui.svelte";
  import { router } from "../stores/router.svelte";
  import { t } from "../i18n/index.svelte";

  interface Step {
    id: string;
    /** `data-tour` names, the first one on screen wins; none = a centred card. */
    targets?: string[];
    /** Shown as a centred card when none of `targets` is on screen (instead of skipped). */
    always?: boolean;
  }
  const STEPS: Step[] = [
    { id: "welcome" },
    { id: "play", targets: ["play"] },
    { id: "instances", targets: ["instances", "more"] },
    { id: "mods", targets: ["mods", "more"] },
    { id: "game", targets: ["hud"], always: true },
    { id: "account", targets: ["account"] },
    { id: "search", targets: ["search"] },
    { id: "customize", targets: ["customize", "nav"] },
    { id: "done" },
  ];

  let steps = $state<{ id: string; el: HTMLElement | null }[]>([]);
  let at = $state(0);
  let rect = $state<DOMRect | null>(null);
  let bubbleH = $state(160);
  let nextBtn = $state<HTMLButtonElement>();

  function find(names: string[]): HTMLElement | null {
    for (const n of names) {
      for (const el of document.querySelectorAll<HTMLElement>(`[data-tour="${n}"]`)) {
        const r = el.getBoundingClientRect();
        if (r.width > 0 && r.height > 0) return el;
      }
    }
    return null;
  }

  async function begin() {
    if (router.page !== "home") router.go("home");
    await tick();
    // The menu and Home slide in: let them settle before measuring.
    await new Promise((r) => setTimeout(r, 350));
    steps = STEPS.map((s) => ({ id: s.id, el: s.targets ? find(s.targets) : null })).filter(
      (s, i) => !STEPS[i].targets || s.el || STEPS[i].always,
    );
    at = 0;
    measure();
  }

  function measure() {
    const el = steps[at]?.el;
    rect = el ? el.getBoundingClientRect() : null;
    requestAnimationFrame(() => nextBtn?.focus());
  }

  $effect(() => {
    if (ui.tour) void begin();
    else steps = [];
  });

  function go(d: number) {
    const n = at + d;
    if (n < 0) return;
    if (n >= steps.length) return close();
    at = n;
    measure();
  }
  function close() {
    ui.tour = false;
  }

  function onkey(e: KeyboardEvent) {
    if (!ui.tour || !steps.length) return;
    if (e.key === "Escape") close();
    else if (e.key === "ArrowRight") go(1);
    else if (e.key === "ArrowLeft") go(-1);
    else return;
    e.preventDefault();
  }

  const PAD = 6;
  const W = 300;
  /** The card goes where there is room: below, above, then beside the control. */
  const bubble = $derived.by(() => {
    const vw = window.innerWidth;
    const vh = window.innerHeight;
    if (!rect) return `left:${(vw - W) / 2}px; top:${Math.max(16, (vh - bubbleH) / 2)}px`;
    const r = rect;
    const gap = 14;
    const clampX = (x: number) => Math.max(12, Math.min(x, vw - W - 12));
    const clampY = (y: number) => Math.max(12, Math.min(y, vh - bubbleH - 12));
    const hugsLeft = r.left < 140 && r.height < vh / 2;
    if (hugsLeft && vw - r.right > W + gap * 2)
      return `left:${r.right + gap}px; top:${clampY(r.top + r.height / 2 - bubbleH / 2)}px`;
    if (vh - r.bottom > bubbleH + gap * 2)
      return `left:${clampX(r.left + r.width / 2 - W / 2)}px; top:${r.bottom + gap}px`;
    if (r.top > bubbleH + gap * 2)
      return `left:${clampX(r.left + r.width / 2 - W / 2)}px; top:${r.top - gap - bubbleH}px`;
    if (vw - r.right > W + gap * 2)
      return `left:${r.right + gap}px; top:${clampY(r.top + r.height / 2 - bubbleH / 2)}px`;
    return `left:${clampX(r.left - gap - W)}px; top:${clampY(r.top + r.height / 2 - bubbleH / 2)}px`;
  });

  /** Out to the page itself, above the moved or blurred menu bars. */
  function toBody(node: HTMLElement) {
    document.body.appendChild(node);
    return { destroy: () => node.remove() };
  }

  const step = $derived(steps[at]);
  const counted = $derived(steps.filter((s) => s.el).length);
  const number = $derived(steps.slice(0, at + 1).filter((s) => s.el).length);
</script>

<svelte:window onkeydown={onkey} onresize={() => ui.tour && measure()} />

{#if ui.tour && step}
  <div class="tour" use:toBody>
    <div class="catch" role="presentation"></div>
    {#if rect}
      <div
        class="spot"
        style:left="{rect.left - PAD}px"
        style:top="{rect.top - PAD}px"
        style:width="{rect.width + PAD * 2}px"
        style:height="{rect.height + PAD * 2}px"
      ></div>
    {:else}
      <div class="dim"></div>
    {/if}
    <div
      class="bubble"
      role="dialog"
      aria-modal="true"
      aria-labelledby="tour-title"
      style={bubble}
      style:width="{W}px"
      bind:clientHeight={bubbleH}
    >
      <div class="row between">
        <h3 id="tour-title">{t(`tour.${step.id}.title`)}</h3>
        {#if step.el}<span class="tiny faint">{number} / {counted}</span>{/if}
      </div>
      <p class="small">{t(`tour.${step.id}.text`)}</p>
      <div class="row gap-2">
        {#if at < steps.length - 1}
          <button class="btn sm ghost" onclick={close}>{t("tour.skip")}</button>
        {/if}
        <span class="grow"></span>
        {#if at > 0}
          <button class="btn sm ghost" onclick={() => go(-1)} aria-label={t("tour.back")}
            ><Icon name="chevronLeft" size={15} /></button
          >
        {/if}
        <button class="btn sm primary" bind:this={nextBtn} onclick={() => go(1)}
          >{at === 0 ? t("tour.start") : at === steps.length - 1 ? t("tour.finish") : t("tour.next")}</button
        >
      </div>
    </div>
  </div>
{/if}

<style>
  .tour {
    position: fixed;
    inset: 0;
    z-index: 900;
  }
  .catch {
    position: absolute;
    inset: 0;
  }
  .dim {
    position: absolute;
    inset: 0;
    background: rgb(0 0 0 / 0.6);
    pointer-events: none;
  }
  .spot {
    position: fixed;
    border-radius: calc(var(--r-md) + 4px);
    box-shadow:
      0 0 0 2px var(--c-accent),
      0 0 0 200vmax rgb(0 0 0 / 0.6);
    pointer-events: none;
    transition:
      left 0.25s var(--ease, ease),
      top 0.25s var(--ease, ease),
      width 0.25s var(--ease, ease),
      height 0.25s var(--ease, ease);
  }
  .bubble {
    position: fixed;
    display: grid;
    gap: 0.6rem;
    padding: 0.9rem 1rem;
    border-radius: var(--r-lg);
    background: var(--c-surface);
    border: 1px solid var(--c-border);
    box-shadow: var(--shadow-lg);
    transition:
      left 0.25s var(--ease, ease),
      top 0.25s var(--ease, ease);
  }
  h3 {
    margin: 0;
    font-size: 1rem;
  }
  p {
    margin: 0;
    line-height: 1.45;
  }
  :global(:root[data-look="glass"]) .bubble {
    background: color-mix(in srgb, var(--c-surface) 62%, transparent);
    -webkit-backdrop-filter: blur(18px) saturate(160%);
    backdrop-filter: blur(18px) saturate(160%);
  }
  :global(:root[data-look="neon"]) .bubble {
    background: color-mix(in srgb, var(--c-bg) 70%, var(--c-surface));
    box-shadow:
      var(--shadow-lg),
      0 0 22px color-mix(in srgb, var(--c-accent) 18%, transparent);
  }
</style>
