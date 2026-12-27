<script lang="ts">
  // Performance: the light mode and how many files download at once. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import { app } from "../../stores/app.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);
</script>

<SetPage id="performance">
  <SetGroup>
    <SetSwitch
      icon="power"
      label={t("lite.label")}
      hint={t("lite.hint")}
      checked={s.liteMode}
      {...dflt("liteMode")}
      onchange={(v) => save({ liteMode: v })}
    />
    <SetRow
      icon="download"
      label={t("settings.concurrency")}
      controlId="conc"
      reset={dflt("downloadConcurrency")}
    >
      <strong class="count">{s.downloadConcurrency}</strong>
      {#snippet below()}
        <input
          id="conc"
          type="range"
          min="1"
          max="32"
          value={s.downloadConcurrency}
          onchange={(e) => save({ downloadConcurrency: Number((e.target as HTMLInputElement).value) })}
        />
      {/snippet}
    </SetRow>
  </SetGroup>
</SetPage>

<style>
  .count {
    font-size: 1.3rem;
    font-variant-numeric: tabular-nums;
  }
</style>
