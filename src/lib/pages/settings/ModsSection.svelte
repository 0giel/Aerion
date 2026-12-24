<script lang="ts">
  // Mods: where mods come from, the CurseForge key. One page of Settings.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type ModSource, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";
  import ResetButton from "./ResetButton.svelte";

  const s = $derived(app.settings as Settings);
  let cfKey = $state("");
  let cfStatus = $state<{ configured: boolean; fromEnv: boolean } | null>(null);
  $effect(() => {
    commands
      .curseforgeStatus()
      .then((v) => (cfStatus = v))
      .catch(() => {});
  });

  async function saveCf(remove = false) {
    try {
      cfStatus = await commands.setCurseforgeKey(remove ? null : cfKey);
      cfKey = "";
      toasts.success(remove ? t("settings.cfKeyRemoved") : t("settings.cfKeySaved"));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
</script>

<section id="set-mods" class="card col gap-3">
  <h2>{t("settings.sections.mods")}</h2>
  <div class="field">
    <div class="label-row">
      <span class="label">{t("settings.modSource")}</span>
      <ResetButton {...dflt("modSource")} />
    </div>
    <div class="segmented" role="group">
      {#each [["modrinth", "Modrinth"], ["curseforge", "CurseForge"], ["both", t("mods.sourceBoth")]] as [v, l] (v)}<button
          aria-pressed={s.modSource === v}
          onclick={() => save({ modSource: v as ModSource })}>{l}</button
        >{/each}
    </div>
  </div>
  <div class="field">
    <span class="label"
      >{t("settings.cfKey")}
      {#if cfStatus?.configured}<span class="badge success">{t("settings.cfConfigured")}</span>{/if}</span
    >
    {#if cfStatus?.fromEnv}
      <span class="hint">{t("settings.cfKeyEnv")}</span>
    {:else}
      <div class="row">
        <input
          class="input mono"
          type="password"
          autocomplete="off"
          bind:value={cfKey}
          placeholder="$2a$10$…"
          aria-label={t("settings.cfKey")}
        />
        <button class="btn primary" disabled={!cfKey.trim()} onclick={() => saveCf()}
          >{t("common.save")}</button
        >
        {#if cfStatus?.configured}<button class="btn danger" onclick={() => saveCf(true)}
            >{t("common.remove")}</button
          >{/if}
      </div>
    {/if}
    <span class="hint"
      >{t("settings.cfKeyHint")}
      <button class="linkbtn" onclick={() => openUrl("https://console.curseforge.com/")}
        >console.curseforge.com</button
      ></span
    >
  </div>
</section>

<style>
  .linkbtn {
    border: 0;
    padding: 0;
    background: none;
    color: var(--c-accent);
    cursor: pointer;
    font-size: inherit;
  }
</style>
