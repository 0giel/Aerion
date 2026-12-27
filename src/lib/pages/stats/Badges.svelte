<script lang="ts">
  // Badges for habits of play, with how far each one is.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import { badges, type Play } from "../../playBadges";

  let { plays }: { plays: Play[] } = $props();
  const badgeList = $derived(badges(plays));
  const earned = $derived(badgeList.filter((b) => b.earned).length);
</script>

<section class="card col gap-3">
  <div class="row between">
    <h3>{t("stats.badges.title")}</h3>
    <span class="small muted">{t("stats.badges.count", { n: earned, all: badgeList.length })}</span>
  </div>
  <div class="badges">
    {#each badgeList as b (b.id)}
      <div class="badge-tile" class:earned={b.earned} title={t(`stats.badges.${b.id}.how`)}>
        <span class="badge-icon"><Icon name={b.icon} size={20} /></span>
        <span class="col grow" style="min-width:0">
          <strong>{t(`stats.badges.${b.id}.name`)}</strong>
          <span class="tiny muted">{t(`stats.badges.${b.id}.how`)}</span>
          {#if b.earned}
            <span class="tiny got"
              ><Icon name="check" size={11} />{t(`stats.badges.${b.id}.got`, b.params)}</span
            >
          {:else}
            <span class="track"><span class="fill" style:width="{Math.round(b.progress * 100)}%"></span></span
            >
          {/if}
        </span>
      </div>
    {/each}
  </div>
  <span class="tiny faint">{t("stats.badges.hint")}</span>
</section>

<style>
  .badges {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(max(15rem, 30%), 1fr));
    gap: var(--sp-2);
  }
  .badge-tile {
    display: flex;
    gap: var(--sp-3);
    align-items: flex-start;
    padding: var(--sp-3);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
    opacity: 0.7;
  }
  .badge-tile.earned {
    opacity: 1;
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-accent) 55%, transparent);
  }
  .badge-icon {
    width: 2.4rem;
    height: 2.4rem;
    flex: none;
    display: grid;
    place-items: center;
    border-radius: var(--r-md);
    color: var(--c-text-muted);
    background: color-mix(in srgb, var(--c-text) 6%, transparent);
  }
  .earned .badge-icon {
    color: var(--c-accent);
    background: color-mix(in srgb, var(--c-accent) 16%, transparent);
  }
  .got {
    display: inline-flex;
    align-items: center;
    gap: 0.25rem;
    color: var(--c-accent);
    margin-top: 0.2rem;
  }
  .track {
    height: 5px;
    margin-top: 0.45rem;
    border-radius: 4px;
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
    overflow: hidden;
  }
  .fill {
    display: block;
    height: 100%;
    border-radius: 4px;
    background: var(--c-accent);
  }
</style>
