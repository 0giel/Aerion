<script lang="ts">
  import Skeleton from "../components/Skeleton.svelte";
  import { tick } from "svelte";
  // HUD modules and game features of the Aerion mod. The preview stands for the game screen:
  // modules are dragged into place there; everything else is set on the right. Changes are saved
  // as they are made and a running game picks them up within a second. The parts on the right
  // live in ../hud/: ProfileBar, ModulePanel (the picked module) and FeaturePanel (game features).
  import Switch from "../components/Switch.svelte";
  import StyleFields from "../hud/StyleFields.svelte";
  import ProfileBar from "../hud/ProfileBar.svelte";
  import ModulePanel from "../hud/ModulePanel.svelte";
  import FeaturePanel from "../hud/FeaturePanel.svelte";
  import { ELEMENTS, MODULE_IDS, PRESETS, sample } from "../hud/modules";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, errorMessage, type HudConfig, type HudModule, type HudStyle } from "../api";
  import { t } from "../i18n/index.svelte";
  import { themes } from "../theme/engine.svelte";
  import { modVersionsText } from "../aerionMod";

  let cfg = $state<HudConfig | null>(null);
  let selected = $state<string>("fps");
  let timer: ReturnType<typeof setTimeout> | undefined;

  function load() {
    commands
      .getHudConfig()
      .then((c) => (cfg = c))
      .catch((e) => toasts.error(errorMessage(e)));
  }

  // The in-game editor writes the same file: coming back to the launcher picks up its layout, so
  // a later change here doesn't put modules back where they were.
  $effect(() => {
    load();
    const refresh = () => {
      if (timer === undefined) load();
    };
    window.addEventListener("focus", refresh);
    return () => window.removeEventListener("focus", refresh);
  });

  function changed() {
    clearTimeout(timer);
    const snapshot = $state.snapshot(cfg);
    timer = setTimeout(() => {
      timer = undefined;
      if (snapshot) commands.saveHudConfig(snapshot).catch((e) => toasts.error(errorMessage(e)));
    }, 350);
  }

  const mod = (id: string): HudModule | undefined => cfg?.modules[id];
  const opt = (m: HudModule | undefined, key: string, def: string) => m?.options[key] ?? def;

  /** Effective style of a module: its own values over the shared ones. */
  function effective(m: HudModule): HudStyle {
    const s = cfg?.style ?? {};
    const own = Object.fromEntries(
      Object.entries(m.style ?? {}).filter(([, v]) => v !== null && v !== undefined),
    );
    return { ...s, ...own };
  }

  // --- preview -----------------------------------------------------------------------------
  let canvas = $state<HTMLDivElement | undefined>();
  let canvasW = $state(0);
  /** Canvas pixels per GUI pixel (a 1280×720 window at GUI scale 3 is 427 GUI pixels wide). */
  const k = $derived(canvasW / 427);

  /** The module `id` sits under in a column (`options.attach`), as the mod reads it. */
  function leaderOf(id: string): string | null {
    const lead = cfg?.modules[id]?.options.attach;
    if (!lead || lead === id || ELEMENTS.includes(id) || ELEMENTS.includes(lead) || !cfg?.modules[lead])
      return null;
    return lead;
  }

  /** True when `id` is `other` or sits (maybe further down) in `other`'s column. */
  function inColumnOf(id: string, other: string): boolean {
    let cur: string | null = id;
    for (let i = 0; cur && i <= 12; i++) {
      if (cur === other) return true;
      cur = leaderOf(cur);
    }
    return false;
  }

  /** Canvas places of modules in a column, laid out as the mod does (`Hud.place`). */
  let stacked = $state<Record<string, { left: number; top: number }>>({});

  async function layoutColumns() {
    await tick();
    if (!cfg || !canvas) return;
    const c = canvas.getBoundingClientRect();
    const rects: Record<string, DOMRect> = {};
    for (const el of canvas.querySelectorAll<HTMLElement>(".box[data-id]"))
      rects[el.dataset.id ?? ""] = el.getBoundingClientRect();
    type Box = { x: number; y: number; w: number; h: number; shown: boolean; align: number; up: boolean };
    const placed: Record<string, Box> = {};
    const out: Record<string, { left: number; top: number }> = {};
    const place = (id: string, depth: number): Box => {
      const done = placed[id];
      if (done) return done;
      const r = rects[id];
      const w = r?.width ?? 0;
      const h = r?.height ?? 0;
      const lead = depth < 12 ? leaderOf(id) : null;
      let b: Box;
      if (!lead) {
        const m = cfg?.modules[id];
        const x = r ? r.left - c.left : ((m?.x ?? 0) / 1000) * c.width;
        const y = r ? r.top - c.top : ((m?.y ?? 0) / 1000) * c.height;
        const cx = x + w / 2;
        const cy = y + h / 2;
        b = {
          x,
          y,
          w,
          h,
          shown: !!r,
          align: cx > c.width * 0.6 ? 2 : cx > c.width * 0.4 ? 1 : 0,
          up: cy > (c.height * 2) / 3,
        };
      } else {
        const lb = place(lead, depth + 1);
        // A switched-off module above gives up its room, so the ones below move up.
        const room = lb.shown ? lb.h + Number(cfg?.modules[id]?.options.gap ?? 2) * k : 0;
        let x = lb.align === 0 ? lb.x : lb.align === 2 ? lb.x + lb.w - w : lb.x + (lb.w - w) / 2;
        let y = lb.up ? lb.y + lb.h - room - h : lb.y + room;
        x = Math.max(0, Math.min(c.width - w, x));
        y = Math.max(0, Math.min(c.height - h, y));
        b = { x, y, w, h, shown: !!r, align: lb.align, up: lb.up };
        if (r) out[id] = { left: x, top: y };
      }
      placed[id] = b;
      return b;
    };
    for (const id of Object.keys(rects)) place(id, 0);
    stacked = out;
  }

  $effect(() => {
    if (!cfg) return;
    // Laid out again whenever a module or the preview's size changes.
    void JSON.stringify(cfg.modules);
    void canvasW;
    void layoutColumns();
  });

  /** Takes a module out of its column (it is dragged or nudged away). */
  function detach(m: HudModule) {
    if (m.options.attach === undefined) return;
    const rest = { ...m.options };
    delete rest.attach;
    m.options = rest;
  }

  /** Guide lines shown while a module snaps to the screen's or another module's edge or middle. */
  let guides = $state<{ x: number | null; y: number | null }>({ x: null, y: null });
  const SNAP = 6;

  /** `pos` moved to the nearest line by the box's start, middle or end; returns it and the line. */
  function snap(pos: number, size: number, lines: number[]): [number, number | null] {
    let best = SNAP + 1;
    let result = pos;
    let guide: number | null = null;
    for (const line of lines) {
      for (const off of [0, size / 2, size]) {
        const d = line - (pos + off);
        if (Math.abs(d) < best) {
          best = Math.abs(d);
          result = pos + d;
          guide = line;
        }
      }
    }
    return [result, guide];
  }

  /** Modules picked together with Shift + click: dragging one of them moves them all. */
  let picked = $state<string[]>([]);
  const locked = (id: string) => opt(mod(id), "lock", "0") === "1";

  /** Several picked modules follow the pointer together (locked ones and ones in a column stay). */
  function startGroupDrag(e: PointerEvent, el: HTMLElement) {
    if (!canvas) return;
    el.setPointerCapture(e.pointerId);
    const c = canvas.getBoundingClientRect();
    const [x0, y0] = [e.clientX, e.clientY];
    const start = picked
      .filter((id) => !locked(id) && !leaderOf(id))
      .map((id) => {
        const r = canvas!.querySelector<HTMLElement>(`.box[data-id="${id}"]`)?.getBoundingClientRect();
        return r ? { id, left: r.left - c.left, top: r.top - c.top, w: r.width, h: r.height } : null;
      })
      .filter((v) => v !== null);
    const move = (ev: PointerEvent) => {
      for (const s of start) {
        const m = mod(s.id);
        if (!m) continue;
        if (m.options.anchor && m.options.anchor !== "free") m.options = { ...m.options, anchor: "free" };
        const left = s.left + ev.clientX - x0;
        const top = s.top + ev.clientY - y0;
        m.x = Math.round(Math.min(1, Math.max(0, left / Math.max(1, c.width - s.w))) * 1000);
        m.y = Math.round(Math.min(1, Math.max(0, top / Math.max(1, c.height - s.h))) * 1000);
      }
    };
    const up = () => {
      el.removeEventListener("pointermove", move);
      el.removeEventListener("pointerup", up);
      changed();
    };
    el.addEventListener("pointermove", move);
    el.addEventListener("pointerup", up);
  }

  function startDrag(e: PointerEvent, id: string) {
    const m = mod(id);
    if (!m || !canvas || e.button !== 0) return;
    const el = e.currentTarget as HTMLElement;
    if (e.shiftKey) {
      // Shift + click: the module joins or leaves the group.
      const base = picked.length === 0 && selected && selected !== id ? [selected] : picked;
      picked = base.includes(id) ? base.filter((p) => p !== id) : [...base, id];
      selected = id;
      if (picked.length > 1) startGroupDrag(e, el);
      return;
    }
    if (picked.length > 1 && picked.includes(id)) {
      selected = id;
      startGroupDrag(e, el);
      return;
    }
    picked = [];
    selected = id;
    // A locked module is picked (its settings show) but stays where it is.
    if (locked(id)) return;
    el.setPointerCapture(e.pointerId);
    const c = canvas.getBoundingClientRect();
    const b = el.getBoundingClientRect();
    const [x0, y0] = [e.clientX, e.clientY];
    const [left0, top0] = [b.left - c.left, b.top - c.top];
    // Where the other modules are, so this one can sit flush against them.
    const others = [...canvas.querySelectorAll<HTMLElement>(".box")]
      .filter((o) => o !== el)
      .map((o) => o.getBoundingClientRect());
    const xs = [
      0,
      c.width / 2,
      c.width,
      ...others.flatMap((o) => [o.left - c.left, o.right - c.left, (o.left + o.right) / 2 - c.left]),
    ];
    const ys = [
      0,
      c.height / 2,
      c.height,
      ...others.flatMap((o) => [o.top - c.top, o.bottom - c.top, (o.top + o.bottom) / 2 - c.top]),
    ];
    const move = (ev: PointerEvent) => {
      detach(m);
      if (m.options.anchor && m.options.anchor !== "free") m.options = { ...m.options, anchor: "free" };
      const freeW = Math.max(1, c.width - b.width);
      const freeH = Math.max(1, c.height - b.height);
      let left = left0 + ev.clientX - x0;
      let top = top0 + ev.clientY - y0;
      // Alt turns snapping off for fine placement.
      if (ev.altKey) {
        guides = { x: null, y: null };
      } else {
        const [sx, gx] = snap(left, b.width, xs);
        const [sy, gy] = snap(top, b.height, ys);
        [left, top, guides] = [sx, sy, { x: gx, y: gy }];
      }
      m.x = Math.round(Math.min(1, Math.max(0, left / freeW)) * 1000);
      m.y = Math.round(Math.min(1, Math.max(0, top / freeH)) * 1000);
    };
    const up = () => {
      el.removeEventListener("pointermove", move);
      el.removeEventListener("pointerup", up);
      guides = { x: null, y: null };
      changed();
    };
    el.addEventListener("pointermove", move);
    el.addEventListener("pointerup", up);
  }

  function nudge(e: KeyboardEvent, id: string) {
    const m = mod(id);
    const d = { ArrowLeft: [-10, 0], ArrowRight: [10, 0], ArrowUp: [0, -10], ArrowDown: [0, 10] }[e.key];
    if (!m || !d) return;
    e.preventDefault();
    if (locked(id)) return;
    detach(m);
    if (m.options.anchor && m.options.anchor !== "free") m.options = { ...m.options, anchor: "free" };
    m.x = Math.min(1000, Math.max(0, m.x + d[0] * (e.shiftKey ? 5 : 1)));
    m.y = Math.min(1000, Math.max(0, m.y + d[1] * (e.shiftKey ? 5 : 1)));
    changed();
  }

  /** The game menu's look (Glass, Solid, Vanilla, Neon); the theme background follows it, as in the game. */
  function menuLook(): string {
    const o = cfg?.features.menus.options ?? {};
    return o.look || (o.buttons === "0" ? "lookBlocky" : "lookTheme");
  }

  /** CSS for a module box in the preview, from its effective style. */
  function boxStyle(m: HudModule, id: string): string {
    const look = effective(m).background === "theme" ? menuLook() : "lookTheme";
    const s: HudStyle = { ...effective(m) };
    if (look === "lookBlocky") s.background = "#000000";
    if (look !== "lookTheme" && !s.radius) s.radius = look === "lookBlocky" ? 0 : 3;
    const kk = k * (m.scale / 100);
    const alpha = look === "lookSolid" ? 1 : look === "lookBlocky" ? 0.47 : (s.opacity ?? 55) / 100;
    // A sample colour stands in for chroma, which only moves in the game.
    const chroma = "hsl(290 90% 70%)";
    const bg =
      s.background === "none"
        ? "transparent"
        : s.background === "chroma"
          ? `color-mix(in srgb, ${chroma} ${alpha * 100}%, transparent)`
          : s.background === "theme"
            ? look === "lookNeon"
              ? `color-mix(in srgb, color-mix(in srgb, var(--c-surface) 55%, #000) ${alpha * 100}%, transparent)`
              : `color-mix(in srgb, var(--c-surface) ${alpha * 100}%, transparent)`
            : `color-mix(in srgb, ${s.background} ${alpha * 100}%, transparent)`;
    const text =
      s.text === "chroma"
        ? chroma
        : s.text && s.text.startsWith("#")
          ? s.text
          : s.background === "none" || look === "lookBlocky"
            ? "#ffffff"
            : "var(--c-text)";
    const border =
      (!s.border || s.border === "none") && look === "lookGlass"
        ? "color-mix(in srgb, color-mix(in srgb, var(--c-surface) 65%, var(--c-text)) 56%, transparent)"
        : (!s.border || s.border === "none") && look === "lookNeon"
          ? "color-mix(in srgb, var(--c-accent) 69%, transparent)"
          : !s.border || s.border === "none"
            ? "transparent"
            : s.border === "accent"
              ? "var(--c-accent)"
              : s.border === "chroma"
                ? chroma
                : s.border;
    const anchor = m.options.anchor ?? "free";
    const spot =
      anchor === "free"
        ? { x: m.x / 10, y: m.y / 10, dx: 0, dy: 0 }
        : (() => {
            const gap = Number(m.options.margin ?? 4) * k;
            const ax = anchor.includes("l") ? 0 : anchor.includes("r") ? 100 : 50;
            const ay = anchor.includes("t") ? 0 : anchor.includes("b") ? 100 : 50;
            return {
              x: ax,
              y: ay,
              dx: ax === 0 ? gap : ax === 100 ? -gap : 0,
              dy: ay === 0 ? gap : ay === 100 ? -gap : 0,
            };
          })();
    const shade =
      s.background !== "none" && s.gradient && s.gradient !== "none"
        ? s.gradient === "accent"
          ? "var(--c-accent)"
          : s.gradient
        : null;
    const px = 2 * kk;
    const barColor = !s.border || s.border === "none" ? "var(--c-accent)" : border;
    const bar =
      {
        left: `inset ${px}px 0 0 ${barColor}`,
        right: `inset ${-px}px 0 0 ${barColor}`,
        top: `inset 0 ${px}px 0 ${barColor}`,
        bottom: `inset 0 ${-px}px 0 ${barColor}`,
      }[s.bar ?? "none"] ?? "none";
    const oc =
      s.outlineColor === "accent"
        ? "var(--c-accent)"
        : s.outlineColor?.startsWith("#")
          ? s.outlineColor
          : "#000";
    const edge = `${kk}px 0 0 ${oc}, ${-kk}px 0 0 ${oc}, 0 ${kk}px 0 ${oc}, 0 ${-kk}px 0 ${oc}`;
    const column = leaderOf(id) ? stacked[id] : undefined;
    return [
      ...(column
        ? [`left:${column.left}px`, `top:${column.top}px`, "transform:none"]
        : [
            `left:calc(${spot.x}% + ${spot.dx}px)`,
            `top:calc(${spot.y}% + ${spot.dy}px)`,
            `transform:translate(${-spot.x}%, ${-spot.y}%)`,
          ]),
      `--kk:${kk}px`,
      shade
        ? `background:linear-gradient(${bg}, color-mix(in srgb, ${shade} ${alpha * 100}%, transparent))`
        : `background:${bg}`,
      `box-shadow:${bar}`,
      `color:${text}`,
      `border:${kk * (s.borderWidth ?? 1)}px solid ${border}`,
      `font-family:${s.font === "game" ? "monospace" : "var(--font-ui, Inter, sans-serif)"}`,
      `--box-r:${(s.radius ?? 0) * kk}px`,
      `border-radius:var(--box-r)`,
      `padding:${(s.padding ?? 3) * kk}px`,
      `text-align:${s.align ?? "left"}`,
      `text-shadow:${s.outline ? edge : s.shadow === false ? "none" : `${kk}px ${kk}px 0 rgb(0 0 0 / 0.55)`}`,
    ].join(";");
  }

  /** Uses a ready layout in a profile of its name, as the sets in the game do: the player's own
   *  layout stays in its profile, and one changed since is used as it was left. */
  async function applyPreset(id: string) {
    if (!cfg) return;
    const name = t(`hudEditor.presets.${id}`);
    const made = cfg.profiles?.some((p) => p.name === name);
    try {
      const own = $state.snapshot(cfg) as HudConfig;
      const next = await commands.switchHudProfile(own, name, t("hudEditor.profiles.main"));
      cfg = made ? next : PRESETS[id](next);
    } catch (e) {
      toasts.error(errorMessage(e));
      return;
    }
    changed();
    toasts.success(t("hudEditor.presetApplied", { name }));
  }
