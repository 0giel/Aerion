<script lang="ts">
  // The column beside the results: the instance they are for (its version and loader pick what
  // fits), the platform and the categories, all of them in sight.
  import { categoryName } from "../../categories";
  import { app } from "../../stores/app.svelte";
  import { loaderLabel, type ModSource } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import type { Catalog } from "./catalog.svelte";

  let { catalog }: { catalog: Catalog } = $props();

  const SOURCES: [ModSource, string][] = [
    ["modrinth", "mods.sourceModrinth"],
    ["curseforge", "mods.sourceCurseforge"],
    ["both", "mods.sourceBoth"],
  ];
</script>

<aside>
  {#if catalog.kind !== "modpack"}
    <section>
      <h2>{t("mods.target")}</h2>
      <select class="select" bind:value={catalog.targetId} aria-label={t("mods.target")}>
        <option value="">{t("mods.noTarget")}</option>
        {#each app.instances as i (i.id)}<option value={i.id}
            >{i.name}{i.name.includes(i.gameVersion) ? "" : ` (${i.gameVersion})`}</option
          >{/each}
      </select>
      <p>
        {#if catalog.target}{t("mods.fits", {
            version: catalog.target.gameVersion,
            loader: loaderLabel(catalog.target.loader),
          })}{:else}{t("mods.pickInstance")}{/if}
      </p>
    </section>
  {/if}
  <section>
    <h2>{t("mods.source")}</h2>
    <div class="chips">
      {#each SOURCES as [source, label] (source)}
        <button
          class="chip"
          aria-pressed={catalog.source === source}
          onclick={() => catalog.pickSource(source)}>{t(label)}</button
        >
      {/each}
    </div>
  </section>
  {#if catalog.allCategories.length}
    <section>
      <h2>
        {t("mods.categories")}
        {#if catalog.categories.length}<button class="clear" onclick={() => (catalog.categories = [])}
            >{t("common.clear")}</button
          >{/if}
      </h2>
      <div class="chips">
        {#each catalog.allCategories as c (c.id)}
          <button
            class="chip"
            aria-pressed={catalog.categories.includes(c.id)}
            onclick={() => catalog.toggleCategory(c.id)}>{categoryName(c.name)}</button
          >
        {/each}
      </div>
    </section>
  {/if}
</aside>

<style>
  aside {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    min-height: 0;
    overflow: hidden auto;
    scrollbar-width: none;
  }
  section {
    padding: var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  h2 {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: var(--sp-3);
    font-size: 1.02rem;
  }
  p {
    margin: var(--sp-2) 0 0;
    font-size: 0.86rem;
    color: var(--c-text-muted);
  }
  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: 0.4rem;
  }
  .clear {
    padding: 0;
    border: 0;
    background: none;
    font-size: 0.86rem;
    color: var(--c-accent);
    cursor: pointer;
  }
</style>
