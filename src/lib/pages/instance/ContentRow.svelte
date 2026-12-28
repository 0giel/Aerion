<script lang="ts">
  // One installed mod or pack: its icon, what it does and a switch. A click puts the less used
  // things (version, web page, worlds, remove) in the place of the description, so nothing moves.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import Icon from "../../components/Icon.svelte";
  import RowCard from "./RowCard.svelte";
  import { providerImg, type ContentEntry, type UpdateInfo } from "../../api";
  import { flagForInstalled } from "../../flaggedMods";
  import { flagText } from "../../flaggedInstall";
  import { formatBytes, t } from "../../i18n/index.svelte";

  let {
    entry: e,
    icon,
    about,
    update,
    gameVersion,
    open,
    onopen,
    ontoggle,
    onupdate,
    onversions,
    onworlds,
    onremove,
  }: {
    entry: ContentEntry;
    /** For one without a picture of its own. */
    icon: string;
    /** What it is, in a sentence. */
    about: string | undefined;
    update: UpdateInfo | undefined;
    gameVersion: string;
    /** It shows what can be done with it instead of what it is. */
    open: boolean;
    onopen: () => void;
    ontoggle: () => void;
    onupdate: (u: UpdateInfo) => void;
    onversions: () => void;
    onworlds: () => void;
    onremove: () => void;
  } = $props();

  const flag = $derived(e.kind === "mod" ? flagForInstalled(e, gameVersion) : undefined);
  const version = $derived(e.versionNumber ?? e.fileName);
  const from = $derived(
    e.provider === "modrinth"
      ? "Modrinth"
      : e.provider === "curseforge"
        ? "CurseForge"
        : t("instance.content.local"),
  );
  const facts = $derived(`${version} · ${formatBytes(e.size)} · ${from}`);
</script>

<RowCard
  label={`${e.title}: ${t("instance.content.more")}`}
  hint={about ? `${about}\n${facts}` : facts}
  {open}
  {onopen}
  dim={!e.enabled}
>
  {#snippet picture()}
    {#if e.iconUrl}<img src={providerImg(e.provider ?? "modrinth", e.iconUrl)} alt="" loading="lazy" />
    {:else}<span><Icon name={icon} size={24} /></span>{/if}
  {/snippet}
  {#snippet title()}
    <strong class="truncate">{e.title}</strong>
    {#if e.dependency}<span class="badge">{t("instance.content.dependency")}</span>{/if}
    {#if flag}<span class="badge warning" title={flagText(flag)}
        ><Icon name="alert" size={11} />{t("flagged.badge")}</span
      >{/if}
    {#if e.pinned}<span class="badge" title={t("modVersions.pinHint")}
        ><Icon name="pin" size={11} />{t("modVersions.pinned")}</span
      >{/if}
  {/snippet}
  {#snippet line()}
    {#if open}
      <div class="do opens">
        {#if e.provider && e.projectId}
          <button class="btn sm" title={t("modVersions.change")} onclick={onversions}
            ><span class="truncate">{version}</span><Icon name="chevronDown" size={13} /></button
          >
        {/if}
        {#if e.kind === "dataPack"}
          <button class="btn sm" onclick={onworlds}
            ><Icon name="globe" size={14} />{t("instance.content.dataPackWorlds")}</button
          >
        {/if}
        {#if e.pageUrl}
          <button class="btn sm" onclick={() => openUrl(e.pageUrl ?? "")}
            ><Icon name="external" size={14} />{from}</button
          >
        {/if}
        <button class="btn sm remove" onclick={onremove}
          ><Icon name="trash" size={14} />{t("common.remove")}</button
        >
      </div>
    {:else}
      <span class="truncate">{about || facts}</span>
    {/if}
  {/snippet}
  {#snippet end()}
    {#if update}
      <button
        class="update"
        title={t("modVersions.updateTo", { version: update.version.versionNumber })}
        onclick={() => onupdate(update)}
        ><Icon name="arrowUp" size={13} /><span class="truncate">{update.version.versionNumber}</span></button
      >
    {/if}
    <button
      class="switch-mini"
      role="switch"
      aria-checked={e.enabled}
      aria-label={`${e.title}: ${t(e.enabled ? "instance.content.disable" : "instance.content.enable")}`}
      onclick={ontoggle}><span></span></button
    >
  {/snippet}
</RowCard>

<style>
  .do {
    display: flex;
    gap: 0.4rem;
    min-width: 0;
  }
  .do .btn {
    flex: 0 0 auto;
    min-height: 0;
    height: 1.75rem;
    padding: 0 0.6rem;
  }
  .do .btn:has(.truncate) {
    flex: 0 1 auto;
    min-width: 4rem;
  }
  .do .remove {
    color: var(--c-danger);
  }
  .update {
    display: inline-flex;
    align-items: center;
    gap: 0.25rem;
    max-width: 9rem;
    padding: 0.3rem 0.65rem;
    border: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-success) 15%, transparent);
    color: var(--c-success);
    font-size: 0.82rem;
    font-weight: 650;
    cursor: pointer;
  }
  .update:hover {
    background: color-mix(in srgb, var(--c-success) 26%, transparent);
  }
  .switch-mini {
    width: 2.6rem;
    height: 1.45rem;
    border-radius: 99px;
    border: 1px solid var(--c-border);
    background: var(--c-surface-3);
    cursor: pointer;
    transition: background var(--dur) var(--ease);
  }
  .switch-mini[aria-checked="true"] {
    background: var(--c-accent);
  }
  .switch-mini span {
    position: absolute;
    top: 50%;
    left: 0.16rem;
    width: 1.05rem;
    height: 1.05rem;
    border-radius: 50%;
    background: #fff;
    transform: translateY(-50%);
    transition: transform var(--dur) var(--ease);
  }
  .switch-mini[aria-checked="true"] span {
    transform: translate(1.12rem, -50%);
  }
</style>
