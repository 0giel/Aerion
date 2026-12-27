<script lang="ts">
  // The player's records, a small card each.
  import Icon from "../../components/Icon.svelte";
  import { formatDate, formatPlayTime, t } from "../../i18n/index.svelte";
  import { records, type Play } from "../../playBadges";

  let { plays }: { plays: Play[] } = $props();

  const cards = $derived.by(() => {
    const { longest, average, streak, hour } = records(plays);
    if (!longest || hour === null) return [];
    return [
      {
        icon: "star",
        name: "longest",
        value: formatPlayTime(longest.secs),
        more: formatDate(longest.start),
      },
      { icon: "refresh", name: "streak", value: t("stats.records.streakDays", { n: streak }) },
      { icon: "clock", name: "average", value: formatPlayTime(average) },
      { icon: "moon", name: "hour", value: t("stats.records.hourValue", { h: hour }) },
    ];
  });
</script>

{#if cards.length}
  <dl>
    {#each cards as { icon, name, value, more } (name)}
      <div>
        <Icon name={icon} size={20} />
        <dt class="truncate">{t(`stats.records.${name}`)}</dt>
        <dd title={more}>
          {value}{#if more}<span class="muted">{more}</span>{/if}
        </dd>
      </div>
    {/each}
  </dl>
{/if}

<style>
  dl {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-2);
    margin: 0;
  }
  div {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    align-items: center;
    gap: 0 0.8rem;
    padding: 0.6rem 0.9rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  div > :global(.icon) {
    grid-row: span 2;
    color: var(--c-accent);
  }
  dt {
    color: var(--c-text-muted);
    font-size: 0.82rem;
  }
  dd {
    /* One line: what comes after the value is left out when it doesn't fit. */
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    gap: 0 0.5rem;
    height: 1.45em;
    margin: 0;
    line-height: 1.45;
    overflow: hidden;
    font-size: 1.05rem;
    font-weight: 650;
    white-space: nowrap;
  }
  span {
    font-size: 0.78rem;
    font-weight: 400;
  }
</style>
