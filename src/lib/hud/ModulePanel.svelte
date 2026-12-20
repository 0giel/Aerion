<script lang="ts">
  // Settings of the module picked in the HUD page: options, style, when it shows, column, timing.
  // Part of the HUD page (pages/HudEditor.svelte).
  import { typeable } from "../actions/typeable";
  import Switch from "../components/Switch.svelte";
  import MultiPick from "../components/MultiPick.svelte";
  import StyleFields from "./StyleFields.svelte";
  import { ELEMENTS, FIELDS, MODULE_IDS, TEXT_PLACEHOLDERS } from "./modules";
  import type { HudConfig, HudModule, HudStyle } from "../api";
  import { t } from "../i18n/index.svelte";

  let {
    cfg = $bindable(),
    selected,
    changed,
    effective,
    detach,
    leaderOf,
    inColumnOf,
  }: {
    cfg: HudConfig;
    selected: string;
    changed: () => void;
    effective: (m: HudModule) => HudStyle;
    detach: (m: HudModule) => void;
    leaderOf: (id: string) => string | null;
    inColumnOf: (id: string, other: string) => boolean;
  } = $props();

  const mod = (id: string): HudModule | undefined => cfg?.modules[id];
  const opt = (m: HudModule | undefined, key: string, def: string) => m?.options[key] ?? def;

  const SITUATIONS = [
    "combat",
    "underground",
    "underwater",
    "lowHealth",
    "hungry",
    "lowArmor",
    "moving",
    "sprinting",
    "sneaking",
    "flying",
    "riding",
    "falling",
    "holdingSword",
    "holdingBow",
    "holdingFood",
    "inventory",
    "survival",
    "creative",
    "night",
    "raining",
    "overworld",
    "nether",
    "end",
    "multiplayer",
    "singleplayer",
  ];
  /** Timing options of a module: key, default, max, unit step. */
  const TIMING = [
    { key: "showFor", def: 0, max: 60, step: 1, unit: "s" },
    { key: "delay", def: 0, max: 10, step: 1, unit: "s" },
    { key: "linger", def: 0, max: 30, step: 1, unit: "s" },
  ];

  function setOption(id: string, key: string, value: string) {
    const m = mod(id);
    if (!m) return;
    m.options = { ...m.options, [key]: value };
    changed();
  }

  const hasOwnStyle = (m: HudModule) =>
    Object.values(m.style ?? {}).some((v) => v !== null && v !== undefined);
</script>

