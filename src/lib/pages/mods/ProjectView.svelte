<script lang="ts">
  // Everything about one project, over the page: its poster with the install button, and under it the
  // whole description, the pictures and every version.
  import { okToInstall } from "../../flaggedInstall";
  import { readyForMods } from "../../loaderCheck";
  import Icon from "../../components/Icon.svelte";
  import Markdown from "../../components/Markdown.svelte";
  import Skeleton from "../../components/Skeleton.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { toBody } from "../../toBody";
  import {
    commands,
    errorMessage,
    type ContentKind,
    type Instance,
    type ProjectDetails,
    type ProjectSummary,
  } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { keyOf } from "./catalog.svelte";
  import { detailsOf } from "./details";
  import { pointToWorlds } from "./installs.svelte";
  import InstallPlanModal from "./InstallPlanModal.svelte";
  import ProjectFacts from "./ProjectFacts.svelte";
  import ProjectGallery from "./ProjectGallery.svelte";
  import ProjectPoster from "./ProjectPoster.svelte";
  import ProjectVersions from "./ProjectVersions.svelte";
  import { enter } from "../../motion";

  let {
    summary,
    target,
    kind,
    installed,
    onclose,
    oninstalled,
  }: {
    summary: ProjectSummary;
    target: Instance | null;
    kind: ContentKind;
    installed: boolean;
    onclose: () => void;
    oninstalled: (key: string) => void;
  } = $props();

  let tab = $state<"description" | "gallery" | "versions">("description");
  let details = $state.raw<ProjectDetails | null>(null);
  let error = $state<string | null>(null);
  let planFor = $state<{ versionId: string | null } | null>(null);
  const gallery = $derived(details?.gallery ?? []);
  const tabs = $derived([
    { id: "description", name: t("project.description") },
    ...(gallery.length ? [{ id: "gallery", name: t("project.gallery"), n: gallery.length } as const] : []),
    { id: "versions", name: t("project.versions") },
  ] as { id: typeof tab; name: string; n?: number }[]);

  $effect(() => {
    detailsOf(summary)
      .then((d) => (details = d))
      .catch((e) => (error = errorMessage(e)));
  });

  async function install(versionId: string | null) {
    if (kind === "modpack") {
      try {
        await commands.installModpack(summary.provider, summary.id, versionId, summary.title);
        onclose();
      } catch (e) {
        toasts.error(errorMessage(e));
      }
      return;
    }
    if (!target) {
      toasts.info(t("mods.pickInstance"));
      return;
    }
    if (!(await okToInstall(summary, target))) return;
    if (!(await readyForMods(kind, target))) return;
    planFor = { versionId };
  }

  function onkeydown(e: KeyboardEvent) {
    if (e.key === "Escape" && !planFor) onclose();
  }
</script>

<svelte:window {onkeydown} />

<div
  class="scrim"
  role="presentation"
  use:toBody
  onmousedown={(e) => e.target === e.currentTarget && onclose()}
>
  <div class="panel" role="dialog" aria-modal="true" aria-label={summary.title}>
    <ProjectPoster
      project={summary}
      author={details?.summary.author || summary.author}
      picture={gallery[0]?.url}
      {target}
      {kind}
      {installed}
      oninstall={() => install(null)}
      {onclose}
    />
    <div class="segmented" role="tablist">
      {#each tabs as x (x.id)}
        <button role="tab" aria-selected={tab === x.id} onclick={() => (tab = x.id)}
          >{x.name}{#if x.n}&nbsp;<span class="faint">{x.n}</span>{/if}</button
        >
      {/each}
    </div>
    <div class="body" {@attach enter({ of: tab, y: 8, first: false })}>
      {#key tab}
        <div class="under" class:wide={tab === "gallery"}>
          {#if tab === "versions"}
            <ProjectVersions project={summary} {target} {kind} oninstall={install} />
          {:else if tab === "gallery"}
            <ProjectGallery provider={summary.provider} pictures={gallery} />
          {:else}
            <p class="lead">{summary.description}</p>
            {#if error}
              <div class="alert danger"><Icon name="alert" size={18} />{error}</div>
            {:else if !details}
              <Skeleton rows={4} height="3rem" />
            {:else if details.body}
              <Markdown
                source={details.body}
                format={details.bodyFormat}
                noCache={summary.provider === "curseforge"}
              />
            {/if}
          {/if}
        </div>
        {#if details && tab !== "gallery"}<ProjectFacts {details} />{/if}
      {/key}
    </div>
  </div>
</div>

{#if planFor && target}
  <InstallPlanModal
    {summary}
    instance={target}
    {kind}
    versionId={planFor.versionId}
    onclose={() => (planFor = null)}
    ondone={() => {
      planFor = null;
      oninstalled(keyOf(summary));
      if (kind === "dataPack") pointToWorlds(target);
    }}
  />
{/if}

<style>
  .scrim {
    position: fixed;
    inset: var(--titlebar-h) 0 0 0;
    z-index: 80;
    display: flex;
    justify-content: flex-end;
    background: rgb(0 0 0 / 0.5);
    animation: fade var(--dur) var(--ease);
  }
  .panel {
    display: flex;
    flex-direction: column;
    width: min(92rem, 92vw);
    height: 100%;
    border-left: 1px solid var(--c-border);
    background: var(--c-surface);
    box-shadow: var(--shadow-lg);
    animation: slide var(--dur-slow) var(--ease);
  }
  .segmented {
    flex: none;
    align-self: flex-start;
    margin: var(--sp-4) var(--sp-5) 0;
  }
  .body {
    display: grid;
    flex: 1;
    grid-template-columns: minmax(0, 1fr) clamp(13rem, 24%, 20rem);
    gap: var(--sp-6);
    min-height: 0;
    padding: var(--sp-4) var(--sp-5) var(--sp-5);
    overflow: auto;
  }
  .under {
    min-width: 0;
  }
  .wide {
    grid-column: 1 / -1;
  }
  .lead {
    margin: 0 0 var(--sp-4);
    font-size: 1.15rem;
    font-weight: 560;
    line-height: 1.5;
  }
  @keyframes slide {
    from {
      transform: translateX(6%);
      opacity: 0;
    }
  }
  @keyframes fade {
    from {
      opacity: 0;
    }
  }
</style>
