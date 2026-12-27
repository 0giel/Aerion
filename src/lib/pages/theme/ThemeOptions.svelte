<script lang="ts" module>
  /** What of a theme is changed under the colours: key (its name: `themeEditor.tabs`) and icon. */
  export const PARTS = [
    ["shape", "layers"],
    ["menu", "panelLeft"],
    ["font", "pencil"],
    ["effects", "sparkles"],
    ["background", "image"],
    ["css", "terminal"],
  ] as const;
  export type Part = (typeof PARTS)[number][0];
</script>

<script lang="ts">
  // One part of the theme being edited, as rows like those of Settings.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import { NAV, layout } from "../../stores/layout.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { FONT_STACKS } from "../../theme/schema";
  import SetChoice from "../settings/SetChoice.svelte";
  import SetGroup from "../settings/SetGroup.svelte";
  import SetRow from "../settings/SetRow.svelte";
  import SetSlider from "../settings/SetSlider.svelte";
  import SetSwitch from "../settings/SetSwitch.svelte";
  import type { ThemeDraft } from "./draft.svelte";

  let { draft, part }: { draft: ThemeDraft; part: Part } = $props();
  const theme = $derived(draft.theme);
  const bg = $derived(theme.background);

  /** The player's own choices in Settings come before the theme's, so only the preview shows it. */
  const ownMenu = $derived(
    (["navLook", "navSide", "navMode"] as const).some((key) => layout.choice(key) !== "theme"),
  );

  const fonts = $derived([
    ...new Set([...Object.keys(FONT_STACKS).filter((f) => f !== "system-mono"), theme.font.family]),
  ]);
  const px = (v: number) => `${v} px`;
  const percent = (v: number) => `${Math.round(v * 100)}%`;
  /** Values with their names from the texts under `at`. */
  const named = (at: string, values: string[]) => values.map((v) => [v, t(`${at}${v}`)]);

  /** One slider for all four roundings of a theme. */
  function round(md: number) {
    theme.radius = { sm: Math.round(md * 0.6), md, lg: Math.round(md * 1.6), xl: Math.round(md * 2.2) };
  }
  function toggleGap(id: string) {
    const gaps = theme.layout.navGaps;
    theme.layout.navGaps = gaps.includes(id) ? gaps.filter((g) => g !== id) : [...gaps, id];
  }
</script>

