<script lang="ts">
  // The look of HUD modules: colours of the text and background, border, corners, letters. Colours
  // follow the launcher's theme unless set by hand.
  import type { HudStyle } from "../api";
  import { t } from "../i18n/index.svelte";
  import ChoiceLine from "./fields/ChoiceLine.svelte";
  import ColorLine from "./fields/ColorLine.svelte";
  import RangeLine from "./fields/RangeLine.svelte";
  import SwitchLine from "./fields/SwitchLine.svelte";

  let { style: s, onchange }: { style: HudStyle; onchange: (s: HudStyle) => void } = $props();

  const set = (patch: Partial<HudStyle>) => onchange({ ...s, ...patch });
  const word = (key: string) => t(`hudEditor.style.${key}`);
  const named = (...values: string[]) => values.map((value) => ({ value, name: word(value) }));
  const choices = (group: string, values: string[]) =>
    values.map((value) => ({ value, name: word(`${group}.${value}`) }));

  const chroma = $derived([s.text, s.background, s.border].includes("chroma"));
  const bordered = $derived(!!s.border && s.border !== "none");
</script>

<div>
  <ColorLine
    label={word("text")}
    value={s.text ?? "theme"}
    named={named("theme", "chroma")}
    onchange={(text) => set({ text })}
  />
  <ChoiceLine
    label={word("font")}
    value={s.font ?? "smooth"}
    choices={choices("fonts", ["game", "smooth"])}
    onchange={(font) => set({ font })}
  />
  <ColorLine
    label={word("background")}
    value={s.background ?? "theme"}
    named={named("theme", "none", "chroma")}
    first="#000000"
    onchange={(background) => set({ background })}
  />
  {#if s.background !== "none"}
    <RangeLine
      label={word("opacity")}
      unit="%"
      value={s.opacity ?? 55}
      min={0}
      max={100}
      onchange={(opacity) => set({ opacity })}
    />
    <ColorLine
      label={word("gradient")}
      value={s.gradient ?? "none"}
      named={named("none", "accent")}
      first="#000000"
      onchange={(gradient) => set({ gradient })}
    />
  {/if}
  <ColorLine
    label={word("border")}
    value={s.border ?? "none"}
    named={named("none", "accent", "chroma")}
    onchange={(border) => set({ border })}
  />
  {#if bordered}
    <RangeLine
      label={word("borderWidth")}
      value={s.borderWidth ?? 1}
      min={1}
      max={4}
      onchange={(borderWidth) => set({ borderWidth })}
    />
  {/if}
  {#if chroma}
    <RangeLine
      label={word("chromaSpeed")}
      value={s.chromaSpeed ?? 5}
      min={1}
      max={10}
      onchange={(chromaSpeed) => set({ chromaSpeed })}
    />
  {/if}
  {#if s.text === "chroma"}
    <SwitchLine
      label={word("chromaWave")}
      value={s.chromaWave ?? false}
      onchange={(chromaWave) => set({ chromaWave })}
    />
  {/if}
  <RangeLine
    label={word("radius")}
    value={s.radius ?? 0}
    min={0}
    max={8}
    onchange={(radius) => set({ radius })}
  />
  <RangeLine
    label={word("padding")}
    value={s.padding ?? 3}
    min={0}
    max={10}
    onchange={(padding) => set({ padding })}
  />
  <ChoiceLine
    label={word("align")}
    value={s.align ?? "left"}
    choices={choices("aligns", ["left", "center", "right"])}
    onchange={(align) => set({ align })}
  />
  <ChoiceLine
    label={word("bar")}
    value={s.bar ?? "none"}
    choices={choices("bars", ["none", "left", "top", "right", "bottom"])}
    onchange={(bar) => set({ bar })}
  />
  <SwitchLine label={word("shadow")} value={s.shadow ?? true} onchange={(shadow) => set({ shadow })} />
  <SwitchLine label={word("outline")} value={s.outline ?? false} onchange={(outline) => set({ outline })} />
  {#if s.outline}
    <ColorLine
      label={word("outlineColor")}
      value={s.outlineColor ?? "#000000"}
      named={[{ value: "#000000", name: word("black") }, ...named("accent")]}
      onchange={(outlineColor) => set({ outlineColor })}
    />
  {/if}
</div>
