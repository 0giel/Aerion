<script lang="ts">
  // Game: defaults for every instance, shared game options and keys. One page of Settings.
  import Icon from "../../components/Icon.svelte";
  import Advanced from "../../components/Advanced.svelte";
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { commands, errorMessage, type Instance, type Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";
  import { dflt } from "./defaults.svelte";
  import LinuxLaunch from "./LinuxLaunch.svelte";

  const s = $derived(app.settings as Settings);

  let optionsTemplate = $state.raw<{ source: string; savedAt: number } | null>(null);
  $effect(() => {
    commands
      .optionsTemplate()
      .then((tpl) => (optionsTemplate = tpl))
      .catch(() => {});
  });
  async function clearTemplate() {
    try {
      await commands.clearOptionsTemplate();
      optionsTemplate = null;
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  // Which instances use the shared settings, all in one place: a main instance left out keeps
  // its keys to itself, and new instances start from the shared ones (the owner's keys "didn't
  // pass between instances" twice). The last played first.
  const byPlayed = $derived([...app.instances].sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0)));
  // Bumped to redraw a switch whose change was cancelled.
  let shareRedraw = $state(0);
  async function setShared(inst: Instance, on: boolean) {
    try {
      let keepMine = false;
      // Joining: keep this instance's keys and video, or take the shared ones (as in its settings).
      if (on && (await commands.sharedOptionsDiffer(inst.id))) {
        const pick = await dialogs.choose({
          title: t("instance.settings.joinShared.title"),
          text: t("settings.joinSharedText", { name: inst.name }),
          confirmLabel: t("instance.settings.joinShared.mine"),
          cancelLabel: t("instance.settings.joinShared.shared"),
        });
        if (pick === null) {
          shareRedraw++;
          return;
        }
        keepMine = pick === "confirm";
      }
      await commands.setInstanceSharedOptions(inst.id, on, keepMine);
      await app.refreshInstances();
    } catch (e) {
      shareRedraw++;
      toasts.error(errorMessage(e));
    }
  }

  // Game defaults are edited as text and saved when a field loses focus.
  const lines = (v: string) =>
    v
      .split("\n")
      .map((x) => x.trim())
      .filter(Boolean);
  const envToText = (env: Record<string, string>) =>
    Object.entries(env)
      .map(([k, v]) => `${k}=${v}`)
      .join("\n");
  function textToEnv(v: string): Record<string, string> {
    const env: Record<string, string> = {};
    for (const line of lines(v)) {
      const i = line.indexOf("=");
      if (i > 0) env[line.slice(0, i).trim()] = line.slice(i + 1);
    }
    return env;
  }

  // eslint-disable-next-line no-useless-assignment -- bindable props: the Settings page reads them
  let { sharedKeysOpen = $bindable() }: { sharedKeysOpen: boolean } = $props();
</script>

<section id="set-game" class="card col gap-3">
  <h2>{t("settings.sections.game")}</h2>
  <span class="hint">{t("settings.gameHint")}</span>
  <div class="field">
    <span class="label">{t("settings.sharedOptions")}</span>
    <span class="hint">{t("settings.sharedOptionsHint")}</span>
    {#if byPlayed.length}
      <div class="shared-list col">
        {#key shareRedraw}
          {#each byPlayed as inst (inst.id)}
            <Switch
              label={inst.name}
              hint={app.running[inst.id] !== undefined
                ? t("settings.sharedRunning")
                : inst.sharedOptions
                  ? t("settings.sharedOn", { version: inst.gameVersion })
                  : t("settings.sharedOff", { version: inst.gameVersion })}
              checked={inst.sharedOptions}
              disabled={app.running[inst.id] !== undefined}
              onchange={(v) => setShared(inst, v)}
            />
          {/each}
        {/key}
      </div>
    {/if}
    <div class="row">
      <button class="btn" onclick={() => (sharedKeysOpen = true)}
        ><Icon name="key" size={15} />{t("settings.sharedKeys")}</button
      >
    </div>
  </div>
  <div class="field">
    <span class="label">{t("instance.settings.gameOptions")}</span>
    <div class="row wrap gap-2">
      <span class="small grow"
        >{optionsTemplate
          ? t("instance.settings.templateInfo", { name: optionsTemplate.source })
          : t("settings.noTemplateHint")}</span
      >
      {#if optionsTemplate}<button class="btn sm ghost" onclick={clearTemplate}
          ><Icon name="trash" size={14} />{t("settings.clearTemplate")}</button
        >{/if}
    </div>
  </div>
  <LinuxLaunch />
  <div class="grid2">
    <div class="field">
      <span class="label">{t("instance.settings.resolution")}</span>
      <div class="row">
        <input
          class="input"
          type="number"
          min="320"
          placeholder={t("instance.settings.width")}
          value={s.resolution?.width ?? ""}
          onchange={(e) => {
            const w = Number((e.target as HTMLInputElement).value);
            save({ resolution: w ? { width: w, height: s.resolution?.height ?? 480 } : null });
          }}
        />
        <span class="faint">×</span>
        <input
          class="input"
          type="number"
          min="240"
          placeholder={t("instance.settings.height")}
          value={s.resolution?.height ?? ""}
          onchange={(e) => {
            const h = Number((e.target as HTMLInputElement).value);
            save({ resolution: h ? { width: s.resolution?.width ?? 854, height: h } : null });
          }}
        />
      </div>
    </div>
    <div class="field">
      <span class="label">{t("instance.settings.fullscreen")}</span>
      <Switch
        label={t("settings.fullscreenDefault")}
        checked={s.fullscreen}
        {...dflt("fullscreen")}
        onchange={(v) => save({ fullscreen: v })}
      />
    </div>
  </div>
  <Advanced hint={t("settings.gameAdvancedHint")}>
    <div class="field">
      <span class="label">{t("instance.settings.minMemory")}</span>
      <div class="row wrap gap-2">
        <label class="row check"
          ><input
            type="checkbox"
            checked={s.minMemoryMb === null}
            onchange={(e) => save({ minMemoryMb: (e.target as HTMLInputElement).checked ? null : 1024 })}
          />{t("common.auto")}</label
        >
        {#if s.minMemoryMb !== null}
          <input
            class="input num"
            type="number"
            min="256"
            step="256"
            value={s.minMemoryMb}
            onchange={(e) => save({ minMemoryMb: Number((e.target as HTMLInputElement).value) || null })}
            aria-label={t("instance.settings.minMemory")}
          /><span class="faint">MB</span>
        {/if}
      </div>
    </div>
    <div class="field">
      <label for="g-jvm">{t("instance.settings.jvmArgs")}</label>
      <textarea
        id="g-jvm"
        class="textarea mono"
        rows="2"
        spellcheck="false"
        value={s.jvmArgs.join("\n")}
        onchange={(e) => save({ jvmArgs: lines((e.target as HTMLTextAreaElement).value) })}></textarea>
      <span class="hint">{t("settings.globalArgsHint")}</span>
    </div>
    <div class="field">
      <label for="g-game">{t("instance.settings.gameArgs")}</label>
      <textarea
        id="g-game"
        class="textarea mono"
        rows="2"
        spellcheck="false"
        value={s.gameArgs.join("\n")}
        onchange={(e) => save({ gameArgs: lines((e.target as HTMLTextAreaElement).value) })}></textarea>
    </div>
    <div class="grid2">
      <div class="field">
        <label for="g-wrap">{t("instance.settings.wrapper")}</label>
        <input
          id="g-wrap"
          class="input mono"
          placeholder="gamemoderun"
          value={s.wrapper ?? ""}
          onchange={(e) => save({ wrapper: (e.target as HTMLInputElement).value.trim() || null })}
        />
        <span class="hint">{t("instance.settings.wrapperHint")}</span>
      </div>
      <div class="field">
        <label for="g-env">{t("instance.settings.env")}</label>
        <textarea
          id="g-env"
          class="textarea mono"
          rows="2"
          spellcheck="false"
          value={envToText(s.envVars)}
          onchange={(e) => save({ envVars: textToEnv((e.target as HTMLTextAreaElement).value) })}></textarea>
        <span class="hint">{t("instance.settings.envHint")}</span>
      </div>
    </div>
  </Advanced>
</section>

<style>
  .grid2 {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
  }
  .check {
    gap: 0.5rem;
    cursor: pointer;
  }
  .num {
    width: 7rem;
  }
  .shared-list {
    gap: var(--sp-2);
    max-height: 18rem;
    overflow-y: auto;
    padding-right: var(--sp-1);
  }
</style>
