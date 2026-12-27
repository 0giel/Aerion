<script lang="ts">
  // The Google Drive under the list of worlds: the account, the room on it and how worlds are sent.
  import type { CloudSpace, CloudStatus } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import MoreMenu from "../../components/MoreMenu.svelte";
  import Toggle from "../../components/Toggle.svelte";
  import { formatBytes, t } from "../../i18n/index.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { disconnect } from "./connection";
  import type { CloudWorlds } from "./worlds.svelte";

  let { worlds, status: s }: { worlds: CloudWorlds; status: CloudStatus } = $props();

  const KEEP = [3, 5, 10, 20];
  const GB = 1 << 30;

  let space = $state.raw<CloudSpace | null>(null);
  $effect(() => {
    void worlds.copies;
    void cloud.space().then((found) => (space = found));
  });
  const limit = $derived(space?.limit ?? null);
  const free = $derived(space && limit !== null ? Math.max(0, limit - space.used) : null);
  /** Less than a gigabyte or a twentieth of the Drive is left. */
  const low = $derived(free !== null && limit !== null && (free < GB || free < limit / 20));
  const share = (bytes: number) => (limit ? Math.min(100, (bytes / limit) * 100) : 0);
  const mine = $derived(Math.min(worlds.size, space?.used ?? worlds.size));

  const more = $derived([
    ...(worlds.spare
      ? [
          {
            icon: "eraser",
            text: `${t("cloud.pruneAll")} · ${formatBytes(worlds.spare)}`,
            hint: t("cloud.pruneAllHint"),
            disabled: worlds.busy,
            run: () => worlds.prune(),
          },
        ]
      : []),
    { icon: "cloudSlash", text: t("cloud.disconnect"), run: disconnect },
  ]);
</script>

<section class="drive">
  <div class="line">
    <Icon name="cloudCheck" size={18} />
    <span class="grow truncate" title={s.email ?? undefined}>{s.email ?? t("cloud.connected")}</span>
    <MoreMenu items={more} />
  </div>
  <div class="line">
    {#if worlds.copies}<strong title={t("cloud.spaceAerion", { size: formatBytes(worlds.size) })}
        >{formatBytes(worlds.size)}</strong
      >{:else}<span class="spinner sm"></span>{/if}
    {#if limit !== null && free !== null}
      <span class="small muted right"
        >{t("cloud.spaceFree", { free: formatBytes(free), limit: formatBytes(limit) })}</span
      >
    {/if}
  </div>
  {#if space && limit !== null}
    <div class="room" class:low role="presentation">
      {#if mine}<span class="mine" style:width="{share(mine)}%"></span>{/if}
      <span class="others" style:width="{share(space.used - mine)}%"></span>
    </div>
  {/if}
  {#if low}
    <p class="small">{t("cloud.spaceFull")}</p>
  {/if}
  <div class="line" title={t("cloud.autoUploadHint")}>
    <span class="grow">{t("cloud.autoUpload")}</span>
    <Toggle
      label={t("cloud.autoUpload")}
      checked={s.autoUpload}
      onchange={(on) => cloud.setOptions(s.keep, on)}
    />
  </div>
  <div class="line">
    <span class="grow">{t("cloud.keep")}</span>
    <div class="segmented" role="group" aria-label={t("cloud.keep")}>
      {#each KEEP as n (n)}
        <button aria-pressed={s.keep === n} onclick={() => cloud.setOptions(n, s.autoUpload)}>{n}</button>
      {/each}
    </div>
  </div>
</section>

<style>
  .drive {
    display: grid;
    flex: none;
    gap: 0.55rem;
    padding: 0.8rem var(--sp-3);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    font-size: 0.92rem;
  }
  .line {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    min-width: 0;
  }
  .line > :global(.icon) {
    flex: none;
    color: var(--c-accent);
  }
  strong {
    color: var(--c-accent);
    font-size: 1.2rem;
    white-space: nowrap;
  }
  .right {
    margin-left: auto;
    text-align: right;
  }
  .room {
    display: flex;
    gap: 2px;
    height: 0.6rem;
    overflow: hidden;
    border-radius: 4px;
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
  }
  .mine {
    min-width: 3px;
    background: var(--c-accent);
  }
  .others {
    background: color-mix(in srgb, var(--c-text) 30%, transparent);
  }
  .low .others {
    background: var(--c-warning);
  }
  p {
    margin: 0;
    color: var(--c-warning);
  }
  .segmented button {
    padding: 0.25rem 0.6rem;
  }
</style>
