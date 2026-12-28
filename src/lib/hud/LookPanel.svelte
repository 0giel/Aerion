<script lang="ts">
  // The look that every module without its own has: a ready one in a click, or put together by hand.
  import { t } from "../i18n/index.svelte";
  import { themes } from "../theme/engine.svelte";
  import SwitchLine from "./fields/SwitchLine.svelte";
  import type { Hud } from "./hud.svelte";
  import { lookOf, LOOKS, withLook } from "./looks";
  import type { HudConfig, HudStyle } from "../api";
  import StyleFields from "./StyleFields.svelte";

  let { hud, cfg }: { hud: Hud; cfg: HudConfig } = $props();

  const active = $derived(lookOf(cfg.style));
  const animated = $derived(cfg.animations ?? (themes.active.motion.enabled && themes.active.motion.effects));
  function set(style: HudStyle) {
    cfg.style = style;
    hud.changed();
  }
</script>

<div class="looks" role="group" aria-label={t("hudEditor.style.presets")}>
  {#each Object.keys(LOOKS) as name (name)}
    <button
      class="chip"
      aria-pressed={active === name}
      onclick={() => set(withLook(cfg.style, active === name ? "default" : name))}
      >{t(`hudEditor.style.presetNames.${name}`)}</button
    >
  {/each}
</div>
<div class="fields">
  <StyleFields style={cfg.style} onchange={set} />
  <SwitchLine
    label={t("hudEditor.animations")}
    hint={t("hudEditor.animationsHint")}
    value={animated}
    onchange={(on) => ((cfg.animations = on), hud.changed())}
  />
</div>

<style>
  .looks {
    display: flex;
    flex: none;
    flex-wrap: wrap;
    gap: var(--sp-2);
    margin-bottom: var(--sp-3);
  }
  .fields {
    max-width: 44rem;
  }
</style>
