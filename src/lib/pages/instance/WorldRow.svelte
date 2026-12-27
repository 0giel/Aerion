<script lang="ts">
  // One world: how it looked last, Play right into it, and its copies when the row is open.
  import Icon from "../../components/Icon.svelte";
  import CloudCopyList from "../../components/CloudCopyList.svelte";
  import CopyList from "./CopyList.svelte";
  import RowCard from "./RowCard.svelte";
  import type { Worlds } from "./worlds.svelte";
  import { worldIconUrl, type Instance } from "../../api";
  import type { WorldInfo } from "../../bindings";
  import { app } from "../../stores/app.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { places } from "../../stores/places.svelte";
  import { formatBytes, formatRelative, t } from "../../i18n/index.svelte";

  let {
    inst,
    worlds,
    world: w,
    open,
    onopen,
  }: { inst: Instance; worlds: Worlds; world: WorldInfo; open: boolean; onopen: () => void } = $props();

  const place = $derived(places.of(inst.id).find((p) => p.kind === "world" && p.key === w.folder));
  /** Taken by the mod; without it there is only the game's own small icon. */
  const view = $derived(place?.view ? places.picture(inst, place, true) : undefined);
  const copies = $derived(worlds.copiesOf(w));
  const inCloud = $derived(worlds.cloudCopiesOf(w));
  const kept = $derived(cloud.ready && worlds.keptInCloud(w));
  const sync = $derived(worlds.syncLook(w));
  const backingUp = $derived(worlds.busy === `b:${w.folder}`);
  const n = $derived(copies.length + inCloud.length);
</script>

<RowCard big label={`${w.name}: ${t("instance.worlds.copies", { n })}`} hint={w.folder} {open} {onopen}>
  {#snippet picture()}
    {#if view}<img src={view} alt="" loading="lazy" decoding="async" />
    {:else if w.hasIcon}<img class="tiny" src={worldIconUrl(inst.id, w.folder)} alt="" loading="lazy" />
    {:else}<span><Icon name="globe" size={28} /></span>{/if}
  {/snippet}
  {#snippet title()}
    <strong class="truncate">{w.name}</strong>
    {#if kept}<span class="sync {sync.tone}" title={sync.label}><Icon name={sync.icon} size={16} /></span
      >{/if}
  {/snippet}
  {#snippet line()}
    <div class="col about">
      <span class="truncate">{formatRelative(w.lastPlayed)} · {formatBytes(w.sizeBytes)}</span>
      <span class="copies" class:open
        ><Icon name="chevronDown" size={13} />{t("instance.worlds.copies", { n })}</span
      >
    </div>
  {/snippet}
  {#snippet end()}
    <div class="acts">
      {#if cloud.ready}
        <button
          class="icon-btn"
          aria-pressed={kept}
          aria-label={t("instance.worlds.cloudToggle")}
          title={kept ? `${t("instance.worlds.cloudOn")} · ${sync.label}` : t("instance.worlds.cloudOff")}
          onclick={() => worlds.toggleCloud(w)}
          ><Icon name={kept ? "cloud" : "cloudSlash"} size={18} /></button
        >
      {/if}
      <button
        class="icon-btn"
        disabled={!!worlds.busy}
        title={t("instance.worlds.backup")}
        aria-label={`${w.name}: ${t("instance.worlds.backup")}`}
        onclick={() => worlds.backup(w)}
        >{#if backingUp}<span class="spinner sm"></span>{:else}<Icon name="download" size={18} />{/if}</button
      >
      <button
        class="btn"
        disabled={app.isBusy(inst.id)}
        title={t("instancePanel.playHere", { name: w.name })}
        onclick={() => app.launch(inst.id, { world: w.folder })}
        ><Icon name="play" size={16} />{t("common.play")}</button
      >
    </div>
  {/snippet}
  {#snippet below()}
    <div class="col gap-2">
      {#if copies.length}
        <CopyList
          copies={copies.map((b) => ({
            key: b.file,
            text: `${formatRelative(b.created)} · ${formatBytes(b.sizeBytes)}`,
            auto: b.auto,
            restore: () => worlds.restore(b),
            remove: () => worlds.remove(b),
          }))}
          action={t("instance.worlds.restore")}
          busy={!!worlds.busy}
          running={!!app.running[inst.id]}
        />
      {/if}
      {#if inCloud.length}
        <CloudCopyList copies={inCloud} target={inst.id} limit={1} onchange={() => void worlds.loadCloud()} />
      {/if}
      {#if !n}<span class="small muted">{t("instance.worlds.noCopies")}</span>{/if}
      <div class="row wrap gap-2">
        <button class="btn sm" disabled={!!worlds.busy} onclick={() => worlds.backup(w)}
          ><Icon name="download" size={14} />{t("instance.worlds.backup")}</button
        >
        {#if kept}
          <button
            class="btn sm"
            disabled={worlds.uploading(w)}
            title={t("instance.worlds.cloudSendHint")}
            onclick={() => worlds.upload(w)}
            >{#if worlds.uploading(w)}<span class="spinner sm"></span>{:else}<Icon
                name="cloudUp"
                size={14}
              />{/if}{t("instance.worlds.cloudSend")}</button
          >
          <span class="small {sync.tone}">{sync.label}</span>
        {/if}
      </div>
    </div>
  {/snippet}
</RowCard>

<style>
  .about {
    gap: 0.15rem;
    min-width: 0;
  }
  .copies {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
  .copies :global(svg) {
    transition: transform var(--dur) var(--ease);
  }
  .copies.open :global(svg) {
    transform: rotate(180deg);
  }
  .acts {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
  }
  .sync {
    display: grid;
  }
  .ok {
    color: var(--c-success);
  }
  .warn {
    color: var(--c-warning);
  }
  .busy {
    color: var(--c-accent);
  }
</style>
