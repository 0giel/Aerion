<script lang="ts">
  // In game: the Aerion mod's HUD and how the game's own screens look. One page of Settings.
  import Icon from "../../components/Icon.svelte";
  import Switch from "../../components/Switch.svelte";
  import { modVersionsText } from "../../aerionMod";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);
</script>

<section id="set-ingame" class="card col gap-3">
  <h2>{t("settings.sections.ingame")}</h2>
  <span class="small muted">{t("settings.inGameHint", { versions: modVersionsText() })}</span>
  <h3 class="set-sub">{t("settings.sub.hud")}</h3>
  <div class="row wrap gap-2">
    <button class="btn sm primary" onclick={() => router.go("hud")}
      ><Icon name="sliders" size={15} />{t("hudEditor.open")}</button
    >
  </div>
  <h3 class="set-sub">{t("settings.sub.gameLook")}</h3>
  {#each ["colors", "particles", "logo"] as const as key (key)}
    <Switch
      label={t(`settings.inGameOptions.${key}`)}
      checked={s.gameUi[key]}
      onchange={(v) => save({ gameUi: { [key]: v } })}
    />
  {/each}
</section>
