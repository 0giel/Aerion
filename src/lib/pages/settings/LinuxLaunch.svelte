<script lang="ts">
  // Settings → Game on Linux: GameMode, MangoHud and (on computers with two graphics cards) the
  // stronger card, as switches. A program that isn't installed shows how to get it instead.
  // What they add to the launch is in `launcher_core::game::linux_tools`.
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import { commands, type LinuxLaunch, type LinuxTools, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);
  const linux = $derived(app.info?.os === "linux");

  let tools = $state<LinuxTools | null>(null);
  $effect(() => {
    if (!linux) return;
    commands
      .linuxTools()
      .then((found) => (tools = found))
      .catch(() => {});
  });

  function set(patch: Partial<LinuxLaunch>) {
    void save({ linuxLaunch: { ...s.linuxLaunch, ...patch } });
  }

  /** The switch's hint: what it does, or how to install it when it is missing. */
  function hint(key: "gamemode" | "mangohud", found: boolean) {
    return found
      ? t(`settings.linux.${key}Hint`)
      : t("settings.linux.missing", { cmd: `sudo apt install ${key}` });
  }
</script>

{#if linux && tools}
  <div class="field">
    <span class="label">{t("settings.linux.title")}</span>
    <span class="hint">{t("settings.linux.hint")}</span>
    <div class="col">
      <Switch
        label="GameMode"
        hint={hint("gamemode", !!tools.gamemode)}
        checked={s.linuxLaunch.gamemode && !!tools.gamemode}
        disabled={!tools.gamemode}
        onchange={(v) => set({ gamemode: v })}
      />
      <Switch
        label="MangoHud"
        hint={hint("mangohud", !!tools.mangohud)}
        checked={s.linuxLaunch.mangohud && !!tools.mangohud}
        disabled={!tools.mangohud}
        onchange={(v) => set({ mangohud: v })}
      />
      {#if tools.secondGpu}
        <Switch
          label={t("settings.linux.gpu")}
          hint={t("settings.linux.gpuHint")}
          checked={s.linuxLaunch.dedicatedGpu}
          onchange={(v) => set({ dedicatedGpu: v })}
        />
      {/if}
    </div>
  </div>
{/if}
