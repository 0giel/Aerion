<script lang="ts">
  // Everything the mod can do in the game besides the HUD, as switches: searched, by group, and those
  // that some servers forbid apart from the rest.
  import Icon from "../components/Icon.svelte";
  import { has, t } from "../i18n/index.svelte";
  import type { HudConfig } from "../api";
  import FeatureRow from "./FeatureRow.svelte";
  import { FEATURE_GROUPS, FEATURE_IDS, SERVER_RULED, type FeatureGroup, type FeatureId } from "./features";
  import type { Hud } from "./hud.svelte";
  import { enter } from "../motion";

  let { hud, cfg }: { hud: Hud; cfg: HudConfig } = $props();

  const name = (id: FeatureId) => t(`hudEditor.features.${id}`);
  const hint = (id: FeatureId) => {
    const key = `hudEditor.features.${id}Hint`;
    return has(key) ? t(key) : "";
  };

  type Part = "all" | "on" | FeatureGroup;
  let part = $state<Part>("all");
  const on = $derived(FEATURE_IDS.filter((id) => cfg.features[id].enabled));
  const parts = $derived<{ key: Part; name: string; n?: number }[]>([
    { key: "all", name: t("common.all"), n: FEATURE_IDS.length },
    { key: "on", name: t("hudEditor.on"), n: on.length },
    ...(Object.keys(FEATURE_GROUPS) as FeatureGroup[]).map((key) => ({
      key,
      name: t(`hudEditor.groups.${key}`),
    })),
  ]);
  function pick(key: Part) {
    part = key;
    // One switched off meanwhile stays in sight until the list is asked for again.
    kept = on;
  }
  let kept = $state.raw<FeatureId[]>([]);

  let query = $state("");
  const wanted = $derived(query.trim().toLowerCase());
  const shown = $derived.by(() => {
    if (wanted) return FEATURE_IDS.filter((id) => `${name(id)} ${hint(id)}`.toLowerCase().includes(wanted));
    if (part === "all") return FEATURE_IDS;
    return part === "on" ? kept : FEATURE_GROUPS[part];
  });
  const free = $derived(shown.filter((id) => !SERVER_RULED.includes(id)));
  const ruled = $derived(shown.filter((id) => SERVER_RULED.includes(id)));
</script>

{#snippet rows(ids: readonly FeatureId[])}
  <ul>
    {#each ids as id (id)}<FeatureRow {hud} {cfg} {id} name={name(id)} hint={hint(id)} />{/each}
  </ul>
{/snippet}

<div class="tab-top">
  <label class="search">
    <Icon name="search" size={16} />
    <input
      class="input"
      bind:value={query}
      data-page-search
      placeholder={t("hudEditor.searchFeatures")}
      aria-label={t("hudEditor.searchFeatures")}
    />
  </label>
  <div class="parts" role="group" aria-label={t("hudEditor.tabs.features")}>
    {#each parts as p (p.key)}
      <button
        class="chip"
        aria-pressed={!wanted && part === p.key}
        onclick={() => ((query = ""), pick(p.key))}
        >{p.name}{#if p.n !== undefined}<span class="n">{p.n}</span>{/if}</button
      >
    {/each}
  </div>
</div>
<div class="tab-scroll" {@attach enter({ of: part, y: 8 })}>
  {#if free.length}{@render rows(free)}{/if}
  {#if ruled.length}
    <section>
      <h2><Icon name="alert" size={17} />{t("hudEditor.features.serverWarning")}</h2>
      {@render rows(ruled)}
    </section>
  {/if}
  {#if !shown.length}<p class="muted">{t("hudEditor.nothingFound")}</p>{/if}
  <p class="keys">{t("hudEditor.keysHint")}</p>
</div>

<style>
  .search {
    position: relative;
    display: flex;
    flex: 0 1 17rem;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.75rem;
  }
  .search .input {
    width: 100%;
    padding-left: 2.3rem;
  }
  .parts {
    display: flex;
    flex-wrap: wrap;
    gap: 0.4rem;
  }
  .n {
    opacity: 0.75;
  }
  ul {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 36rem), 1fr));
    gap: var(--sp-2) var(--sp-3);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  section {
    display: grid;
    gap: var(--sp-3);
    padding: var(--sp-3);
    border-radius: var(--r-lg);
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-warning) 45%, var(--c-border));
    background: color-mix(in srgb, var(--c-warning) 7%, transparent);
  }
  h2 {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    margin: 0;
    padding: 0 var(--sp-1);
    font-size: 0.95rem;
    font-weight: 600;
  }
  h2 :global(.icon) {
    flex: none;
    color: var(--c-warning);
  }
  .keys {
    font-size: 0.84rem;
    line-height: 1.45;
    color: var(--c-text-muted);
  }
</style>
