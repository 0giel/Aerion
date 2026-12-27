<script lang="ts">
  // "Your computer" at the bottom of Settings: system, processor, memory and graphics card, with
  // one button that copies it all (with the launcher's version) for a bug report.
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import { commands, type ComputerInfo } from "../../bindings";
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { t } from "../../i18n/index.svelte";

  let info = $state<ComputerInfo | null>(null);
  $effect(() => {
    commands
      .computerInfo()
      .then((i) => (info = i))
      .catch(() => {});
  });

  /** Memory in whole gigabytes, as on the box: the system always sees a little less than is fitted. */
  const memory = $derived(info ? t("settings.computer.gb", { n: Math.ceil(info.memoryMb / 1024) }) : "");
  const rows = $derived(
    info
      ? ([
          ["monitor", "system", info.system],
          ["cpu", "cpu", info.cpu ? `${info.cpu} · ${t("settings.computer.cores", { n: info.cores })}` : ""],
          ["database", "memory", memory],
          ["image", "gpu", info.gpu ?? ""],
        ].filter(([, , value]) => value) as [string, string, string][])
      : [],
  );

  function copy() {
    const lines = [
      `Aerion ${app.info?.version ?? ""}`,
      ...rows.map(([, key, value]) => `${t(`settings.computer.${key}`)}: ${value}`),
    ];
    navigator.clipboard
      .writeText(lines.join("\n"))
      .then(() => toasts.success(t("common.copied")))
      .catch(() => {});
  }
</script>

<SetGroup title={t("settings.computer.title")} hint={t("settings.computer.hint")}>
  {#snippet acts()}
    <button data-search-row class="btn sm" onclick={copy} disabled={!info}
      ><Icon name="copy" size={15} />{t("common.copy")}</button
    >
  {/snippet}
  {#each rows as [icon, key, value] (key)}
    <SetRow {icon} label={t(`settings.computer.${key}`)} hint={value} />
  {:else}
    <p class="small faint">{t("common.loading")}</p>
  {/each}
</SetGroup>
