<script lang="ts">
  // General: language, what the launcher does after a game starts, updates. One section of the Settings page.
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import { updates } from "../../stores/updates.svelte";
  import type { AfterLaunch, Settings } from "../../api";
  import { LOCALES, systemLocale, t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);

  const sysLang = LOCALES.find((l) => l.id === systemLocale())?.name ?? "";
</script>

<section id="set-general" class="card col gap-3">
  <h2>{t("settings.sections.general")}</h2>
  <div class="field">
    <label for="lang">{t("settings.language")}</label>
    <select
      id="lang"
      class="select"
      value={s.language ?? ""}
      onchange={(e) => save({ language: (e.target as HTMLSelectElement).value || null })}
    >
      <option value="">{t("settings.languageSystem", { lang: sysLang })}</option>
      {#each LOCALES as l (l.id)}<option value={l.id}>{l.name}</option>{/each}
    </select>
  </div>
  <div class="field">
    <label for="after">{t("settings.afterLaunch")}</label>
    <select
      id="after"
      class="select"
      value={s.afterLaunch}
      onchange={(e) => save({ afterLaunch: (e.target as HTMLSelectElement).value as AfterLaunch })}
    >
      {#each ["keep", "minimize", "hide", "close"] as a (a)}<option value={a}
          >{t(`settings.afterLaunchOptions.${a}`)}</option
        >{/each}
    </select>
  </div>
  <Switch
    label={t("settings.closeToTray")}
    checked={s.closeToTray}
    onchange={(v) => save({ closeToTray: v })}
  />
  <Switch
    label={t("settings.showConsole")}
    checked={s.showConsoleOnLaunch}
    onchange={(v) => save({ showConsoleOnLaunch: v })}
  />
  <Switch
    label={t("appUpdate.background")}
    hint={t("appUpdate.backgroundHint")}
    checked={s.updateInBackground}
    onchange={(v) => save({ updateInBackground: v })}
  />
  <Switch
    label={t("settings.aerionModUpdates")}
    hint={t("settings.aerionModUpdatesHint")}
    checked={s.aerionModUpdates}
    onchange={(v) => save({ aerionModUpdates: v })}
  />
  <div class="row wrap gap-2">
    <div class="grow">
      <Switch
        label={t("appUpdate.autoCheck")}
        checked={s.checkUpdates}
        onchange={(v) => save({ checkUpdates: v })}
      />
    </div>
    <button class="btn sm" disabled={updates.checking} onclick={() => updates.check(true)}
      >{#if updates.checking}<span class="spinner"></span>{:else}<Icon name="refresh" size={14} />{/if}{t(
        "appUpdate.checkNow",
      )}</button
    >
  </div>
</section>
