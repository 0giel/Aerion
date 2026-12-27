<script lang="ts">
  // Game: defaults for every instance, shared game options and keys. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import Icon from "../../components/Icon.svelte";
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

<SetPage id="game" lead={t("settings.gameHint")}>
  <SetGroup title={t("settings.sub.afterLaunch")}>
    <SetRow icon="monitor" label={t("instance.settings.resolution")}>
      <input
        class="input num"
        type="number"
        min="320"
        placeholder={t("instance.settings.width")}
        aria-label={t("instance.settings.width")}
        value={s.resolution?.width ?? ""}
        onchange={(e) => {
          const w = Number((e.target as HTMLInputElement).value);
          save({ resolution: w ? { width: w, height: s.resolution?.height ?? 480 } : null });
        }}
      />
      <span class="faint">×</span>
      <input
        class="input num"
        type="number"
        min="240"
        placeholder={t("instance.settings.height")}
        aria-label={t("instance.settings.height")}
        value={s.resolution?.height ?? ""}
        onchange={(e) => {
          const h = Number((e.target as HTMLInputElement).value);
          save({ resolution: h ? { width: s.resolution?.width ?? 854, height: h } : null });
        }}
      />
    </SetRow>
    <SetSwitch
      icon="image"
      label={t("settings.fullscreenDefault")}
      checked={s.fullscreen}
      {...dflt("fullscreen")}
      onchange={(v) => save({ fullscreen: v })}
    />
  </SetGroup>
  <SetGroup>
    <SetRow icon="users" label={t("settings.sharedOptions")} hint={t("settings.sharedOptionsHint")} wide>
      <button class="btn" onclick={() => (sharedKeysOpen = true)}
        ><Icon name="key" size={15} />{t("settings.sharedKeys")}</button
      >
      {#snippet below()}
        {#if byPlayed.length}
          <div class="shared">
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
      {/snippet}
    </SetRow>
    <SetRow
      icon="copy"
      label={t("instance.settings.gameOptions")}
      hint={optionsTemplate
        ? t("instance.settings.templateInfo", { name: optionsTemplate.source })
        : t("settings.noTemplateHint")}
      wide
    >
      {#if optionsTemplate}<button class="btn sm" onclick={clearTemplate}
          ><Icon name="trash" size={14} />{t("settings.clearTemplate")}</button
        >{/if}
    </SetRow>
  </SetGroup>
  <LinuxLaunch />
  <SetGroup fold title={t("common.advanced")} hint={t("settings.gameAdvancedHint")}>
    <SetRow icon="database" label={t("instance.settings.minMemory")}>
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
    </SetRow>
    <SetRow
      icon="command"
      label={t("instance.settings.wrapper")}
      hint={t("instance.settings.wrapperHint")}
      controlId="g-wrap"
    >
      <input
        id="g-wrap"
        class="input mono"
        placeholder="gamemoderun"
        value={s.wrapper ?? ""}
        onchange={(e) => save({ wrapper: (e.target as HTMLInputElement).value.trim() || null })}
      />
    </SetRow>
    {@render text(
      "g-jvm",
      "coffee",
      t("instance.settings.jvmArgs"),
      t("settings.globalArgsHint"),
      s.jvmArgs.join("\n"),
      (v) => save({ jvmArgs: lines(v) }),
    )}
    {@render text("g-game", "play", t("instance.settings.gameArgs"), "", s.gameArgs.join("\n"), (v) =>
      save({ gameArgs: lines(v) }),
    )}
    {@render text(
      "g-env",
      "terminal",
      t("instance.settings.env"),
      t("instance.settings.envHint"),
      envToText(s.envVars),
      (v) => save({ envVars: textToEnv(v) }),
    )}
  </SetGroup>
</SetPage>

<!-- A setting typed as lines of text. -->
{#snippet text(
  id: string,
  icon: string,
  label: string,
  hint: string,
  value: string,
  onsave: (v: string) => void,
)}
  <SetRow {icon} {label} {hint} controlId={id}>
    {#snippet below()}
      <textarea
        {id}
        class="textarea mono"
        rows="2"
        spellcheck="false"
        {value}
        onchange={(e) => onsave((e.target as HTMLTextAreaElement).value)}></textarea>
    {/snippet}
  </SetRow>
{/snippet}

<style>
  .check {
    gap: 0.5rem;
    cursor: pointer;
  }
  .num {
    width: 8.5rem;
  }
  #g-wrap {
    width: 15rem;
  }
  /* Every instance: many are scrolled here, not over the whole page. */
  .shared {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 24rem), 1fr));
    gap: 0 var(--sp-6);
    max-height: 18rem;
    overflow-y: auto;
    padding-right: var(--sp-2);
  }
</style>
