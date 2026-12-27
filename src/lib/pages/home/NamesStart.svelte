<script lang="ts">
  // Start, "names" look: only big names over the chosen place's picture, like on a console. The
  // arrow keys or the wheel move through them, Enter starts, and ← → switch between the last
  // places and all instances. A click chooses a name, a click on the chosen one starts it.
  // Without a picture the island stands beside the names.
  import { tick } from "svelte";
  import Backdrop from "./Backdrop.svelte";
  import GoButton from "./GoButton.svelte";
  import News from "./News.svelte";
  import Scene from "./Scene.svelte";
  import TargetName from "./TargetName.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { t } from "../../i18n/index.svelte";
  import { start } from "./start.svelte";
  import { around, hasTwin, type Target } from "./targets";

  const account = $derived(app.selectedAccount);
  const shows = $derived((id: string) => layout.home.some((b) => b.id === id && b.visible));

  type Tab = "recent" | "instances";
  const TABS: Tab[] = ["recent", "instances"];
  // An instance chosen without a place (a new one) is on the other list.
  let picked = $state<Tab | null>(null);
  const tab = $derived<Tab>(
    picked ?? (start.recent.some((x) => x.key === start.chosen?.key) ? "recent" : "instances"),
  );
  const list = $derived<Target[]>(start[tab]);
  const at = $derived(
    Math.max(
      0,
      list.findIndex((x) => x.key === start.chosen?.key),
    ),
  );

  let pictured = $state(false);
  let height = $state(0);
  /** One big name and as many small ones as the page is high enough for. */
  const size = $derived(Math.max(3, Math.min(7, Math.floor((height - 330) / 48) + 1)));
  const visible = $derived(around(list, at, size));

  function open(next: Tab) {
    picked = next;
    const first = start[next][0];
    if (first && !start[next].some((x) => x.key === start.chosen?.key)) start.choose(first);
  }
  let names = $state<HTMLElement>();
  function move(by: number) {
    const next = list[at + by];
    if (!next) return;
    // The focus goes along when it is on a name, so that it never stays on one that isn't chosen.
    const along = names?.contains(document.activeElement);
    start.choose(next);
    if (along) void tick().then(() => names?.querySelector<HTMLElement>(".on")?.focus());
  }

  const BUSY =
    "input, textarea, select, [contenteditable], [role=dialog], [role=menu], [role=listbox]:not(.names)";
  function onkeydown(e: KeyboardEvent) {
    if (e.defaultPrevented || e.ctrlKey || e.metaKey || e.altKey || ui.paletteOpen) return;
    const on = document.activeElement;
    if (on?.closest(BUSY) || document.querySelector("[role=dialog]")) return;
    if (e.key === "ArrowDown") move(1);
    else if (e.key === "ArrowUp") move(-1);
    else if (e.key === "ArrowRight") open("instances");
    else if (e.key === "ArrowLeft") open("recent");
    // A focused button does its own thing.
    else if (e.key === "Enter" && (!on || on === document.body || on.closest(".names"))) go();
    else return;
    e.preventDefault();
  }
  function go() {
    if (start.chosen && !app.isBusy(start.chosen.instance.id)) start.play(start.chosen);
  }

  // The wheel moves one name a notch; a touchpad sends many small steps, which add up to one.
  const NOTCH = 60;
  let turned = 0;
  function onwheel(e: WheelEvent) {
    turned += e.deltaMode === WheelEvent.DOM_DELTA_PIXEL ? e.deltaY : e.deltaY * 40;
    if (Math.abs(turned) < NOTCH) return;
    move(Math.sign(turned));
    turned = 0;
  }
</script>

