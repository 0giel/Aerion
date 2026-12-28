<script lang="ts">
  // One game feature: what it is, its switch, and for the two that have some, its own settings under it.
  import Toggle from "../components/Toggle.svelte";
  import { t } from "../i18n/index.svelte";
  import type { HudConfig } from "../api";
  import type { FeatureId } from "./features";
  import ChoiceLine from "./fields/ChoiceLine.svelte";
  import RangeLine from "./fields/RangeLine.svelte";
  import SwitchLine from "./fields/SwitchLine.svelte";
  import type { Hud } from "./hud.svelte";

  let { hud, cfg, id, name, hint }: { hud: Hud; cfg: HudConfig; id: FeatureId; name: string; hint: string } =
    $props();

  const zoom = $derived(cfg.features.zoom);
  const freelook = $derived(cfg.features.freelook);
  const word = (key: string) => t(`hudEditor.features.${key}`);
</script>

<li>
  <div class="head">
    <div class="text">
      <strong>{name}</strong>
      {#if hint}<span>{hint}</span>{/if}
    </div>
    <Toggle
      label={name}
      checked={cfg.features[id].enabled}
      onchange={(on) => ((cfg.features[id].enabled = on), hud.changed())}
    />
  </div>
  {#if id === "zoom" && zoom.enabled}
    <div class="more">
      <RangeLine
        label={word("zoomFactor")}
        unit="×"
        value={zoom.factor}
        min={2}
        max={10}
        onchange={(n) => ((zoom.factor = n), hud.changed())}
      />
      <SwitchLine
        label={word("zoomSmooth")}
        value={zoom.smooth}
        onchange={(on) => ((zoom.smooth = on), hud.changed())}
      />
    </div>
  {:else if id === "freelook" && freelook.enabled}
    <div class="more">
      <ChoiceLine
        label={t("hudEditor.keyMode")}
        value={freelook.hold ? "hold" : "toggle"}
        choices={["hold", "toggle"].map((value) => ({ value, name: word(value) }))}
        onchange={(v) => ((freelook.hold = v === "hold"), hud.changed())}
      />
    </div>
  {/if}
</li>

<style>
  li {
    padding: 0.65rem 1rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .head {
    display: flex;
    align-items: center;
    gap: var(--sp-4);
    min-height: 2.7rem;
  }
  .text {
    display: grid;
    flex: 1;
    gap: 0.1rem;
    min-width: 0;
    line-height: 1.35;
  }
  strong {
    font-weight: 640;
  }
  .text span {
    font-size: 0.86rem;
    color: var(--c-text-muted);
  }
  .more {
    margin-top: var(--sp-2);
    border-top: 1px solid var(--c-border);
  }
</style>
