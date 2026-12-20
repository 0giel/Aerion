<script lang="ts">
  // Settings → Data: connect Google Drive for world backups, and how they behave.
  import Icon from "./Icon.svelte";
  import Switch from "./Switch.svelte";
  import CloudWorlds from "./CloudWorlds.svelte";
  import { cloud } from "../stores/cloud.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { t } from "../i18n/index.svelte";

  $effect(() => {
    if (!cloud.status) void cloud.load();
  });
  const s = $derived(cloud.status);
  const KEEP = [3, 5, 10, 20];

  async function disconnect() {
    const ok = await dialogs.confirm({
      title: t("cloud.disconnectTitle"),
      text: t("cloud.disconnectText"),
      confirmLabel: t("cloud.disconnect"),
    });
    if (ok) await cloud.disconnect();
  }
</script>

{#if s?.available}
  <div class="field">
    <span class="label row gap-2"><Icon name="cloud" size={16} />{t("cloud.title")}</span>
    {#if cloud.connecting}
      <div class="row gap-2">
        <span class="spinner"></span><span class="grow small">{t("cloud.finishInBrowser")}</span>
        <button class="btn sm ghost" onclick={() => cloud.cancel()}>{t("common.cancel")}</button>
      </div>
    {:else if !s.connected}
      <div class="row">
        <button class="btn sm" onclick={() => cloud.connect()}
          ><Icon name="cloud" size={15} />{t("cloud.connect")}</button
        >
      </div>
      <span class="hint">{t("cloud.hint")}</span>
    {:else}
      <div class="row gap-2">
        <Icon name={s.needsReconnect ? "cloudSlash" : "cloudCheck"} size={16} />
        <span class="grow small truncate"
          >{s.email ? t("cloud.connectedAs", { email: s.email }) : t("cloud.connected")}</span
        >
        {#if s.needsReconnect}<button class="btn sm primary" onclick={() => cloud.connect()}
            >{t("cloud.reconnect")}</button
          >{/if}
        <button class="btn sm ghost" onclick={disconnect}>{t("cloud.disconnect")}</button>
      </div>
      {#if s.needsReconnect}<p class="ended small">{t("cloud.ended")}</p>{/if}
      <Switch
        label={t("cloud.autoUpload")}
        hint={t("cloud.autoUploadHint")}
        checked={s.autoUpload}
        onchange={(v) => cloud.setOptions(s.keep, v)}
      />
      <div class="row gap-2">
        <span class="small grow">{t("cloud.keep")}</span>
        <div class="segmented" role="group" aria-label={t("cloud.keep")}>
          {#each KEEP as n (n)}<button
              aria-pressed={s.keep === n}
              onclick={() => cloud.setOptions(n, s.autoUpload)}>{n}</button
            >{/each}
        </div>
      </div>
      <span class="hint">{t("cloud.pickHint")}</span>
      {#if !s.needsReconnect}<CloudWorlds />{/if}
    {/if}
  </div>
{/if}

<style>
  .ended {
    margin: 0;
    padding: 0.5rem 0.7rem;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-warning) 12%, transparent);
  }
</style>
