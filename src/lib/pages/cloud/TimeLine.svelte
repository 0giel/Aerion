<script lang="ts">
  // The copies of a world as dots on a line, the oldest on the left. Arrow keys go along it.
  import type { CloudBackup } from "../../bindings";
  import { i18n, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";
  import { labelled, spots } from "./timeline";

  let {
    copies,
    chosen,
    onchoose,
  }: {
    /** The newest first. */ copies: CloudBackup[];
    chosen: CloudBackup;
    onchoose: (b: CloudBackup) => void;
  } = $props();

  /** How wide a day under a dot is, in `rem`. */
  const LABEL = 4.6;
  /** How close two dots may stand, in `rem`. */
  const DOTS = 1.9;

  let width = $state(0);
  const line = $derived([...copies].reverse());
  const at = $derived(
    spots(
      line.map((b) => b.created),
      width ? (DOTS * remPx()) / width : 0,
    ),
  );
  const now = $derived(line.findIndex((b) => b.id === chosen.id));
  const labels = $derived(labelled(at, width ? (LABEL * remPx()) / width : 0, now));

  const day = $derived(new Intl.DateTimeFormat(i18n.locale, { day: "numeric", month: "short" }));
  const hour = $derived(new Intl.DateTimeFormat(i18n.locale, { timeStyle: "short" }));
  const whole = $derived(new Intl.DateTimeFormat(i18n.locale, { dateStyle: "long", timeStyle: "short" }));

  let list = $state<HTMLElement>();
  function walk(e: KeyboardEvent) {
    const step = { ArrowLeft: -1, ArrowRight: 1 }[e.key];
    const next = step && line[now + step];
    if (!next) return;
    e.preventDefault();
    onchoose(next);
    list?.querySelectorAll("button")[now + step]?.focus();
  }
</script>

<div class="line">
  <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
  <ol bind:this={list} bind:clientWidth={width} aria-label={t("cloud.timeline")} onkeydown={walk}>
    {#each line as b, n (b.id)}
      <li style:left="{at[n] * 100}%">
        <button
          aria-pressed={n === now}
          title={whole.format(b.created)}
          aria-label={whole.format(b.created)}
          onclick={() => onchoose(b)}
          {@attach enter({ at: n, y: 0, x: -10 })}
        >
          <span class="dot"></span>
          {#if labels[n]}
            <span class="day">{day.format(b.created)}</span>
            <span class="hour">{hour.format(b.created)}</span>
          {/if}
        </button>
      </li>
    {/each}
  </ol>
</div>

<style>
  .line {
    position: relative;
    padding-inline: 2.3rem;
  }
  .line::before {
    content: "";
    position: absolute;
    inset: 0.85rem 0 auto;
    height: 0.2rem;
    border-radius: 0.1rem;
    background: rgb(255 255 255 / 0.28);
  }
  ol {
    position: relative;
    height: 4.2rem;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    position: absolute;
    top: 0;
  }
  button {
    display: grid;
    justify-items: center;
    width: 1.9rem;
    margin-left: -0.95rem;
    padding: 0.3rem 0 0;
    border: 0;
    background: none;
    color: rgb(255 255 255 / 0.78);
    font: inherit;
    line-height: 1.25;
    white-space: nowrap;
    cursor: pointer;
  }
  .dot {
    width: 1.3rem;
    height: 1.3rem;
    margin-bottom: 0.35rem;
    border: 0.25rem solid rgb(255 255 255 / 0.85);
    border-radius: 50%;
    background: #17171b;
    transition: transform var(--dur) var(--ease);
  }
  button:hover .dot {
    transform: scale(1.2);
  }
  button[aria-pressed="true"] {
    color: #fff;
  }
  button[aria-pressed="true"] .dot {
    border-color: var(--c-accent);
    background: var(--c-accent);
    box-shadow: 0 0 0 0.4rem color-mix(in srgb, var(--c-accent) 35%, transparent);
  }
  .day {
    font-weight: 650;
  }
  .hour {
    font-size: 0.82rem;
  }
</style>
