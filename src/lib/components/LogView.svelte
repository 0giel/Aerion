<script lang="ts">
  // The rows of a log. It follows the game while its end is in sight; whoever scrolls up reads in
  // peace, and a button leads back to the end.
  import Icon from "./Icon.svelte";
  import VirtualList from "./VirtualList.svelte";
  import { i18n, t } from "../i18n/index.svelte";
  import { pieces, type LogRow } from "../logLines";

  let { rows, search }: { rows: LogRow[]; search: string } = $props();

  const ROW = 24;
  /** Longer texts than this may not fit: the mouse shows them whole. */
  const LONG = 110;
  let viewport = $state<HTMLDivElement>();
  let follows = $state(true);

  const toEnd = () => viewport?.scrollTo({ top: viewport.scrollHeight });
  $effect(() => {
    void rows;
    if (follows) requestAnimationFrame(toEnd);
  });
  $effect(() => {
    const v = viewport;
    if (!v) return;
    const onscroll = () => (follows = v.scrollTop + v.clientHeight > v.scrollHeight - ROW * 2);
    v.addEventListener("scroll", onscroll, { passive: true });
    return () => v.removeEventListener("scroll", onscroll);
  });

  const time = $derived(
    new Intl.DateTimeFormat(i18n.locale, {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
      hour12: false,
    }),
  );
</script>

<div class="log mono selectable" role="log" aria-live="off">
  <VirtualList items={rows} rowHeight={ROW} bind:viewport>
    {#snippet row(r: LogRow)}
      <div class="line {r.level}">
        <span class="time">{r.head ? time.format(r.time) : ""}</span>
        <span class="level">{r.head && r.level !== "raw" ? t(`console.level.${r.level}`) : ""}</span>
        <span class="text" title={r.text.length > LONG ? r.text : undefined}
          >{#each pieces(r.text, search) as p, i (i)}{#if i % 2}<mark>{p}</mark>{:else}{p}{/if}{/each}</span
        >
      </div>
    {/snippet}
  </VirtualList>
  {#if !follows}
    <button class="btn end" onclick={toEnd}><Icon name="chevronDown" size={16} />{t("console.toEnd")}</button>
  {/if}
</div>

<style>
  .log {
    position: relative;
    height: 100%;
    padding: var(--sp-2);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    font-size: 0.86rem;
  }
  .line {
    display: grid;
    grid-template-columns: 4.8rem 3.4rem minmax(0, 1fr);
    gap: 0.8rem;
    width: 100%;
    height: 24px;
    padding: 0 0.8rem;
    line-height: 24px;
    white-space: pre;
  }
  .line:hover {
    background: var(--c-hover);
  }
  .time,
  .level {
    color: var(--c-text-faint);
  }
  .level {
    font-family: var(--font);
    font-weight: 600;
  }
  .text {
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .warn :is(.level, .text) {
    color: var(--c-warning);
  }
  .error {
    background: color-mix(in srgb, var(--c-danger) 12%, transparent);
  }
  .error:hover {
    background: color-mix(in srgb, var(--c-danger) 20%, transparent);
  }
  .error .level {
    color: var(--c-danger);
  }
  .debug .text {
    color: var(--c-text-muted);
  }
  mark {
    border-radius: 3px;
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .end {
    position: absolute;
    right: var(--sp-5);
    bottom: var(--sp-4);
    font-family: var(--font);
    background: var(--c-surface-3);
  }
</style>
