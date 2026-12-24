<script lang="ts">
  // General: language, Discord, what the launcher does after a game starts and on closing. One page of Settings.
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import type { AfterLaunch, Settings } from "../../api";
  import { LOCALES, systemLocale, t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import ResetButton from "./ResetButton.svelte";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);

  const sysLang = LOCALES.find((l) => l.id === systemLocale())?.name ?? "";
</script>

<section id="set-general" class="card col gap-3">
  <h2>{t("settings.sections.general")}</h2>
  <h3 class="set-sub">{t("settings.sub.basics")}</h3>
  <div class="field inline">
    <label for="lang">{t("settings.language")}</label>
    <ResetButton {...dflt("language")} />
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
  <Switch
    label={t("presence.label")}
    hint={t("presence.hint")}
    checked={s.discordPresence}
    {...dflt("discordPresence")}
    onchange={(v) => save({ discordPresence: v })}
  />
  <h3 class="set-sub">{t("settings.sub.afterLaunch")}</h3>
  <div class="field inline">
    <label for="after">{t("settings.afterLaunch")}</label>
    <ResetButton {...dflt("afterLaunch")} />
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
    label={t("settings.showConsole")}
    checked={s.showConsoleOnLaunch}
    {...dflt("showConsoleOnLaunch")}
    onchange={(v) => save({ showConsoleOnLaunch: v })}
  />
  <h3 class="set-sub">{t("settings.sub.closing")}</h3>
  <Switch
    label={t("settings.closeToTray")}
    checked={s.closeToTray}
    {...dflt("closeToTray")}
    onchange={(v) => save({ closeToTray: v })}
  />
</section>
