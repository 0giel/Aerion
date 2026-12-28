<script lang="ts">
  // The top of a project's details: its picture, name and numbers, and the button that installs it.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import BigName from "../../components/BigName.svelte";
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import { providerImg, type ContentKind, type Instance, type ProjectSummary } from "../../api";
  import { formatNumber, formatRelative, t } from "../../i18n/index.svelte";
  import { remPx } from "../../rem";

  let {
    project: p,
    author,
    picture,
    target,
    kind,
    installed,
    oninstall,
    onclose,
  }: {
    project: ProjectSummary;
    author: string;
    picture: string | undefined;
    target: Instance | null;
    kind: ContentKind;
    installed: boolean;
    oninstall: () => void;
    onclose: () => void;
  } = $props();

  let width = $state(0);
  const provider = $derived(p.provider === "modrinth" ? "Modrinth" : "CurseForge");
  const facts = $derived(
    [
      t("mods.byAuthor", { author }),
      t("mods.downloads", { n: formatNumber(p.downloads, true) }),
      p.updated && formatRelative(p.updated),
    ]
      .filter(Boolean)
      .join(" · "),
  );
  /** What pressing the big button does. */
  const does = $derived(
    kind === "modpack"
      ? t("mods.installNewInstance")
      : target
        ? t("mods.installTo", { name: target.name })
        : t("mods.pickInstance"),
  );
</script>

<header>
  <FadePicture src={providerImg(p.provider, picture)} />
  <div class="shade"></div>
  <button class="icon-btn close" onclick={onclose} title={t("common.close")} aria-label={t("common.close")}
    ><Icon name="x" /></button
  >
  <div class="foot">
    {#if p.iconUrl}<img class="icon" src={providerImg(p.provider, p.iconUrl)} alt="" />{:else}<span
        class="icon"><Icon name="package" size={34} /></span
      >{/if}
    <div class="words" bind:clientWidth={width}>
      <BigName name={p.title} {width} height={9 * remPx()} />
      <p class="facts" title={facts}>{facts}</p>
    </div>
    <div class="actions">
      <button class="btn beside" onclick={() => openUrl(p.pageUrl)}
        ><Icon name="external" size={16} />{t("mods.openPage", { provider })}</button
      >
      {#if installed}
        <button class="btn beside" onclick={oninstall}
          ><Icon name="refresh" size={16} />{t("common.update")}</button
        >
        <span class="has"><Icon name="check" size={18} />{t("common.installed")}</span>
      {:else}
        <button
          class="btn primary xl"
          title={does}
          disabled={kind !== "modpack" && !target}
          onclick={oninstall}><Icon name="download" size={18} />{t("common.install")}</button
        >
      {/if}
    </div>
  </div>
</header>

<style>
  header {
    position: relative;
    flex: none;
    height: clamp(9.5rem, 32vh, 26rem);
    background: linear-gradient(
      120deg,
      color-mix(in srgb, var(--c-accent) 62%, #000),
      color-mix(in srgb, var(--c-accent) 14%, #14141c)
    );
    /* White in every theme: it stands on a shaded picture. */
    color: #fff;
    overflow: hidden;
  }
  .shade {
    position: absolute;
    inset: 0;
    background: linear-gradient(rgb(0 0 0 / 0.1) 20%, rgb(0 0 0 / 0.82));
  }
  /* The looks colour these buttons for the page; here they stand on a picture. */
  .close.close.close,
  .foot.foot.foot .btn:not(.primary) {
    border-color: transparent;
    background: rgb(0 0 0 / 0.5);
    color: #fff;
    box-shadow: none;
  }
  .close.close.close:hover,
  .foot.foot.foot .btn:not(.primary):hover {
    background: rgb(0 0 0 / 0.72);
  }
  .close {
    position: absolute;
    top: 0.8rem;
    right: 0.8rem;
    z-index: 1;
  }
  .foot {
    position: absolute;
    inset: auto var(--sp-5) var(--sp-4);
    display: flex;
    align-items: flex-end;
    gap: var(--sp-4);
  }
  .icon {
    flex: none;
    width: clamp(4rem, 12vh, 7.5rem);
    aspect-ratio: 1;
    border-radius: var(--r-lg);
    background: rgb(0 0 0 / 0.4);
    object-fit: cover;
    box-shadow: 0 6px 24px rgb(0 0 0 / 0.4);
  }
  span.icon {
    display: grid;
    place-items: center;
  }
  .words {
    flex: 1;
    min-width: 0;
  }
  .facts {
    margin: 0.2rem 0 0;
    overflow: hidden;
    color: rgb(255 255 255 / 0.86);
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .actions {
    display: flex;
    flex: none;
    align-items: center;
    gap: var(--sp-3);
  }
  .has {
    display: inline-flex;
    align-items: center;
    gap: 0.45rem;
    font-weight: 650;
    color: #6ee7a0;
  }
</style>
