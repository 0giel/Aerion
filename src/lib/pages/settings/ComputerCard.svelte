<script lang="ts">
  // "Your computer" at the bottom of Settings: system, processor, memory and graphics card, with
  // one button that copies it all (with the launcher's version) for a bug report.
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

<section id="set-computer" class="card col gap-3">
  <h2>{t("settings.computer.title")}</h2>
  <p class="small muted">{t("settings.computer.hint")}</p>
  <!-- One block, so the settings search shows the copy button with the rows it finds. -->
  <div class="col gap-3">
    {#if info}
      <dl class="rows">
        {#each rows as [icon, key, value] (key)}
          <div class="line">
            <dt class="small muted"><Icon name={icon} size={15} />{t(`settings.computer.${key}`)}</dt>
            <dd class="small selectable">{value}</dd>
          </div>
        {/each}
      </dl>
    {:else}
      <p class="small faint">{t("common.loading")}</p>
    {/if}
    <div class="row">
      <button class="btn small" onclick={copy} disabled={!info}
        ><Icon name="copy" size={15} />{t("common.copy")}</button
      >
    </div>
  </div>
</section>

<style>
  .rows {
    display: grid;
    gap: var(--sp-1);
    margin: 0;
  }
  .line {
    display: grid;
    grid-template-columns: 9rem 1fr;
    gap: var(--sp-2);
    align-items: center;
  }
  dt {
    display: flex;
    align-items: center;
    gap: 0.4rem;
  }
  dd {
    margin: 0;
    min-width: 0;
    overflow-wrap: anywhere;
  }
</style>