{#if mod(selected)}
  {@const m = mod(selected) as HudModule}
  <section class="card col gap-3">
    <h3>{t(`hudEditor.modules.${selected}`)}</h3>
    <p class="tiny muted">{t(`hudEditor.about.${selected}`)}</p>
    <label class="range"
      ><span class="small muted">{t("hudEditor.scale")}: {m.scale}%</span>
      <input
        type="range"
        use:typeable={m.scale}
        min="25"
        max="400"
        step="5"
        value={m.scale}
        oninput={(e) => ((m.scale = Number((e.target as HTMLInputElement).value)), changed())}
      /></label
    >
    {#each FIELDS[selected] ?? [] as f (f.key)}
      {#if f.type === "toggle"}
        <Switch
          label={t(`hudEditor.options.${selected}.${f.key}`)}
          checked={opt(m, f.key, f.def) === "1"}
          onchange={(v) => setOption(selected, f.key, v ? "1" : "0")}
        />
      {:else if f.type === "text"}
        <label class="field"
          ><span class="label">{t(`hudEditor.options.${selected}.${f.key}`)}</span>
          <input
            class="input mono"
            value={opt(m, f.key, f.def)}
            maxlength="200"
            onchange={(e) => setOption(selected, f.key, (e.target as HTMLInputElement).value)}
          /></label
        >
        {#if selected === "text"}<p class="tiny muted">
            {t("hudEditor.textHint")}
            {TEXT_PLACEHOLDERS}
          </p>{/if}
      {:else if f.type === "select"}
        <div class="field">
          <span class="label">{t(`hudEditor.options.${selected}.${f.key}`)}</span>
          <div class="segmented wrap" role="group">
            {#each f.choices as ch, i (ch)}
              <button
                aria-pressed={opt(m, f.key, f.def) === ch}
                onclick={() => setOption(selected, f.key, ch)}
                >{f.labels?.[i] ?? t(`hudEditor.choices.${ch}`)}</button
              >
            {/each}
          </div>
        </div>
      {:else if f.type === "color"}
        <div class="field">
          <span class="label">{t(`hudEditor.options.${selected}.${f.key}`)}</span>
          <div class="row wrap gap-2">
            <div class="segmented" role="group">
              <button
                aria-pressed={!opt(m, f.key, f.def).startsWith("#")}
                onclick={() => setOption(selected, f.key, "accent")}>{t("hudEditor.style.accent")}</button
              >
              <button
                aria-pressed={opt(m, f.key, f.def).startsWith("#")}
                onclick={() => setOption(selected, f.key, "#ffffff")}>{t("hudEditor.style.custom")}</button
              >
            </div>
            {#if opt(m, f.key, f.def).startsWith("#")}
              <input
                type="color"
                class="pick"
                aria-label={t(`hudEditor.options.${selected}.${f.key}`)}
                value={opt(m, f.key, f.def)}
                oninput={(e) => setOption(selected, f.key, (e.target as HTMLInputElement).value)}
              />
            {/if}
          </div>
        </div>
      {:else}
        <label class="range"
          ><span class="small muted"
            >{t(`hudEditor.options.${selected}.${f.key}`)}: {opt(m, f.key, f.def)}</span
          >
          <input
            type="range"
            use:typeable={Number(opt(m, f.key, f.def))}
            min={f.min}
            max={f.max}
            value={Number(opt(m, f.key, f.def))}
            oninput={(e) => setOption(selected, f.key, (e.target as HTMLInputElement).value)}
          /></label
        >
      {/if}
    {/each}
    {#if !["bossbar", "scoreboard", "chatbox"].includes(selected)}
      <h4 class="sub">{t("hudEditor.behavior.title")}</h4>
      <div class="grid2">
        <MultiPick
          label={t("hudEditor.behavior.showWhen")}
          none="always"
          values={SITUATIONS}
          value={opt(m, "showWhen", "always")}
          labelOf={(v) => t(`hudEditor.behavior.situations.${v}`)}
          onchange={(v) => setOption(selected, "showWhen", v)}
        />
        <MultiPick
          label={t("hudEditor.behavior.hideWhen")}
          none="never"
          values={SITUATIONS}
          value={opt(m, "hideWhen", "never")}
          labelOf={(v) => t(`hudEditor.behavior.situations.${v}`)}
          onchange={(v) => setOption(selected, "hideWhen", v)}
        />
      </div>
      {#if opt(m, "showWhen", "always").includes(",")}
        <Switch
          label={t("hudEditor.behavior.showAll")}
          checked={opt(m, "showAll", "0") === "1"}
          onchange={(v) => setOption(selected, "showAll", v ? "1" : "0")}
        />
      {/if}
      <p class="tiny muted">{t("hudEditor.behavior.hint")}</p>
      <div class="grid2">
        {#each TIMING as f (f.key)}
          <label class="range"
            ><span class="small muted"
              >{t(`hudEditor.behavior.${f.key}`)}: {opt(m, f.key, String(f.def))} {f.unit}</span
            >
            <input
              type="range"
              use:typeable={Number(opt(m, f.key, String(f.def)))}
              min="0"
              max={f.max}
              step={f.step}
              value={Number(opt(m, f.key, String(f.def)))}
              oninput={(e) => setOption(selected, f.key, (e.target as HTMLInputElement).value)}
            /></label
          >
        {/each}
        <label class="range"
          ><span class="small muted">{t("hudEditor.behavior.fade")}: {opt(m, "fade", "170")} ms</span>
          <input
            type="range"
            use:typeable={Number(opt(m, "fade", "170"))}
            min="50"
            max="1500"
            step="50"
            value={Number(opt(m, "fade", "170"))}
            oninput={(e) => setOption(selected, "fade", (e.target as HTMLInputElement).value)}
          /></label
        >
      </div>
      <Switch
        label={t("hudEditor.behavior.animate")}
        checked={opt(m, "animate", "1") === "1"}
        onchange={(v) => setOption(selected, "animate", v ? "1" : "0")}
      />
      <Switch
        label={t("hudEditor.behavior.pulse")}
        checked={opt(m, "pulse", "1") === "1"}
        onchange={(v) => setOption(selected, "pulse", v ? "1" : "0")}
      />
    {/if}
    <Switch
      label={t("hudEditor.behavior.lock")}
      hint={t("hudEditor.behavior.lockHint")}
      checked={opt(m, "lock", "0") === "1"}
      onchange={(v) => setOption(selected, "lock", v ? "1" : "0")}
    />
    {#if !ELEMENTS.includes(selected)}
      <div class="grid2">
        <label class="field"
          ><span class="label">{t("hudEditor.behavior.attach")}</span>
          <select
            class="select"
            value={leaderOf(selected) ?? ""}
            onchange={(e) => {
              const v = (e.target as HTMLSelectElement).value;
              if (v) setOption(selected, "attach", v);
              else if (m) {
                detach(m);
                changed();
              }
            }}
          >
            <option value="">{t("hudEditor.choices.none")}</option>
            {#each MODULE_IDS.filter((id) => id !== selected && !ELEMENTS.includes(id) && cfg?.modules[id]?.enabled && !inColumnOf(id, selected)) as id (id)}<option
                value={id}>{t(`hudEditor.modules.${id}`)}</option
              >{/each}
          </select></label
        >
        {#if leaderOf(selected)}
          <label class="range"
            ><span class="small muted">{t("hudEditor.behavior.gap")}: {opt(m, "gap", "2")}</span>
            <input
              type="range"
              use:typeable={Number(opt(m, "gap", "2"))}
              min="0"
              max="20"
              value={Number(opt(m, "gap", "2"))}
              oninput={(e) => setOption(selected, "gap", (e.target as HTMLInputElement).value)}
            /></label
          >
        {/if}
      </div>
      {#if leaderOf(selected)}<p class="tiny muted">{t("hudEditor.behavior.attachHint")}</p>{/if}
    {/if}
    {#if !leaderOf(selected)}
      <div class="grid2">
        <label class="field"
          ><span class="label">{t("hudEditor.behavior.anchor")}</span>
          <select
            class="select"
            value={opt(m, "anchor", "free")}
            onchange={(e) => setOption(selected, "anchor", (e.target as HTMLSelectElement).value)}
          >
            {#each ["free", "tl", "t", "tr", "l", "c", "r", "bl", "b", "br"] as v (v)}<option value={v}
                >{t(`hudEditor.behavior.anchors.${v}`)}</option
              >{/each}
          </select></label
        >
        {#if opt(m, "anchor", "free") !== "free"}
          <label class="range"
            ><span class="small muted">{t("hudEditor.behavior.margin")}: {opt(m, "margin", "4")}</span>
            <input
              type="range"
              use:typeable={Number(opt(m, "margin", "4"))}
              min="0"
              max="40"
              value={Number(opt(m, "margin", "4"))}
              oninput={(e) => setOption(selected, "margin", (e.target as HTMLInputElement).value)}
            /></label
          >
        {/if}
      </div>
    {/if}
    <Switch
      label={t("hudEditor.ownStyle")}
      hint={t("hudEditor.ownStyleHint")}
      checked={hasOwnStyle(m)}
      onchange={(v) => ((m.style = v ? { ...(cfg?.style ?? {}) } : {}), changed())}
    />
    {#if hasOwnStyle(m)}
      <StyleFields style={effective(m)} onchange={(s) => ((m.style = s), changed())} />
    {/if}
  </section>
{/if}

<style>
  .grid2 {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
  }
  .sub {
    margin: var(--sp-2) 0 0;
    font-size: 0.9rem;
  }
  .range {
    display: flex;
    flex-direction: column;
    gap: 0.2rem;
  }
  .pick {
    width: 2.4rem;
    height: 1.9rem;
    padding: 0;
    border: 1px solid var(--c-border);
    border-radius: var(--r-sm);
    background: none;
    cursor: pointer;
  }
</style>
