<script lang="ts">
  // General: language, Discord, what the launcher does after a game starts and on closing. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import { app } from "../../stores/app.svelte";
  import type { AfterLaunch, Settings } from "../../api";
  import { LOCALES, systemLocale, t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);

  const sysLang = LOCALES.find((l) => l.id === systemLocale())?.name ?? "";
</script>

<SetPage id="general">
  <SetGroup title={t("settings.sub.basics")}>
    <SetRow icon="globe" label={t("settings.language")} controlId="lang" reset={dflt("language")}>
      <select
        id="lang"
        class="select"
        value={s.language ?? ""}
        onchange={(e) => save({ language: (e.target as HTMLSelectElement).value || null })}
      >
        <option value="">{t("settings.languageSystem", { lang: sysLang })}</option>
        {#each LOCALES as l (l.id)}<option value={l.id}>{l.name}</option>{/each}
      </select>
    </SetRow>
    <SetSwitch
      icon="discord"
      label={t("presence.label")}
      hint={t("presence.hint")}
      checked={s.discordPresence}
      {...dflt("discordPresence")}
      onchange={(v) => save({ discordPresence: v })}
    />
  </SetGroup>
  <SetGroup title={t("settings.sub.afterLaunch")}>
    <SetRow icon="play" label={t("settings.afterLaunch")} controlId="after" reset={dflt("afterLaunch")}>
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
    </SetRow>
    <SetSwitch
      icon="terminal"
      label={t("settings.showConsole")}
      checked={s.showConsoleOnLaunch}
      {...dflt("showConsoleOnLaunch")}
      onchange={(v) => save({ showConsoleOnLaunch: v })}
    />
  </SetGroup>
  <SetGroup title={t("settings.sub.closing")}>
    <SetSwitch
      icon="x"
      label={t("settings.closeToTray")}
      checked={s.closeToTray}
      {...dflt("closeToTray")}
      onchange={(v) => save({ closeToTray: v })}
    />
  </SetGroup>
</SetPage>