</script>

<div class="page hud">
  <header class="page-header">
    <h1 class="grow">{t("hudEditor.title")}</h1>
  </header>
  <p class="hint">{t("hudEditor.intro", { versions: modVersionsText() })}</p>

  {#if cfg}
    <div class="row wrap gap-2">
      <Switch
        label={t("hudEditor.enabled")}
        checked={cfg.enabled}
        onchange={(v) => cfg && ((cfg.enabled = v), changed())}
      />
      <Switch
        label={t("hudEditor.animations")}
        checked={cfg.animations ?? (themes.active.motion.enabled && themes.active.motion.effects)}
        onchange={(v) => cfg && ((cfg.animations = v), changed())}
      />
      <span class="grow"></span>
      <span class="small muted">{t("hudEditor.presetsLabel")}</span>
      {#each Object.keys(PRESETS) as p (p)}
        <button class="btn sm" onclick={() => applyPreset(p)}>{t(`hudEditor.presets.${p}`)}</button>
      {/each}
    </div>

    <ProfileBar bind:cfg {changed} />

    <div class="layout">
      <div class="col gap-2 stage">
        <span class="tiny muted">{t("hudEditor.pickHint")}</span>
        <div class="screen" bind:this={canvas} bind:clientWidth={canvasW} class:off={!cfg.enabled}>
          {#if guides.x !== null}<div class="guide v" style:left="{guides.x}px"></div>{/if}
          {#if guides.y !== null}<div class="guide h" style:top="{guides.y}px"></div>{/if}
          <div class="crosshair"></div>
          <div class="hotbar"></div>
          {#each MODULE_IDS as id (id)}
            {@const m = cfg.modules[id]}
            {#if m?.enabled}
              <button
                class="box"
                class:sel={selected === id}
                class:picked={picked.length > 1 && picked.includes(id)}
                class:locked={locked(id)}
                style={boxStyle(m, id)}
                data-id={id}
                aria-label={t(`hudEditor.modules.${id}`)}
                onpointerdown={(e) => startDrag(e, id)}
                onkeydown={(e) => nudge(e, id)}
                onclick={(e) => {
                  if (!e.shiftKey) selected = id;
                }}
              >
                {#if id === "keystrokes"}
                  <span class="keys" style:--key={Number(opt(m, "keySize", "18"))}>
                    <span></span><span class="key">W</span><span></span>
                    <span class="key">A</span><span class="key">S</span><span class="key">D</span>
                    {#if opt(m, "mouse", "1") === "1"}<span class="key wide">LMB</span><span class="key wide"
                        >RMB</span
                      >{/if}
                    {#if opt(m, "space", "1") === "1"}<span class="key space"></span>{/if}
                  </span>
                {:else if id === "armor"}
                  <span class="armor" class:horizontal={opt(m, "layout", "vertical") === "horizontal"}>
                    {#each [100, 86, 72, 95] as d, i (i)}<span class="piece"
                        ><span class="item"></span>{opt(m, "durability", "percent") === "none"
                          ? ""
                          : opt(m, "durability", "percent") === "value"
                            ? d * 5
                            : `${d}%`}</span
                      >{/each}
                  </span>
                {:else if id === "minimap"}
                  <span
                    class="map"
                    class:round={opt(m, "shape", "square") === "round"}
                    style:--size={Number(opt(m, "size", "80"))}
                  ></span>
                {:else}
                  {#each sample(id, (key, def) => opt(m, key, def)) as line, i (i)}<span class="line"
                      >{line}</span
                    >{/each}
                {/if}
              </button>
            {/if}
          {/each}
        </div>
        <span class="tiny muted">{t("hudEditor.previewHint")}</span>
      </div>

      <aside class="side col gap-3">
        <section class="card col gap-2">
          <h3>{t("hudEditor.modulesTitle")}</h3>
          <ul class="mods">
            {#each MODULE_IDS as id (id)}
              {@const m = cfg.modules[id]}
              {#if m}
                <li class:sel={selected === id}>
                  <input
                    type="checkbox"
                    aria-label={t(`hudEditor.modules.${id}`)}
                    checked={m.enabled}
                    onchange={(e) => ((m.enabled = (e.target as HTMLInputElement).checked), changed())}
                  />
                  <button class="name" onclick={() => (selected = id)}>{t(`hudEditor.modules.${id}`)}</button>
                </li>
              {/if}
            {/each}
          </ul>
        </section>

        <ModulePanel bind:cfg {selected} {changed} {effective} {detach} {leaderOf} {inColumnOf} />
        <section class="card col gap-3">
          <h3>{t("hudEditor.sharedStyle")}</h3>
          <StyleFields presets style={cfg.style} onchange={(s) => cfg && ((cfg.style = s), changed())} />
        </section>
        <FeaturePanel bind:cfg {changed} />
      </aside>
    </div>
  {:else}
    <Skeleton rows={4} height="3rem" />
  {/if}
</div>

<style>
  .guide {
    position: absolute;
    z-index: 5;
    background: var(--c-accent);
    pointer-events: none;
  }
  .guide.v {
    top: 0;
    bottom: 0;
    width: 1px;
  }
  .guide.h {
    left: 0;
    right: 0;
    height: 1px;
  }
  .hud {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
    padding-bottom: var(--sp-5);
  }
  .layout {
    display: grid;
    /* The game's picture is as large as fits in the window whole; the settings take the rest. */
    grid-template-columns: minmax(0, calc((100vh - 11rem) * 16 / 9)) minmax(22rem, 1fr);
    gap: var(--sp-4);
    align-items: start;
  }
  /* As tall as the settings beside it, so the preview stays in view while they scroll. */
  .stage {
    align-self: stretch;
  }
  @media (max-width: 1100px) {
    .layout {
      grid-template-columns: 1fr;
    }
    .stage {
      align-self: start;
    }
  }
  .screen {
    position: sticky;
    top: 0;
    aspect-ratio: 16 / 9;
    border-radius: var(--r-md);
    overflow: hidden;
    background:
      linear-gradient(to bottom, #78a7ff 0%, #a8c8ff 48%, transparent 48%),
      linear-gradient(to bottom, #5f9a3c 48%, #4b7d2e 70%, #3d5f27 100%);
    border: 1px solid var(--c-border);
    user-select: none;
  }
  .screen.off .box {
    opacity: 0.35;
  }
  .crosshair {
    position: absolute;
    left: 50%;
    top: 50%;
    width: 10px;
    height: 10px;
    transform: translate(-50%, -50%);
    background:
      linear-gradient(#fff, #fff) center / 2px 100% no-repeat,
      linear-gradient(#fff, #fff) center / 100% 2px no-repeat;
    opacity: 0.8;
  }
  .hotbar {
    position: absolute;
    left: 50%;
    bottom: 2%;
    width: 42%;
    height: 7%;
    transform: translateX(-50%);
    background: rgb(0 0 0 / 0.45);
    border: 2px solid rgb(255 255 255 / 0.3);
  }
  .box {
    position: absolute;
    display: flex;
    flex-direction: column;
    font-family: var(--font-mono);
    font-size: calc(var(--kk) * 8);
    line-height: calc(var(--kk) * 10);
    white-space: pre;
    cursor: grab;
    touch-action: none;
  }
  .box:focus-visible,
  .box.sel,
  .box.picked {
    outline: 2px dashed var(--c-accent);
    outline-offset: 2px;
  }
  .box.picked {
    outline-style: solid;
  }
  .box.locked {
    cursor: default;
  }
  .keys {
    display: grid;
    grid-template-columns: repeat(3, calc(var(--kk) * var(--key)));
    gap: calc(var(--kk) * 2);
  }
  .key {
    display: grid;
    place-items: center;
    height: calc(var(--kk) * var(--key));
    background: rgb(0 0 0 / 0.4);
    border-radius: var(--box-r);
  }
  .key.wide {
    grid-column: span 1;
  }
  .key.wide:first-of-type {
    grid-column: 1 / span 2;
  }
  .key.space {
    grid-column: 1 / -1;
    height: calc(var(--kk) * var(--key) / 2);
  }
  .armor {
    display: flex;
    flex-direction: column;
    gap: calc(var(--kk) * 1);
  }
  .armor.horizontal {
    flex-direction: row;
  }
  .piece {
    display: flex;
    align-items: center;
    gap: calc(var(--kk) * 3);
  }
  .item {
    width: calc(var(--kk) * 16);
    height: calc(var(--kk) * 16);
    border-radius: var(--box-r);
    background: linear-gradient(135deg, #9ad7ff, #4a7fae);
  }
  .map.round {
    border-radius: 50%;
    box-shadow: 0 0 0 calc(var(--kk) * 1.5) #141414;
  }
  .map {
    width: calc(var(--kk) * var(--size));
    height: calc(var(--kk) * var(--size));
    background:
      radial-gradient(circle at 50% 50%, #fff 0 calc(var(--kk) * 1.5), transparent calc(var(--kk) * 2)),
      radial-gradient(circle at 30% 70%, #3a6fc4 0 18%, transparent 19%),
      repeating-linear-gradient(
        45deg,
        #5c8f3a 0 calc(var(--kk) * 4),
        #6aa043 calc(var(--kk) * 4) calc(var(--kk) * 8)
      );
  }
  .mods {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0.15rem 0.5rem;
  }
  .mods li {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    border-radius: var(--r-sm);
    padding: 0.1rem 0.25rem;
  }
  .mods li.sel {
    background: var(--c-hover);
  }
  .name {
    border: 0;
    background: none;
    color: inherit;
    text-align: left;
    padding: 0.15rem 0;
    cursor: pointer;
    font-size: 0.875rem;
  }
</style>
