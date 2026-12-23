<script lang="ts">
  // Performance: the light mode and how many files download at once. One page of Settings.
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);
</script>

<section id="set-performance" class="card col gap-3">
  <h2>{t("settings.sections.performance")}</h2>
  <h3 class="set-sub">{t("settings.sub.lite")}</h3>
  <Switch
    label={t("lite.label")}
    hint={t("lite.hint")}
    checked={s.liteMode}
    onchange={(v) => save({ liteMode: v })}
  />
  <h3 class="set-sub">{t("settings.sub.downloads")}</h3>
  <div class="field">
    <label for="conc">{t("settings.concurrency")}: <strong>{s.downloadConcurrency}</strong></label>
    <input
      id="conc"
      type="range"
      min="1"
      max="32"
      value={s.downloadConcurrency}
      onchange={(e) => save({ downloadConcurrency: Number((e.target as HTMLInputElement).value) })}
    />
  </div>
</section>
