<script lang="ts">
  import { untrack } from "svelte";
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Modal from "../components/Modal.svelte";
  import Icon from "../components/Icon.svelte";
  import Advanced from "../components/Advanced.svelte";
  import IconPicker from "../components/IconPicker.svelte";
  import { installBundled, waitForTasks } from "../bundled";
  import Switch from "../components/Switch.svelte";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import {
    commands,
    errorMessage,
    LOADERS,
    loaderLabel,
    type GameVersions,
    type LoaderKind,
    type LoaderVersion,
  } from "../api";
  import { t } from "../i18n/index.svelte";

  let { open = $bindable(false), presetName = "" }: { open?: boolean; presetName?: string } = $props();

  let name = $state(untrack(() => presetName));
  let nameTouched = $state(false);
  let versions = $state.raw<GameVersions | null>(null);
  let snapshots = $state(false);
  let gameVersion = $state("");
  let loader = $state<LoaderKind>("vanilla");
  /** "Fabric + Aerion": Fabric with the Aerion mod switched on. */
  let withAerion = $state(false);
  /** The performance pack (Fabric and Quilt), see lib/bundled.ts. */
  let optimize = $state(true);
  let packNames = $state("");
  $effect(() => {
    void commands
      .boostPack()
      .then((n) => (packNames = n.join(", ")))
      .catch(() => {});
  });
  const canOptimize = $derived(loader === "fabric" || loader === "quilt");
  /** New instances share the game settings unless the player says otherwise. */
  let sharedOptions = $state(true);
  const aerionVersions = $derived(app.info?.aerionModVersions ?? []);
  const aerionSupported = $derived(aerionVersions.includes(gameVersion));
  let loaderVersions = $state.raw<LoaderVersion[] | null>(null);
  let loaderVersion = $state("");
  let group = $state("");
  let icon = $state<string | null>(null);
  let iconFile = $state<string | null>(null);
  /** Game folder elsewhere (e.g. another drive); `null` = inside the launcher's data folder. */
  let gameDir = $state<string | null>(null);

  async function pickLocation() {
    const picked = await openDialog({ directory: true, multiple: false });
    if (typeof picked === "string") gameDir = picked;
  }
  let busy = $state(false);
  let loadError = $state<string | null>(null);

  const visible = $derived(
    versions?.versions.filter((v) => v.kind === "release" || (snapshots && v.kind === "snapshot")) ?? [],
  );
  const groups = $derived([...new Set(app.instances.map((i) => i.group).filter(Boolean))] as string[]);

  $effect(() => {
    commands
      .listGameVersions()
      .then((v) => {
        versions = v;
        gameVersion ||= v.latestRelease;
      })
      .catch((e) => (loadError = errorMessage(e)));
  });

  $effect(() => {
    const gv = gameVersion;
    const l = loader;
    loaderVersions = null;
    loaderVersion = "";
    if (!gv || l === "vanilla" || l === "horizon") return;
    commands
      .listLoaderVersions(l, gv)
      .then((list) => {
        if (gameVersion === gv && loader === l) loaderVersions = list;
      })
      .catch(() => (loaderVersions = []));
  });

  // The mod exists only for some versions: picking another one falls back to plain Fabric.
  $effect(() => {
    if (withAerion && !aerionSupported) withAerion = false;
  });

  // Horizon reimplements one version; picking another goes back to vanilla.
  const HORIZON_VERSION = "26.3";
  $effect(() => {
    if (loader === "horizon" && (gameVersion !== HORIZON_VERSION || !horizonUp)) loader = "vanilla";
  });

  // Horizon's GitHub project can disappear; then it can't be installed and is offered greyed out.
  let horizonUp = $state(true);
  $effect(() => {
    commands.horizonAvailable().then(
      (up) => (horizonUp = up),
      () => {},
    );
  });

  // Suggest a name until the user types one.
  $effect(() => {
    if (!nameTouched)
      name =
        loader === "vanilla"
          ? gameVersion
          : loader === "horizon"
            ? `Horizon ${gameVersion}`
            : withAerion
              ? `Aerion ${gameVersion}`
              : `${loaderLabel(loader)} ${gameVersion}`;
  });

  const defaultLoader = $derived(loaderVersions?.find((v) => v.stable) ?? loaderVersions?.[0]);
  const unavailable = $derived(
    loader !== "vanilla" && loader !== "horizon" && loaderVersions !== null && loaderVersions.length === 0,
  );

  async function create(play: boolean) {
    busy = true;
    try {
      const inst = await commands.createInstance({
        name: name.trim() || gameVersion,
        gameVersion,
        loader,
        loaderVersion: loader === "vanilla" ? null : loaderVersion || null,
        icon,
        group: group.trim() || null,
        gameDir,
        aerionMod: loader === "fabric" && withAerion,
        sharedOptions,
      });
      if (iconFile) {
        // The instance exists either way; a bad image only costs the custom icon.
        await commands.importInstanceIcon(inst.id, iconFile).catch((e) => toasts.error(errorMessage(e)));
      }
      // e4mc comes with the Aerion mod, the performance pack with Fabric and Quilt when wanted.
      // It runs in the background; a failure leaves a normal instance.
      const bundled = installBundled(inst.id, inst.aerionMod, canOptimize && optimize).catch(
        () => [] as string[],
      );
      await app.refreshInstances();
      await app.saveSettings({ lastInstance: inst.id });
      open = false;
      if (play) void bundled.then(waitForTasks).then(() => app.launch(inst.id));
      else router.go("instance", { id: inst.id });
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
</script>

<Modal bind:open title={t("newInstance.title")} width="36rem">
  <form id="new-instance" class="col gap-4" onsubmit={(e) => (e.preventDefault(), create(false))}>
    <div class="field">
      <label for="ni-name">{t("newInstance.name")}</label>
      <input
        id="ni-name"
        class="input"
        bind:value={name}
        oninput={() => (nameTouched = true)}
        placeholder={t("newInstance.namePlaceholder")}
        maxlength="64"
      />
    </div>
    <div class="row gap-3 two">
      <div class="field grow">
        <label for="ni-version">{t("newInstance.gameVersion")}</label>
        {#if loadError}
          <span class="small danger-text">{loadError}</span>
        {:else}
          <select id="ni-version" class="select" bind:value={gameVersion} disabled={!versions}>
            {#if !versions}<option>{t("common.loading")}</option>{/if}
            {#each visible as v (v.id)}<option value={v.id}
                >{v.id}{v.kind === "snapshot" ? " (snapshot)" : ""}</option
              >{/each}
          </select>
        {/if}
        <label class="row small muted check"
          ><input type="checkbox" bind:checked={snapshots} />{t("newInstance.showSnapshots")}</label
        >
      </div>
      <div class="field grow">
        <label for="ni-group">{t("newInstance.group")}</label>
        <input
          id="ni-group"
          class="input"
          bind:value={group}
          list="ni-groups"
          placeholder={t("common.noGroup")}
        />
        <datalist id="ni-groups"
          >{#each groups as g (g)}<option value={g}></option>{/each}</datalist
        >
      </div>
    </div>
    <div class="field">
      <span class="label">{t("newInstance.loader")}</span>
      <div class="segmented loaders" role="group" aria-label={t("newInstance.loader")}>
        {#each LOADERS as l (l)}
          <button
            type="button"
            aria-pressed={loader === l && !withAerion}
            onclick={() => ((loader = l), (withAerion = false))}>{loaderLabel(l)}</button
          >
          {#if l === "fabric"}
            <button
              type="button"
              class="aerion"
              aria-pressed={loader === "fabric" && withAerion}
              disabled={!aerionSupported}
              title={aerionSupported
                ? t("newInstance.aerionHint")
                : t("instance.settings.aerionModUnsupported", { versions: aerionVersions.join(", ") })}
              onclick={() => ((loader = "fabric"), (withAerion = true))}
              ><Icon name="sparkles" size={14} />{t("newInstance.fabricAerion")}</button
            >
          {/if}
        {/each}
        <button
          type="button"
          class="horizon"
          aria-pressed={loader === "horizon"}
          disabled={gameVersion !== HORIZON_VERSION || !horizonUp}
          title={!horizonUp
            ? t("errors.horizon.gone")
            : gameVersion === HORIZON_VERSION
              ? t("newInstance.horizonHint")
              : t("newInstance.horizonOnly", { version: HORIZON_VERSION })}
          onclick={() => ((loader = "horizon"), (withAerion = false))}
          ><Icon name="cpu" size={14} />{t("loaders.horizon")}</button
        >
      </div>
      {#if withAerion}<span class="hint">{t("newInstance.aerionHint")}</span>{/if}
      {#if canOptimize}
        <Switch
          label={t("newInstance.optimize")}
          hint={t("newInstance.optimizeHint", { mods: packNames })}
          bind:checked={optimize}
        />{/if}
      {#if loader === "horizon"}<span class="hint">{t("newInstance.horizonHint")}</span>{/if}
    </div>
    {#if loader !== "horizon"}
      <Switch
        label={t("newInstance.sharedOptions")}
        hint={t("newInstance.sharedOptionsHint")}
        bind:checked={sharedOptions}
      />
    {/if}
    {#if loader !== "vanilla" && loader !== "horizon"}
      <div class="field">
        <label for="ni-loader">{t("newInstance.loaderVersion")}</label>
        {#if loaderVersions === null}
          <span class="small muted">{t("newInstance.loadingVersions")}</span>
        {:else if unavailable}
          <span class="small warn"
            ><Icon name="alert" size={14} />{t("newInstance.notAvailable", {
              loader: loaderLabel(loader),
              version: gameVersion,
            })}</span
          >
        {:else}
          <select id="ni-loader" class="select" bind:value={loaderVersion}>
            <option value=""
              >{defaultLoader?.stable
                ? t("newInstance.latestStable", { version: defaultLoader.version })
                : t("newInstance.latest", { version: defaultLoader?.version ?? "" })}</option
            >
            {#each loaderVersions.slice(0, 200) as v (v.version)}<option value={v.version}
                >{v.version}{v.stable ? "" : " (beta)"}</option
              >{/each}
          </select>
        {/if}
      </div>
    {/if}
    <div class="field">
      <span class="label">{t("newInstance.icon")}</span>
      <IconPicker bind:icon bind:file={iconFile} name={name || gameVersion} {loader} />
    </div>
    <!-- Most players keep the game inside Aerion's data folder; another disk is an expert choice. -->
    <Advanced hint={t("newInstance.location")} open={!!gameDir}>
      <div class="field">
        <span class="label">{t("newInstance.location")}</span>
        <div class="row gap-2">
          {#if gameDir}<code class="loc grow truncate" title={gameDir}>{gameDir}</code>{:else}<span
              class="grow small muted">{t("newInstance.locationDefault")}</span
            >{/if}
          <button type="button" class="btn sm" onclick={pickLocation}
            ><Icon name="folder" size={14} />{t("newInstance.locationPick")}</button
          >
          {#if gameDir}<button type="button" class="btn sm ghost" onclick={() => (gameDir = null)}
              >{t("common.default")}</button
            >{/if}
        </div>
        <span class="hint">{t("newInstance.locationHint")}</span>
      </div>
    </Advanced>
  </form>
  {#snippet footer()}
    <button class="btn ghost" onclick={() => (open = false)}>{t("common.cancel")}</button>
    <button class="btn" disabled={busy || !gameVersion || unavailable} onclick={() => create(true)}
      ><Icon name="play" size={15} />{t("newInstance.createAndPlay")}</button
    >
    <button
      class="btn primary"
      type="submit"
      form="new-instance"
      disabled={busy || !gameVersion || unavailable}>{t("newInstance.create")}</button
    >
  {/snippet}
</Modal>

<style>
  .two {
    align-items: flex-start;
  }
  .two > .field {
    flex: 1 1 0;
  }
  .loc {
    padding: 0.35rem 0.6rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
    min-width: 0;
  }
  .check {
    gap: 0.4rem;
    cursor: pointer;
  }
  /* Six choices in two even rows (Fabric + Aerion sits next to Fabric). */
  .loaders {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
  }
  .loaders button {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 0.35rem;
  }
  .loaders .aerion :global(.icon) {
    color: var(--c-accent);
  }
  .loaders .aerion:disabled {
    opacity: 0.45;
    cursor: not-allowed;
  }
  .warn {
    display: inline-flex;
    gap: 0.4rem;
    align-items: center;
    color: var(--c-warning);
  }
</style>
