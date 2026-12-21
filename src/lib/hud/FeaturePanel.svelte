<script lang="ts">
  // Game features of the Aerion mod as switches, in the HUD page (pages/HudEditor.svelte).
  import { typeable } from "../actions/typeable";
  import Icon from "../components/Icon.svelte";
  import Switch from "../components/Switch.svelte";
  import type { HudConfig } from "../api";
  import { t } from "../i18n/index.svelte";

  let { cfg = $bindable(), changed }: { cfg: HudConfig; changed: () => void } = $props();

  /** Situations a module can be shown or hidden in (the mod's `Situations`). */
  // Features shown as one switch with a hint, in this order (zoom, sprint, sneak and freelook have
  // their own controls). SERVER_RULED ones sit in the box warning that some servers forbid them.
  const SERVER_RULED = ["fullbright", "hitboxes", "overlays"] as const;
  const PLAIN_FEATURES = [
    "crosshair",
    "hurtCam",
    "lightLevels",
    "blockOutline",
    "chat",
    "perspective",
    "fovKey",
    "fovLock",
    "worldLook",
    "hitColor",
    "screens",
    "inventory",
    "waypoints",
    "badges",
    "food",
    "chunkBorders",
    "ownName",
    "streamer",
    "shulkerPreview",
    "mountStats",
    "quickMove",
    "backgroundFps",
    "reconnect",
    "effects",
    "wheel",
    "mapMemory",
    "tntTimer",
    "mirrors",
    "screenshots",
    "heldItem",
    "invSearch",
    "tooltips",
    "oldAnimations",
    "itemPhysics",
    "nameTags",
    "tabList",
    "toasts",
    "clearGlass",
    "motionBlur",
    "worldColor",
    "particles",
    "fog",
    "skinLayers",
    "sounds",
  ] as const;
</script>

<section class="card col gap-3">
  <h3>{t("hudEditor.featuresTitle")}</h3>
  <Switch
    label={t("hudEditor.features.zoom")}
    hint={t("hudEditor.features.zoomHint")}
    checked={cfg.features.zoom.enabled}
    onchange={(v) => cfg && ((cfg.features.zoom.enabled = v), changed())}
  />
  {#if cfg.features.zoom.enabled}
    <label class="range"
      ><span class="small muted">{t("hudEditor.features.zoomFactor")}: {cfg.features.zoom.factor}×</span>
      <input
        type="range"
        use:typeable={cfg.features.zoom.factor}
        min="2"
        max="10"
        value={cfg.features.zoom.factor}
        oninput={(e) =>
          cfg && ((cfg.features.zoom.factor = Number((e.target as HTMLInputElement).value)), changed())}
      /></label
    >
    <Switch
      label={t("hudEditor.features.zoomSmooth")}
      checked={cfg.features.zoom.smooth}
      onchange={(v) => cfg && ((cfg.features.zoom.smooth = v), changed())}
    />
  {/if}
  <Switch
    label={t("hudEditor.features.toggleSprint")}
    hint={t("hudEditor.features.toggleSprintHint")}
    checked={cfg.features.toggleSprint.enabled}
    onchange={(v) => cfg && ((cfg.features.toggleSprint.enabled = v), changed())}
  />
  <Switch
    label={t("hudEditor.features.toggleSneak")}
    checked={cfg.features.toggleSneak.enabled}
    onchange={(v) => cfg && ((cfg.features.toggleSneak.enabled = v), changed())}
  />
  <div class="warnbox col gap-2">
    <span class="small"><Icon name="alert" size={14} /> {t("hudEditor.features.serverWarning")}</span>
    <Switch
      label={t("hudEditor.features.freelook")}
      hint={t("hudEditor.features.freelookHint")}
      checked={cfg.features.freelook.enabled}
      onchange={(v) => cfg && ((cfg.features.freelook.enabled = v), changed())}
    />
    {#if cfg.features.freelook.enabled}
      <div class="segmented" role="group" aria-label={t("hudEditor.features.freelook")}>
        <button
          aria-pressed={cfg.features.freelook.hold}
          onclick={() => cfg && ((cfg.features.freelook.hold = true), changed())}
          >{t("hudEditor.features.hold")}</button
        >
        <button
          aria-pressed={!cfg.features.freelook.hold}
          onclick={() => cfg && ((cfg.features.freelook.hold = false), changed())}
          >{t("hudEditor.features.toggle")}</button
        >
      </div>
    {/if}
    {#each SERVER_RULED as key (key)}
      <Switch
        label={t(`hudEditor.features.${key}`)}
        hint={t(`hudEditor.features.${key}Hint`)}
        checked={cfg.features[key].enabled}
        onchange={(v) => cfg && ((cfg.features[key].enabled = v), changed())}
      />
    {/each}
  </div>
  {#each PLAIN_FEATURES as key (key)}
    <Switch
      label={t(`hudEditor.features.${key}`)}
      hint={t(`hudEditor.features.${key}Hint`)}
      checked={cfg.features[key].enabled}
      onchange={(v) => cfg && ((cfg.features[key].enabled = v), changed())}
    />
  {/each}
  <p class="tiny muted">{t("hudEditor.keysHint")}</p>
</section>

<style>
  .range {
    display: flex;
    flex-direction: column;
    gap: 0.2rem;
  }
  .warnbox {
    padding: var(--sp-3);
    border-radius: var(--r-md);
    border: 1px solid color-mix(in srgb, var(--c-warning) 45%, var(--c-border));
  }
  .warnbox > .small :global(.icon) {
    color: var(--c-warning);
  }
</style>
