<script lang="ts">
  // Java: memory, automatic heap and GC, Java installs. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import SetChoice from "./SetChoice.svelte";
  import Icon from "../../components/Icon.svelte";
  import MemorySlider from "../../components/MemorySlider.svelte";
  import { app } from "../../stores/app.svelte";
  import { commands, type JavaInstall, type JvmPreset, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { autoSummary } from "../../javaAuto";
  import type { AutoPlan } from "../../bindings";
  import { save } from "./save";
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

<SetPage id="java">
  <SetGroup>
    <SetSwitch
      icon="sparkles"
      label={t("javaAuto.label")}
      hint={[t("javaAuto.hint"), javaAuto && autoPlan ? javaAutoSummary(autoPlan) : ""].join(" ").trim()}
      checked={javaAuto}
      {...dflt("javaAuto")}
      onchange={(v) => save({ javaAuto: v })}
    />
    <SetChoice
      icon="database"
      label={t("settings.defaultMemory")}
      hint={t("memory.globalHint")}
      reset={dflt("maxMemoryMb")}
      items={[
        [
          "auto",
          t("instance.settings.memoryAuto", {
            mb: (javaAuto ? autoPlan?.maxMb : null) ?? app.info?.defaultMemoryMb ?? 4096,
          }),
        ],
        ["own", t("instance.settings.own")],
      ]}
      value={s.maxMemoryMb === null ? "auto" : "own"}
      onpick={(v) =>
        save({
          maxMemoryMb: v === "auto" ? null : (s.maxMemoryMb ?? app.info?.defaultMemoryMb ?? 4096),
        })}
    >
      {#snippet below()}
        <MemorySlider
          label={t("settings.defaultMemory")}
          value={s.maxMemoryMb ?? app.info?.defaultMemoryMb ?? 4096}
          onchange={(mb) => save({ maxMemoryMb: mb })}
        />
      {/snippet}
    </SetChoice>
  </SetGroup>
  <SetGroup fold title={t("common.advanced")} hint={t("settings.javaAdvancedHint")}>
    <SetChoice
      icon="cpu"
      label={t("settings.jvmPreset")}
      hint={t(`instance.settings.presetHints.${s.jvmPreset}`)}
      reset={dflt("jvmPreset")}
      items={["standard", "performance", "lowMemory"].map((p) => [p, t(`instance.settings.presets.${p}`)])}
      value={s.jvmPreset}
      onpick={(v) => save({ jvmPreset: v as JvmPreset })}
    />
    <SetSwitch
      icon="download"
      label={t("settings.autoJava")}
      hint={t("settings.autoJavaHint")}
      checked={s.javaAutoInstall}
      {...dflt("javaAutoInstall")}
      onchange={(v) => save({ javaAutoInstall: v })}
    />
    <SetRow icon="coffee" label={t("settings.javaOverrides")} hint={t("settings.javaOverridesHint")} wide>
      <button class="btn sm" onclick={detectJava}
        ><Icon name="refresh" size={14} />{t("settings.detectJava")}</button
      >
      {#snippet below()}
        <div class="versions">
          {#each majors as m (m)}
            <div class="row">
              <span class="badge">Java {m}</span>
              <select
                class="select"
                aria-label="Java {m}"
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
      {/snippet}
    </SetRow>
  </SetGroup>
</SetPage>

<style>
  .versions {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 26rem), 1fr));
    gap: var(--sp-2) var(--sp-4);
  }
  .versions .badge {
    flex: none;
    min-width: 4.6rem;
    justify-content: center;
  }
  .versions .select {
    flex: 1;
    min-width: 0;
  }
</style>