<svelte:window {onkeydown} />
<Backdrop src={start.picture(start.chosen)} shade="side" onshown={(on) => (pictured = on)} />
{#if !pictured}<aside class="fade-up"><Scene /></aside>{/if}

<div class="page-names" class:pictured bind:clientHeight={height} {onwheel}>
  <header class="fade-up">
    {#if shows("greeting")}
      <p class="hello">{account ? t("home.greeting", { name: account.username }) : t("home.greetingAnon")}</p>
    {/if}
    {#if app.instances.length}
      <div class="tabs" role="tablist">
        {#each TABS as x (x)}
          <button role="tab" aria-selected={tab === x} onclick={() => open(x)}>{t(`home.names.${x}`)}</button>
        {/each}
      </div>
    {/if}
  </header>

  {#if list.length}
    <div class="names" role="listbox" bind:this={names} aria-label={t(`home.names.${tab}`)}>
      {#each visible.items as x, n (x.key)}
        {@const away = Math.abs(visible.from + n - at)}
        <button
          role="option"
          aria-selected={away === 0}
          tabindex={away ? -1 : 0}
          class:on={away === 0}
          style:--away={away}
          onclick={() => (away ? start.choose(x) : go())}
        >
          {#if away}<span class="name truncate"
              >{x.name}{#if hasTwin(list, x)}<small>{x.instance.name}</small>{/if}</span
            >{:else}<TargetName target={x} />{/if}
        </button>
      {/each}
    </div>
  {:else}
    <div class="names"><TargetName target={null} /></div>
  {/if}

  <footer class="fade-up">
    <GoButton />
    {#if list.length > 1}
      <span class="keys">
        <span><kbd>↑</kbd><kbd>↓</kbd>{t("home.names.choose")}</span>
        <span><kbd>Enter</kbd>{t("home.names.play")}</span>
        <span><kbd>←</kbd><kbd>→</kbd>{t("home.names.switch")}</span>
      </span>
    {/if}
  </footer>
  {#if shows("news")}<News />{/if}
</div>

<style>
  .page-names {
    height: 100%;
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: var(--sp-5);
    padding: var(--sp-5) calc(var(--sp-6) + var(--sp-3));
    overflow: hidden;
  }
  /* The island's half of the page. */
  aside {
    position: absolute;
    inset: 0 0 0 52%;
  }
  .page-names:not(.pictured) {
    width: 54%;
  }
  @media (max-width: 820px) {
    aside {
      display: none;
    }
    .page-names:not(.pictured) {
      width: auto;
    }
  }
  header {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
  }
  .hello {
    margin: 0;
    font-weight: 600;
  }
  .tabs {
    display: flex;
    gap: var(--sp-5);
  }
  .tabs button {
    padding: 0.2rem 0 0.35rem;
    border: 0;
    border-bottom: 3px solid transparent;
    background: none;
    color: var(--c-text);
    opacity: 0.72;
    font-size: 1rem;
    font-weight: 600;
    cursor: pointer;
  }
  .tabs button:hover {
    opacity: 1;
  }
  .tabs [aria-selected="true"] {
    opacity: 1;
    border-color: var(--c-accent);
  }
  .names {
    --biggest: min(8rem, 14vh);
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    /* The names' own left edge lines up with everything else. */
    margin-left: -0.05em;
  }
  .names button {
    max-width: 100%;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  /* The big name fits its letters to the width it gets. */
  .names .on {
    width: 100%;
  }
  .names button:not(.on) {
    font-family: var(--font-display);
    font-size: calc(2.35rem - var(--away) * 0.17rem);
    font-weight: 700;
    letter-spacing: -0.03em;
    line-height: 1.3;
    opacity: calc(0.8 - var(--away) * 0.05);
    transition: opacity var(--dur) var(--ease);
  }
  .names button:not(.on):hover {
    opacity: 1;
  }
  .names .name {
    display: block;
  }
  .names small {
    margin-left: 0.8rem;
    font-family: var(--font);
    font-size: 0.92rem;
    font-weight: 500;
    letter-spacing: 0;
  }
  .names .on {
    display: grid;
    gap: 0.25rem;
    padding: var(--sp-2) 0 var(--sp-4);
  }
  footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-3) var(--sp-5);
    min-width: 0;
  }
  .keys {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2) var(--sp-5);
    font-size: 0.88rem;
  }
  .keys span {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  kbd {
    display: inline-block;
    min-width: 1.75rem;
    padding: 0.12rem 0.45rem;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-text) 16%, transparent);
    color: var(--c-text);
    font: inherit;
    font-weight: 600;
    text-align: center;
  }
  kbd:last-of-type {
    margin-right: 0.25rem;
  }
</style>
