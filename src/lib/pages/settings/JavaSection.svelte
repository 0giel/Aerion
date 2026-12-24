<script lang="ts">
  // Java: memory, automatic heap and GC, Java installs. One page of Settings.
  import Icon from "../../components/Icon.svelte";
  import Advanced from "../../components/Advanced.svelte";
  import Switch from "../../components/Switch.svelte";
  import MemorySlider from "../../components/MemorySlider.svelte";
  import { app } from "../../stores/app.svelte";
  import { commands, type JavaInstall, type JvmPreset, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { autoSummary } from "../../javaAuto";
  import type { AutoPlan } from "../../bindings";
  import { save } from "./save";
  import ResetButton from "./ResetButton.svelte";
  import { dflt } from "./defaults.svelte";

  const s = $derived(app.settings as Settings);
  let javas = $state.raw<JavaInstall[]>([]);
  let autoPlan = $state.raw<AutoPlan | null>(null);
  // Heap and GC picked from the computer (on unless switched off).
  const javaAuto = $derived(app.settings?.javaAuto !== false);
  const javaAutoSummary = (p: AutoPlan) => autoSummary(p, false);
  $effect(() => {
    commands
      .autoJavaPlan(null)
      .then((p) => (autoPlan = p))
      .catch(() => {});
  });
  $effect(() => {
    void detectJava();
  });

  async function detectJava() {
    javas = await commands.listJava().catch(() => []);
  }

  const majors = [8, 17, 21, 25];
</script>

<section id="set-java" class="card col gap-3">
  <h2>{t("settings.sections.java")}</h2>
  <Switch
    label={t("javaAuto.label")}
    hint={t("javaAuto.hint")}
    checked={javaAuto}
    {...dflt("javaAuto")}
    onchange={(v) => save({ javaAuto: v })}
  />
  {#if javaAuto && autoPlan}
    <div class="small muted">{javaAutoSummary(autoPlan)}</div>
  {/if}
  <div class="field">
    <div class="label-row">
      <span class="label">{t("settings.defaultMemory")}</span>
      <ResetButton {...dflt("maxMemoryMb")} />
    </div>
    <div class="segmented" role="group" aria-label={t("settings.defaultMemory")}>
      <button type="button" aria-pressed={s.maxMemoryMb === null} onclick={() => save({ maxMemoryMb: null })}
        >{t("instance.settings.memoryAuto", {
          mb: (javaAuto ? autoPlan?.maxMb : null) ?? app.info?.defaultMemoryMb ?? 4096,
        })}</button
      >
      <button
        type="button"
        aria-pressed={s.maxMemoryMb !== null}
        onclick={() => save({ maxMemoryMb: s.maxMemoryMb ?? app.info?.defaultMemoryMb ?? 4096 })}
        >{t("instance.settings.own")}</button
      >
    </div>
    <MemorySlider
      label={t("settings.defaultMemory")}
      value={s.maxMemoryMb ?? app.info?.defaultMemoryMb ?? 4096}
      onchange={(mb) => save({ maxMemoryMb: mb })}
    />
    <span class="hint">{t("memory.globalHint")}</span>
  </div>
  <Advanced hint={t("settings.javaAdvancedHint")}>
    <div class="field">
      <div class="label-row">
        <span class="label">{t("settings.jvmPreset")}</span>
        <ResetButton {...dflt("jvmPreset")} />
      </div>
      <div class="segmented" role="group">
        {#each ["standard", "performance", "lowMemory"] as p (p)}<button
            aria-pressed={s.jvmPreset === p}
            onclick={() => save({ jvmPreset: p as JvmPreset })}>{t(`instance.settings.presets.${p}`)}</button
          >{/each}
      </div>
      <span class="hint">{t(`instance.settings.presetHints.${s.jvmPreset}`)}</span>
    </div>
    <Switch
      label={t("settings.autoJava")}
      hint={t("settings.autoJavaHint")}
      checked={s.javaAutoInstall}
      {...dflt("javaAutoInstall")}
      onchange={(v) => save({ javaAutoInstall: v })}
    />
    <div class="field">
      <div class="row between">
        <span class="label">{t("settings.javaOverrides")}</span><button
          class="btn sm ghost"
          onclick={detectJava}><Icon name="refresh" size={14} />{t("settings.detectJava")}</button
        >
      </div>
      <span class="hint">{t("settings.javaOverridesHint")}</span>
      {#each majors as m (m)}
        <div class="row java-row">
          <span class="badge">Java {m}</span>
          <select
            class="select"
            value={s.javaOverrides[String(m)] ?? ""}
            onchange={(e) => {
              const v = (e.target as HTMLSelectElement).value;
              const next = { ...s.javaOverrides };
              if (v) next[String(m)] = v;
              else delete next[String(m)];
              save({ javaOverrides: next });
            }}
          >
            <option value="">{t("common.auto")}</option>
            {#each javas.filter((j) => j.major === m) as j (j.path)}<option value={j.path}
                >{j.version} · {j.vendor ?? j.source} · {j.path}</option
              >{/each}
          </select>
        </div>
      {/each}
    </div>
  </Advanced>
</section>

<style>
  .java-row .badge {
    min-width: 4.6rem;
    justify-content: center;
  }
</style>