<SetGroup hint={part === "menu" && ownMenu ? t("themeEditor.ownMenu") : ""}>
  {#if part === "shape"}
    <SetChoice
      icon={theme.base === "dark" ? "moon" : "sun"}
      label={t("themeEditor.mode")}
      items={named("themeEditor.modes.", ["dark", "light"])}
      value={theme.base}
      onpick={(v) => (theme.base = v as typeof theme.base)}
    />
    <SetSlider
      icon="layers"
      label={t("themeEditor.radius")}
      min={0}
      max={24}
      value={theme.radius.md}
      show={px}
      onslide={round}
    />
    <SetChoice
      icon="grid"
      label={t("themeEditor.density")}
      items={named("themeEditor.", ["comfortable", "compact"])}
      value={theme.density}
      onpick={(v) => (theme.density = v as typeof theme.density)}
    />
    <SetSlider
      icon="monitor"
      label={t("themeEditor.scale")}
      min={0.8}
      max={1.3}
      step={0.05}
      bind:value={theme.layout.scale}
      show={percent}
    />
  {:else if part === "menu"}
    <SetChoice
      icon="palette"
      label={t("settings.ui.navLook")}
      items={named("settings.ui.looks.", ["classic", "clean", "glass", "neon", "float"])}
      value={theme.layout.navLook}
      onpick={(v) => (theme.layout.navLook = v as typeof theme.layout.navLook)}
    />
    <SetChoice
      icon="panelLeft"
      label={t("settings.ui.navSide")}
      items={named("themeEditor.sidebar_", ["left", "right", "top", "bottom"])}
      value={theme.layout.sidebar}
      onpick={(v) => (theme.layout.sidebar = v as typeof theme.layout.sidebar)}
    />
    <SetChoice
      icon="list"
      label={t("themeEditor.navMode")}
      items={named("settings.ui.modes.", ["fixed", "hover", "icons"])}
      value={theme.layout.navMode}
      onpick={(v) => (theme.layout.navMode = v as typeof theme.layout.navMode)}
    />
    <SetSlider
      icon="star"
      label={t("settings.ui.iconSize")}
      min={15}
      max={26}
      bind:value={theme.layout.navIconSize}
      show={px}
    />
    <SetRow icon="divider" label={t("themeEditor.navGaps")} wide>
      {#each NAV as n (n.id)}
        <button
          class="chip"
          aria-pressed={theme.layout.navGaps.includes(n.id)}
          onclick={() => toggleGap(n.id)}>{t(n.key)}</button
        >
      {/each}
    </SetRow>
  {:else if part === "font"}
    <SetRow icon="pencil" label={t("themeEditor.font")} controlId="th-font">
      <select id="th-font" class="select" bind:value={theme.font.family}>
        {#each fonts as f (f)}<option value={f}>{f === "system" ? t("themeEditor.fontSystem") : f}</option
          >{/each}
      </select>
    </SetRow>
    <SetSlider
      icon="search"
      label={t("themeEditor.fontSize")}
      min={12}
      max={18}
      step={0.5}
      bind:value={theme.font.size}
      show={px}
    />
  {:else if part === "effects"}
    <SetSwitch
      icon="play"
      label={t("themeEditor.animations")}
      hint={themes.reducedMotion ? t("themeEditor.reducedMotion") : ""}
      checked={theme.motion.enabled}
      onchange={(v) => (theme.motion.enabled = v)}
    />
    <SetSlider
      icon="refresh"
      label={t("themeEditor.animationSpeed")}
      min={0.5}
      max={2}
      step={0.25}
      bind:value={theme.motion.speed}
      show={(v) => `${v}×`}
    />
    <SetSwitch
      icon="sparkles"
      label={t("themeEditor.motionEffects")}
      hint={t("themeEditor.motionEffectsHint")}
      checked={theme.motion.effects}
      onchange={(v) => (theme.motion.effects = v)}
    />
    <SetSlider
      icon="moon"
      label={t("themeEditor.shadow")}
      min={0}
      max={1}
      step={0.05}
      bind:value={theme.effects.shadow}
      show={percent}
    />
    <SetSlider
      icon="layers"
      label={t("themeEditor.glass")}
      min={0.2}
      max={1}
      step={0.02}
      bind:value={theme.effects.glass}
      show={percent}
    />
    <SetSlider
      icon="eye"
      label={t("themeEditor.blur")}
      min={0}
      max={40}
      bind:value={theme.effects.blur}
      show={px}
    />
  {:else if part === "background"}
    <SetChoice
      icon="image"
      label={t("themeEditor.bgType")}
      items={named("themeEditor.bgTypes.", ["color", "gradient", "image", "video"])}
      value={bg.type}
      onpick={(v) => (bg.type = v as typeof bg.type)}
    />
    {#if bg.type === "color"}
      <SetRow icon="palette" label={t("themeEditor.bgTypes.color")} hint={bg.color} controlId="th-bg">
        <input
          id="th-bg"
          type="color"
          value={/^#[0-9a-f]{6}/i.test(bg.color) ? bg.color.slice(0, 7) : "#000000"}
          oninput={(e) => (bg.color = e.currentTarget.value)}
        />
      </SetRow>
    {:else if bg.type === "gradient"}
      <SetRow icon="palette" label={t("themeEditor.bgGradient")} controlId="th-grad">
        {#snippet below()}
          <textarea
            id="th-grad"
            class="textarea mono"
            rows="2"
            value={bg.gradient ?? ""}
            onchange={(e) => (bg.gradient = e.currentTarget.value)}
            spellcheck="false"></textarea>
        {/snippet}
      </SetRow>
    {:else}
      <SetRow icon="folder" label={t("themeEditor.bgFile")} hint={bg.asset ?? ""}>
        <button class="btn sm" onclick={() => draft.pickBackground()}
          ><Icon name="image" size={15} />{t("themeEditor.bgPick")}</button
        >
      </SetRow>
    {/if}
    <SetSlider
      icon="moon"
      label={t("themeEditor.bgDim")}
      min={0}
      max={0.9}
      step={0.05}
      bind:value={bg.dim}
      show={percent}
    />
    <SetSlider icon="eye" label={t("themeEditor.bgBlur")} min={0} max={30} bind:value={bg.blur} show={px} />
    <SetChoice
      icon="sparkles"
      label={t("themeEditor.particles")}
      items={named("themeEditor.particleTypes.", ["none", "sparkles", "dust", "snow"])}
      value={bg.particles}
      onpick={(v) => (bg.particles = v as typeof bg.particles)}
    />
    <SetSwitch
      icon="star"
      label={t("themeEditor.ribbons")}
      checked={bg.ribbons}
      onchange={(v) => (bg.ribbons = v)}
    />
  {:else}
    <SetRow
      icon="terminal"
      label={t("themeEditor.customCss")}
      hint={t("themeEditor.customCssHint")}
      controlId="th-css"
      wide
    >
      {#snippet below()}
        <textarea
          id="th-css"
          class="textarea mono"
          rows="7"
          bind:value={draft.css}
          spellcheck="false"
          placeholder={".nav { border-right: none; }"}></textarea>
      {/snippet}
    </SetRow>
  {/if}
</SetGroup>
