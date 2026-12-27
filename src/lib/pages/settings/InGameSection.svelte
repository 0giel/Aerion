<script lang="ts">
  // In game: the Aerion mod's HUD and how the game's own screens look. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import Icon from "../../components/Icon.svelte";
  import { modVersionsText } from "../../aerionMod";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);

  /** The game's own screens: what of the launcher's theme they wear. */
  const LOOKS = [
    ["colors", "palette"],
    ["particles", "sparkles"],
    ["logo", "image"],
  ] as const;
</script>

<SetPage id="ingame" lead={t("settings.inGameHint", { versions: modVersionsText() })}>
  <SetGroup>
    <SetRow icon="sliders" label={t("settings.sub.hud")} wide>
      <button class="btn primary" onclick={() => router.go("hud")}
        ><Icon name="sliders" size={16} />{t("hudEditor.open")}</button
      >
    </SetRow>
  </SetGroup>
  <SetGroup title={t("settings.sub.gameLook")}>
    {#each LOOKS as [key, icon] (key)}
      <SetSwitch
        {icon}
        label={t(`settings.inGameOptions.${key}`)}
        checked={s.gameUi[key]}
        onchange={(v) => save({ gameUi: { [key]: v } })}
      />
    {/each}
  </SetGroup>
</SetPage>
