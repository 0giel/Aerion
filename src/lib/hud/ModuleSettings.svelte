<script lang="ts">
  // The settings of one HUD module: its own options first, and behind their names when it shows, where
  // it stands and its own look. Size and place are also under the game's picture (QuickBar.svelte).
  import MultiPick from "../components/MultiPick.svelte";
  import { t } from "../i18n/index.svelte";
  import type { HudModule } from "../api";
  import ChoiceLine from "./fields/ChoiceLine.svelte";
  import ColorLine from "./fields/ColorLine.svelte";
  import Line from "./fields/Line.svelte";
  import RangeLine from "./fields/RangeLine.svelte";
  import Section from "./fields/Section.svelte";
  import SwitchLine from "./fields/SwitchLine.svelte";
  import type { Hud } from "./hud.svelte";
  import { ELEMENTS, FIELDS, SITUATIONS, TEXT_PLACEHOLDERS, TIMING } from "./modules";
  import StyleFields from "./StyleFields.svelte";

  let { hud, id, m }: { hud: Hud; id: string; m: HudModule } = $props();

  /** The game draws these itself, whenever it wants. */
  const TIMELESS = ["bossbar", "scoreboard", "chatbox"];

  const opt = (key: string, dflt: string) => hud.option(id, key, dflt);
  const set = (key: string, value: string) => hud.setOption(id, key, value);
  const behavior = (key: string) => t(`hudEditor.behavior.${key}`);
  const situation = (v: string) => t(`hudEditor.behavior.situations.${v}`);
  const module = (of: string) => t(`hudEditor.modules.${of}`);

  /** Situations picked for "show only" or "hide when" in a few words. */
  function few(value: string): string {
    const [first, ...rest] = value.split(",");
    return situation(first) + (rest.length ? ` +${rest.length}` : "");
  }
  const showWhen = $derived(opt("showWhen", "always"));
  const hideWhen = $derived(opt("hideWhen", "never"));
  const when = $derived(
    showWhen !== "always" || hideWhen === "never"
      ? few(showWhen)
      : `${behavior("hideWhen")}: ${few(hideWhen)}`,
  );
  const leader = $derived(hud.leaderOf(id));
  const anchor = $derived(hud.anchor(id));
  const where = $derived(
    leader ? t("hudEditor.follows", { name: module(leader) }) : behavior(`anchors.${anchor}`),
  );
  const own = $derived(hud.hasOwnStyle(m));
  const accent = [{ value: "accent", name: t("hudEditor.style.accent") }];
</script>

<div class="settings">
  {#each FIELDS[id] ?? [] as f (f.key)}
    {@const label = t(`hudEditor.options.${id}.${f.key}`)}
    {@const value = opt(f.key, f.def)}
    {#if f.type === "toggle"}
      <SwitchLine {label} value={value === "1"} onchange={(on) => set(f.key, on ? "1" : "0")} />
    {:else if f.type === "number"}
      <RangeLine
        {label}
        value={Number(value)}
        min={f.min}
        max={f.max}
        onchange={(n) => set(f.key, String(n))}
      />
    {:else if f.type === "select"}
      <ChoiceLine
        {label}
        {value}
        choices={f.choices.map((c, i) => ({ value: c, name: f.labels?.[i] ?? t(`hudEditor.choices.${c}`) }))}
        onchange={(c) => set(f.key, c)}
      />
    {:else if f.type === "color"}
      <ColorLine {label} {value} named={accent} onchange={(c) => set(f.key, c)} />
    {:else}
      <Line {label} hint={id === "text" ? `${t("hudEditor.textHint")} ${TEXT_PLACEHOLDERS}` : ""}>
        <input
          class="input mono"
          {value}
          maxlength="200"
          aria-label={label}
          onchange={(e) => set(f.key, e.currentTarget.value)}
        />
      </Line>
    {/if}
  {/each}

  {#if !TIMELESS.includes(id)}
    <Section title={behavior("title")} says={when}>
      <div class="picks">
        <MultiPick
          label={behavior("showWhen")}
          none="always"
          values={SITUATIONS}
          value={showWhen}
          labelOf={situation}
          onchange={(v) => set("showWhen", v)}
        />
        <MultiPick
          label={behavior("hideWhen")}
          none="never"
          values={SITUATIONS}
          value={hideWhen}
          labelOf={situation}
          onchange={(v) => set("hideWhen", v)}
        />
      </div>
      {#if showWhen.includes(",")}
        <SwitchLine
          label={behavior("showAll")}
          value={opt("showAll", "0") === "1"}
          onchange={(on) => set("showAll", on ? "1" : "0")}
        />
      {/if}
      {#each TIMING as { key, def, ...range } (key)}
        <RangeLine
          label={behavior(key)}
          {...range}
          value={Number(opt(key, def))}
          onchange={(n) => set(key, String(n))}
        />
      {/each}
      <p>{behavior("hint")}</p>
      {#each ["animate", "pulse"] as key (key)}
        <SwitchLine
          label={behavior(key)}
          value={opt(key, "1") === "1"}
          onchange={(on) => set(key, on ? "1" : "0")}
        />
      {/each}
    </Section>
  {/if}

  <Section title={t("hudEditor.place")} says={where}>
    {#if !ELEMENTS.includes(id)}
      <Line label={behavior("attach")} hint={leader ? behavior("attachHint") : ""}>
        <select
          class="select"
          aria-label={behavior("attach")}
          value={leader ?? ""}
          onchange={(e) => hud.attach(id, e.currentTarget.value)}
        >
          <option value="">{t("hudEditor.choices.none")}</option>
          {#each hud.leadersFor(id) as other (other)}<option value={other}>{module(other)}</option>{/each}
        </select>
      </Line>
    {/if}
    {#if leader}
      <RangeLine
        label={behavior("gap")}
        value={Number(opt("gap", "2"))}
        min={0}
        max={20}
        onchange={(n) => set("gap", String(n))}
      />
    {:else}
      <Line label={behavior("anchor")}>
        <select
          class="select"
          aria-label={behavior("anchor")}
          value={anchor}
          onchange={(e) => hud.setAnchor(id, e.currentTarget.value)}
        >
          {#each ["free", "tl", "t", "tr", "l", "c", "r", "bl", "b", "br"] as v (v)}
            <option value={v}>{behavior(`anchors.${v}`)}</option>
          {/each}
        </select>
      </Line>
      {#if anchor !== "free"}
        <RangeLine
          label={behavior("margin")}
          value={Number(opt("margin", "4"))}
          min={0}
          max={40}
          onchange={(n) => set("margin", String(n))}
        />
      {/if}
    {/if}
    <SwitchLine
      label={behavior("lock")}
      hint={behavior("lockHint")}
      value={hud.locked(id)}
      onchange={(on) => set("lock", on ? "1" : "0")}
    />
  </Section>

  <Section title={t("hudEditor.ownStyle")} says={t(own ? "hudEditor.style.custom" : "hudEditor.shared")}>
    <SwitchLine
      label={t("hudEditor.ownStyle")}
      hint={t("hudEditor.ownStyleHint")}
      value={own}
      onchange={(on) => ((m.style = on ? { ...hud.cfg?.style } : {}), hud.changed())}
    />
    {#if own}<StyleFields style={hud.styleOf(m)} onchange={(s) => ((m.style = s), hud.changed())} />{/if}
  </Section>
</div>

<style>
  .picks {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--sp-3);
    padding: var(--sp-3) 0;
  }
  p {
    margin: 0;
    padding: var(--sp-2) 0;
    border-top: 1px solid var(--c-border);
    font-size: 0.84rem;
    color: var(--c-text-muted);
  }
</style>
