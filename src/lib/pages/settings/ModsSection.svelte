<script lang="ts">
  // Mods: where mods come from, the CurseForge key. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetChoice from "./SetChoice.svelte";
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type ModSource, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";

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

<SetPage id="mods">
  <SetGroup>
    <SetChoice
      icon="search"
      label={t("settings.modSource")}
      reset={dflt("modSource")}
      items={[
        ["modrinth", "Modrinth"],
        ["curseforge", "CurseForge"],
        ["both", t("mods.sourceBoth")],
      ]}
      value={s.modSource}
      onpick={(v) => save({ modSource: v as ModSource })}
    />
    <SetRow
      icon="key"
      label={t("settings.cfKey")}
      hint={cfStatus?.fromEnv ? t("settings.cfKeyEnv") : t("settings.cfKeyHint")}
      controlId="cf-key"
    >
      {#if cfStatus?.configured}<span class="badge success">{t("settings.cfConfigured")}</span>{/if}
      {#snippet below()}
        {#if !cfStatus?.fromEnv}
          <div class="row">
            <input
              id="cf-key"
              class="input mono"
              type="password"
              autocomplete="off"
              bind:value={cfKey}
              placeholder="$2a$10$…"
            />
            <button class="btn" disabled={!cfKey.trim()} onclick={() => saveCf()}>{t("common.save")}</button>
            {#if cfStatus?.configured}<button class="btn danger" onclick={() => saveCf(true)}
                >{t("common.remove")}</button
              >{/if}
          </div>
        {/if}
        <button class="linkbtn" onclick={() => openUrl("https://console.curseforge.com/")}
          >console.curseforge.com</button
        >
      {/snippet}
    </SetRow>
  </SetGroup>
</SetPage>

<style>
  .linkbtn {
    align-self: flex-start;
    border: 0;
    padding: 0;
    background: none;
    color: var(--c-accent);
    cursor: pointer;
    font-size: 0.84rem;
  }
</style>
