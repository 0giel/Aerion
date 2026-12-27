<script lang="ts">
  // Picks a colour: a square of its shades, a bar of hues, how see-through it is (for a colour that
  // already is) and the code. The square also listens to the arrow keys.
  import { untrack } from "svelte";
  import { fromHsva, parseColor, toHex, toHsva } from "../theme/color";
  import { t } from "../i18n/index.svelte";

  let { value, onpick, label }: { value: string; onpick: (hex: string) => void; label: string } = $props();

  // Kept here, since a grey has no hue and black has nothing: dragging through them must not lose it.
  let c = $state(toHsva(parseColor(untrack(() => value))));
  const seeThrough = $derived(parseColor(value).a < 1 || c.a < 1);
  $effect(() => {
    const now = parseColor(value);
    untrack(() => {
      if (toHex(now) !== toHex(fromHsva(c))) c = toHsva(now);
    });
  });

  function set(patch: Partial<typeof c>) {
    c = { ...c, ...patch };
    onpick(toHex(fromHsva(c)));
  }
  const unit = (n: number) => Math.min(1, Math.max(0, n));
  function drag(e: PointerEvent) {
    const at = (e.currentTarget as HTMLElement).getBoundingClientRect();
    set({ s: unit((e.clientX - at.left) / at.width), v: 1 - unit((e.clientY - at.top) / at.height) });
  }
  function key(e: KeyboardEvent) {
    const step = e.shiftKey ? 0.1 : 0.02;
    const [x, y] =
      { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, 1], ArrowDown: [0, -1] }[e.key] ?? [];
    if (x === undefined || y === undefined) return;
    e.preventDefault();
    set({ s: unit(c.s + x * step), v: unit(c.v + y * step) });
  }
</script>

<div class="picker">
  <div
    class="shades"
    role="slider"
    tabindex="0"
    aria-label={label}
    aria-valuenow={Math.round(c.v * 100)}
    aria-valuetext={value}
    style:--hue={c.h}
    onpointerdown={(e) => {
      e.currentTarget.setPointerCapture(e.pointerId);
      drag(e);
    }}
    onpointermove={(e) => e.buttons && drag(e)}
    onkeydown={key}
  >
    <span class="dot" style:left="{c.s * 100}%" style:top="{(1 - c.v) * 100}%"></span>
  </div>
  <input
    class="hue"
    type="range"
    min="0"
    max="359"
    value={c.h}
    aria-label={t("themeEditor.hue")}
    oninput={(e) => set({ h: e.currentTarget.valueAsNumber })}
  />
  <div class="foot">
    <input
      class="code mono"
      {value}
      spellcheck="false"
      maxlength="32"
      aria-label={t("themeEditor.code")}
      onchange={(e) => {
        const v = e.currentTarget.value.trim();
        if (CSS.supports("color", v)) onpick(v);
        else e.currentTarget.value = value;
      }}
    />
    {#if seeThrough}
      <label
        >{t("themeEditor.opacity")}
        <input
          type="range"
          min="0"
          max="1"
          step="0.01"
          value={c.a}
          oninput={(e) => set({ a: e.currentTarget.valueAsNumber })}
        /></label
      >
    {/if}
  </div>
</div>

<style>
  .picker {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.7rem;
    min-height: 0;
  }
  .shades {
    position: relative;
    flex: 1;
    min-height: 4rem;
    border-radius: 0.8rem;
    background:
      linear-gradient(transparent, #000), linear-gradient(90deg, #fff, transparent), hsl(var(--hue) 100% 50%);
    cursor: crosshair;
    touch-action: none;
  }
  .dot {
    position: absolute;
    width: 1.3rem;
    height: 1.3rem;
    border: 3px solid #fff;
    border-radius: 50%;
    box-shadow:
      0 0 0 1px rgb(0 0 0 / 0.5),
      inset 0 0 0 1px rgb(0 0 0 / 0.5);
    transform: translate(-50%, -50%);
    pointer-events: none;
  }
  .hue {
    flex: none;
    height: 1.1rem;
    margin: 0;
    border-radius: 99px;
    appearance: none;
    background: linear-gradient(90deg, #f00, #ff0, #0f0, #0ff, #00f, #f0f, #f00);
    cursor: pointer;
  }
  .hue::-webkit-slider-runnable-track {
    background: none;
  }
  .hue::-webkit-slider-thumb {
    width: 1.1rem;
    height: 1.1rem;
    margin: 0;
    border: 3px solid #fff;
    border-radius: 50%;
    appearance: none;
    background: transparent;
    box-shadow: 0 0 0 1px rgb(0 0 0 / 0.5);
  }
  .foot {
    display: flex;
    flex: none;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.4rem 1rem;
    font-size: 0.84rem;
  }
  .code {
    width: 8rem;
    padding: 0.35rem 0.6rem;
    border: 0;
    border-radius: 0.5rem;
    background: rgb(0 0 0 / 0.35);
    color: #fff;
  }
  label {
    display: flex;
    flex: 1;
    align-items: center;
    gap: 0.6rem;
    min-width: 9rem;
  }
</style>
