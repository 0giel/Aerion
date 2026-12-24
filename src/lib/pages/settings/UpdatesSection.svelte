<script lang="ts">
  // Updates: the launcher's own, the Aerion mod's and the mods'. One page of Settings.
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import { updates } from "../../stores/updates.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);
</script>

<section id="set-updates" class="card col gap-3">
  <h2>{t("settings.sections.updates")}</h2>
  <h3 class="set-sub">{t("settings.sub.launcherUpd")}</h3>
  <div class="row wrap gap-2">
    <div class="grow">
      <Switch
        label={t("appUpdate.autoCheck")}
        checked={s.checkUpdates}
        {...dflt("checkUpdates")}
        onchange={(v) => save({ checkUpdates: v })}
      />
    </div>
    <button class="btn sm" disabled={updates.checking} onclick={() => updates.check(true)}
      >{#if updates.checking}<span class="spinner"></span>{:else}<Icon name="refresh" size={14} />{/if}{t(
        "appUpdate.checkNow",
      )}</button
    >
  </div>
  <Switch
    label={t("appUpdate.background")}
    hint={t("appUpdate.backgroundHint")}
    checked={s.updateInBackground}
    {...dflt("updateInBackground")}
    onchange={(v) => save({ updateInBackground: v })}
  />
  <h3 class="set-sub">{t("settings.sub.modsUpd")}</h3>
  <Switch
    label={t("settings.aerionModUpdates")}
    hint={t("settings.aerionModUpdatesHint")}
    checked={s.aerionModUpdates}
    {...dflt("aerionModUpdates")}
    onchange={(v) => save({ aerionModUpdates: v })}
  />
  <Switch
    label={t("settings.checkModUpdates")}
    hint={t("settings.checkModUpdatesHint")}
    checked={s.checkModUpdates}
    {...dflt("checkModUpdates")}
    onchange={(v) => save({ checkModUpdates: v })}
  />
</section>
