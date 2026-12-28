<script lang="ts">
  // The facts about a project beside its description: what it works with, its licence and links.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import Icon from "../../components/Icon.svelte";
  import { loaderLabel, type ProjectDetails } from "../../api";
  import { compareVersions } from "../../changelog";
  import { t } from "../../i18n/index.svelte";

  let { details: d }: { details: ProjectDetails } = $props();

  const side = (s: string | null | undefined) => t(`project.sides.${s ?? "unknown"}`);
  /** From the oldest to the newest release; snapshots only when there is nothing else. */
  const versions = $derived.by(() => {
    const releases = d.gameVersions.filter((v) => /^\d+(\.\d+)+$/.test(v)).sort(compareVersions);
    const all = releases.length ? releases : d.gameVersions;
    return [...new Set([all[0], all.at(-1)])].join(" – ");
  });
  const facts = $derived(
    [
      { name: t("project.gameVersions"), value: versions },
      { name: t("project.loaders"), value: d.loaders.map(loaderLabel).join(", ") },
      { name: t("project.client"), value: d.clientSide && side(d.clientSide) },
      { name: t("project.server"), value: d.clientSide && side(d.serverSide) },
      { name: t("project.license"), value: d.license && (d.license.name || d.license.id) },
    ].filter((f) => f.value),
  );
</script>

<aside>
  {#if facts.length}
    <dl>
      {#each facts as f (f.name)}
        <div>
          <dt>{f.name}</dt>
          <dd>{f.value}</dd>
        </div>
      {/each}
    </dl>
  {/if}
  {#if d.links.length}
    <ul>
      {#each d.links as l (l.url)}
        <li>
          <button onclick={() => openUrl(l.url)}
            ><Icon name="external" size={15} />{t(`project.links_.${l.kind}`)}</button
          >
        </li>
      {/each}
    </ul>
  {/if}
</aside>

<style>
  aside {
    position: sticky;
    top: 0;
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    align-self: start;
  }
  dl,
  ul {
    display: grid;
    margin: 0;
    padding: var(--sp-2) var(--sp-4);
    border-radius: var(--r-lg);
    background: var(--c-surface-2);
    list-style: none;
  }
  dl > div {
    padding: var(--sp-2) 0;
  }
  dl > div + div {
    border-top: 1px solid var(--c-border);
  }
  dt {
    font-size: 0.85rem;
    color: var(--c-text-muted);
  }
  dd {
    margin: 0;
    font-weight: 600;
    overflow-wrap: anywhere;
  }
  li button {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    width: 100%;
    min-height: 2.2rem;
    padding: 0;
    border: 0;
    background: none;
    color: var(--c-text);
    font: inherit;
    text-align: left;
    cursor: pointer;
  }
  li button:hover {
    color: var(--c-accent);
  }
  li :global(.icon) {
    flex: none;
    color: var(--c-accent);
  }
</style>
