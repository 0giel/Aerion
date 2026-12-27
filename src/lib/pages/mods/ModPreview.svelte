<script lang="ts">
  // The chosen project beside the results: its pictures, what it does and one big button. Nothing
  // has to be opened to find out what a mod is for.
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import Markdown from "../../components/Markdown.svelte";
  import { flagText } from "../../flaggedInstall";
  import { flagForProject } from "../../flaggedMods";
  import { enter } from "../../motion";
  import { providerImg, type ProjectDetails, type ProjectSummary } from "../../api";
  import { formatNumber, formatRelative, t } from "../../i18n/index.svelte";
  import { keyOf, type Catalog } from "./catalog.svelte";
  import { detailsOf } from "./details";
  import type { Installs } from "./installs.svelte";

  let {
    project: p,
    catalog,
    installs,
    onopen,
  }: {
    project: ProjectSummary;
    catalog: Catalog;
    installs: Installs;
    onopen: () => void;
  } = $props();

  /** Going through the results with the arrow keys doesn't ask about each one. */
  const WAIT_MS = 120;
  const SMALL = 5;
  let details = $state.raw<ProjectDetails | null>(null);
  let shown = $state(0);
  $effect(() => {
    const of = p;
    let stale = false;
    details = null;
    shown = 0;
    const timer = setTimeout(() => {
      detailsOf(of)
        .then((d) => {
          if (!stale) details = d;
        })
        .catch(() => {});
    }, WAIT_MS);
    return () => {
      stale = true;
      clearTimeout(timer);
    };
  });

  const pictures = $derived(details?.gallery ?? []);
  const flag = $derived(flagForProject(p.slug, catalog.target?.gameVersion));
  const has = $derived(installs.has(p));
  const facts = $derived(
    [
      t("mods.byAuthor", { author: details?.summary.author || p.author }),
      t("mods.downloads", { n: formatNumber(p.downloads, true) }),
      p.updated && formatRelative(p.updated),
    ]
      .filter(Boolean)
      .join(" · "),
  );
</script>

<section aria-label={p.title}>
  <div class="scroll">
    <div class="picture">
      {#if p.iconUrl}<img class="big" src={providerImg(p.provider, p.iconUrl)} alt="" />{/if}
      <FadePicture src={providerImg(p.provider, pictures[shown]?.url)} />
    </div>
    {#if pictures.length > 1}
      <div class="small-ones">
        {#each pictures.slice(0, SMALL) as g, i (g.url)}
          <button
            aria-pressed={i === shown}
            aria-label={g.title ?? `${t("project.gallery")} ${i + 1}`}
            onclick={() => (shown = i)}
            ><img src={providerImg(p.provider, g.thumbnailUrl ?? g.url)} alt="" loading="lazy" /></button
          >
        {/each}
      </div>
    {/if}
    <div class="about" {@attach enter({ of: keyOf(p), y: 8 })}>
      <h2>{p.title}</h2>
      <p class="muted meta">{facts}</p>
      {#if flag}<p class="flag"><Icon name="alert" size={15} />{flagText(flag)}</p>{/if}
      <p class="lead">{p.description}</p>
      {#if details?.body}
        <Markdown source={details.body} format={details.bodyFormat} noCache={p.provider === "curseforge"} />
      {/if}
    </div>
  </div>
  <div class="actions">
    {#if has}
      <span class="has"><Icon name="check" size={18} />{t("common.installed")}</span>
    {:else}
      <button
        class="btn primary xl"
        disabled={installs.isBusy(p)}
        title={installs.label()}
        onclick={() => installs.install(p)}
        >{#if installs.isBusy(p)}<span class="spinner sm"></span>{:else}<Icon
            name="download"
            size={18}
          />{/if}{t("common.install")}</button
      >
    {/if}
    <button class="btn beside" onclick={onopen}>{t("mods.details")}</button>
  </div>
</section>

<style>
  section {
    display: flex;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    overflow: hidden;
  }
  .scroll {
    flex: 1;
    min-height: 0;
    overflow: hidden auto;
  }
  .picture {
    position: relative;
    height: clamp(8rem, 30vh, 26rem);
    background: linear-gradient(
      160deg,
      color-mix(in srgb, var(--c-accent) 38%, var(--c-surface)),
      var(--c-surface-2)
    );
    overflow: hidden;
  }
  /* A low window: what it does matters more than how it looks. */
  @media (max-height: 700px) {
    .picture {
      height: 7rem;
    }
  }
  /* No picture (yet): the icon big. */
  .big {
    position: absolute;
    inset: 0;
    height: 48%;
    margin: auto;
    aspect-ratio: 1;
    border-radius: var(--r-lg);
    object-fit: cover;
    box-shadow: var(--shadow-md);
  }
  .small-ones {
    display: grid;
    grid-template-columns: repeat(5, minmax(0, 1fr));
    gap: var(--sp-2);
    padding: var(--sp-2) var(--sp-4) 0;
  }
  .small-ones button {
    aspect-ratio: 16 / 9;
    padding: 0;
    border: 0;
    border-radius: var(--r-sm);
    background: var(--c-surface-3);
    overflow: hidden;
    cursor: pointer;
  }
  .small-ones button[aria-pressed="true"] {
    box-shadow: 0 0 0 2px var(--c-accent);
  }
  .small-ones img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .about {
    padding: var(--sp-4);
  }
  h2 {
    font-family: var(--font-display);
    font-size: clamp(1.3rem, 3vh, 2.2rem);
    font-weight: 800;
    letter-spacing: -0.03em;
    overflow-wrap: anywhere;
  }
  p {
    margin: 0;
  }
  .meta {
    margin-top: var(--sp-1);
    font-size: 0.86rem;
  }
  .flag {
    display: flex;
    gap: 0.45rem;
    margin-top: var(--sp-3);
    color: var(--c-warning);
  }
  .lead {
    margin: var(--sp-3) 0;
    font-size: 1.05rem;
    font-weight: 560;
    line-height: 1.5;
  }
  .actions {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding: var(--sp-3) var(--sp-4);
    border-top: 1px solid var(--c-border);
  }
  /* Both fit in the narrowest preview. */
  .actions .btn {
    padding-inline: clamp(0.7rem, 1.2vw, 1.6rem);
  }
  .has {
    display: inline-flex;
    align-items: center;
    gap: 0.45rem;
    margin-right: auto;
    font-weight: 650;
    color: var(--c-success);
  }
</style>
