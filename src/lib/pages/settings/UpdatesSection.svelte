<script lang="ts">
  // Updates: the launcher's own, the Aerion mod's and the mods'. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { updates } from "../../stores/updates.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);
</script>

<SetPage id="updates">
  <SetGroup title={t("settings.sub.launcherUpd")}>
    {#snippet acts()}
      <button data-search-row class="btn sm" disabled={updates.checking} onclick={() => updates.check(true)}
        >{#if updates.checking}<span class="spinner"></span>{:else}<Icon name="refresh" size={14} />{/if}{t(
          "appUpdate.checkNow",
        )}</button
      >
    {/snippet}
    <SetSwitch
      icon="refresh"
      label={t("appUpdate.autoCheck")}
      checked={s.checkUpdates}
      {...dflt("checkUpdates")}
      onchange={(v) => save({ checkUpdates: v })}
    />
    <SetSwitch
      icon="download"
      label={t("appUpdate.background")}
      hint={t("appUpdate.backgroundHint")}
      checked={s.updateInBackground}
      {...dflt("updateInBackground")}
      onchange={(v) => save({ updateInBackground: v })}
    />
  </SetGroup>
  <SetGroup title={t("settings.sub.modsUpd")}>
    <SetSwitch
      icon="star"
      label={t("settings.aerionModUpdates")}
      hint={t("settings.aerionModUpdatesHint")}
      checked={s.aerionModUpdates}
      {...dflt("aerionModUpdates")}
      onchange={(v) => save({ aerionModUpdates: v })}
    />
    <SetSwitch
      icon="package"
      label={t("settings.checkModUpdates")}
      hint={t("settings.checkModUpdatesHint")}
      checked={s.checkModUpdates}
      {...dflt("checkModUpdates")}
      onchange={(v) => save({ checkModUpdates: v })}
    />
  </SetGroup>
</SetPage>
