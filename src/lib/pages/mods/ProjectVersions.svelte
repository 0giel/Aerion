<script lang="ts">
  // Every version of a project, newest first, each with its own button.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import Icon from "../../components/Icon.svelte";
  import Skeleton from "../../components/Skeleton.svelte";
  import {
    commands,
    loaderLabel,
    type ContentKind,
    type Instance,
    type ProjectSummary,
    type ProjectVersion,
  } from "../../api";
  import { formatDate, t } from "../../i18n/index.svelte";

  let {
    project,
    target,
    kind,
    oninstall,
  }: {
    project: ProjectSummary;
    target: Instance | null;
    kind: ContentKind;
    oninstall: (versionId: string) => void;
  } = $props();

  const MOST = 120;
  const GAMES = 6;
  let versions = $state.raw<ProjectVersion[] | null>(null);
  let onlyFitting = $state(true);

  $effect(() => {
    const fit = onlyFitting ? target : null;
    let stale = false;
    versions = null;
    commands
      .getProjectVersions(
        project.provider,
        project.id,
        fit ? fit.gameVersion : null,
        fit && fit.loader !== "vanilla" ? fit.loader : null,
        kind,
      )
      .catch(() => [])
      .then((v) => {
        if (!stale) versions = v;
      });
    return () => (stale = true);
  });

  const about = (v: ProjectVersion) =>
    [
      v.gameVersions.slice(0, GAMES).join(", ") + (v.gameVersions.length > GAMES ? "…" : ""),
      v.loaders.map(loaderLabel).join(", "),
      formatDate(v.published),
    ]
      .filter(Boolean)
      .join(" · ");
</script>

{#if target && kind !== "modpack"}
  <label
    ><input type="checkbox" bind:checked={onlyFitting} />{t("project.compatibleOnly", {
      name: target.name,
    })}</label
  >
{/if}
{#if versions === null}
  <Skeleton rows={5} height="3.6rem" />
{:else if !versions.length}
  <p class="muted">{t("project.noVersions")}</p>
{:else}
  <ul>
    {#each versions.slice(0, MOST) as v (v.id)}
      <li>
        <div class="text">
          <div class="title">
            <strong class="truncate" title={v.name || v.versionNumber}>{v.name || v.versionNumber}</strong>
            {#if v.kind !== "release"}<span class="badge warning">{t(`project.${v.kind}`)}</span>{/if}
          </div>
          <span class="muted truncate" title={v.gameVersions.join(", ")}>{about(v)}</span>
        </div>
        {#if !v.files[0]?.url}
          <button class="btn" onclick={() => v.pageUrl && openUrl(v.pageUrl)}
            ><Icon name="external" size={16} />CurseForge</button
          >
        {:else}
          <button class="btn" onclick={() => oninstall(v.id)} disabled={kind !== "modpack" && !target}
            ><Icon name="download" size={16} />{t("common.install")}</button
          >
        {/if}
      </li>
    {/each}
  </ul>
{/if}

<style>
  label {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    margin-bottom: var(--sp-3);
    cursor: pointer;
  }
  ul {
    display: grid;
    gap: var(--sp-2);
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    display: flex;
    align-items: center;
    gap: var(--sp-4);
    min-height: 3.8rem;
    padding: var(--sp-2) var(--sp-3) var(--sp-2) var(--sp-4);
    border-radius: var(--r-lg);
    background: var(--c-surface-2);
  }
  .text {
    display: grid;
    flex: 1;
    gap: 0.1rem;
    min-width: 0;
  }
  .title {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    min-width: 0;
  }
  .badge,
  .btn {
    flex: none;
  }
  .text > .muted {
    font-size: 0.88rem;
  }
</style>
