<script lang="ts">
  // Data: export and import everything, the data folder, disk use, Google Drive. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import { open as openDialog, save as saveDialog } from "@tauri-apps/plugin-dialog";
  import StorageCard from "../../components/StorageCard.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { router } from "../../stores/router.svelte";
  import Icon from "../../components/Icon.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  $effect(() => {
    if (!cloud.status) void cloud.load();
  });

  // Everything (settings, themes, skins, HUD, shared game settings) to or from one file.
  async function exportAll() {
    const day = new Date().toISOString().slice(0, 10);
    const dest = await saveDialog({
      defaultPath: `aerion-settings-${day}.aerion`,
      filters: [{ name: "Aerion", extensions: ["aerion"] }],
    });
    if (!dest) return;
    try {
      const r = await commands.exportSettings(dest);
      toasts.success(t("settings.transfer.exported", { n: r.files + 1 }));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
  async function importAll() {
    const src = await openDialog({
      multiple: false,
      filters: [{ name: "Aerion", extensions: ["aerion", "zip"] }],
    });
    if (typeof src !== "string") return;
    const ok = await dialogs.confirm({
      title: t("settings.transfer.importTitle"),
      text: t("settings.transfer.importText"),
      confirmLabel: t("settings.transfer.import"),
    });
    if (!ok) return;
    try {
      const r = await commands.importSettings(src);
      app.applySettings(r.settings);
      proxy = r.settings.proxy ?? "";
      clientId = r.settings.msaClientId ?? "";
      toasts.success(t("settings.transfer.imported", { themes: r.summary.themes, skins: r.summary.skins }));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function chooseDataDir() {
    const dir = await openDialog({ directory: true, multiple: false });
    if (typeof dir === "string") {
      await save({ dataDir: dir });
      toasts.info(t("common.restartRequired"));
    }
  }

  // eslint-disable-next-line no-useless-assignment -- bindable props: the Settings page reads them
  let { proxy = $bindable(), clientId = $bindable() }: { proxy: string; clientId: string } = $props();
</script>

<SetPage id="data">
  <SetGroup title={t("settings.sub.folders")}>
    {#snippet acts()}
      <button data-search-row class="btn sm" onclick={() => commands.openFolder({ kind: "logs" })}
        ><Icon name="terminal" size={15} />{t("settings.openLogs")}</button
      >
    {/snippet}
    <SetRow icon="folder" label={t("settings.dataDir")} hint={t("settings.dataDirHint")}>
      <button class="btn" onclick={chooseDataDir}>{t("common.browse")}</button>
      {@render openFolder("data")}
      {#snippet below()}
        <code class="path selectable">{app.info?.dataDir}</code>
        {#if app.info?.syncedBy}
          <p class="synced row gap-2">
            <Icon name="alert" size={16} /><span>{t("settings.synced", { service: app.info.syncedBy })}</span>
          </p>
        {/if}
      {/snippet}
    </SetRow>
    <SetRow icon="hardDrive" label={t("settings.rootDir")}>
      {#if app.info?.portable}<span class="badge accent">{t("settings.portable")}</span>{/if}
      {@render openFolder("root")}
      {#snippet below()}<code class="path selectable">{app.info?.rootDir}</code>{/snippet}
    </SetRow>
  </SetGroup>
  <SetGroup title={t("settings.sub.transfer")}>
    <SetRow icon="package" label={t("settings.transfer.label")} hint={t("settings.transfer.hint")}>
      <button class="btn sm" onclick={exportAll}
        ><Icon name="upload" size={15} />{t("settings.transfer.export")}</button
      ><button class="btn sm" onclick={importAll}
        ><Icon name="download" size={15} />{t("settings.transfer.import")}</button
      >
    </SetRow>
    {#if cloud.status?.available}
      <SetRow
        icon="cloud"
        label={t("cloud.title")}
        hint={cloud.status.connected
          ? cloud.status.email
            ? t("cloud.connectedAs", { email: cloud.status.email })
            : t("cloud.connected")
          : t("cloud.notConnected")}
      >
        <button class="btn sm" onclick={() => router.go("cloud")}
          ><Icon name="cloud" size={15} />{t("cloud.manage")}</button
        >
      </SetRow>
    {/if}
  </SetGroup>
  <SetGroup>
    <StorageCard />
  </SetGroup>
</SetPage>

{#snippet openFolder(kind: "data" | "root")}
  <button
    class="icon-btn"
    aria-label={t("common.openFolder")}
    title={t("common.openFolder")}
    onclick={() => commands.openFolder({ kind })}><Icon name="folder" /></button
  >
{/snippet}

<style>
  .path {
    font-family: var(--font-mono);
    font-size: 0.85rem;
    padding: 0.45rem 0.7rem;
    border-radius: var(--r-md);
    background: var(--c-hover);
    overflow-wrap: anywhere;
  }
  .synced {
    margin: 0.25rem 0 0;
    padding: 0.5rem 0.7rem;
    align-items: flex-start;
    border-radius: var(--r-sm);
    font-size: 0.85rem;
    background: color-mix(in srgb, var(--c-warning) 12%, transparent);
  }
  .synced :global(.icon) {
    color: var(--c-warning);
    margin-top: 0.1rem;
  }
</style>
