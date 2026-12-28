// The HUD settings as the HUD page edits them: what is chosen, what was changed, taking it back and
// saving. A running game picks a change up within a second.
import { commands, errorMessage, type HudConfig, type HudModule, type HudStyle } from "../api";
import { t } from "../i18n/index.svelte";
import { sameData } from "../sameData";
import { toasts } from "../stores/toasts.svelte";
import { ELEMENTS, MODULE_IDS, PRESETS } from "./modules";
import { DEEPEST } from "./place";

/** Changes made faster than this are saved, and taken back, as one. */
const SETTLE_MS = 350;
const MOST_STEPS = 50;

export class Hud {
  cfg = $state<HudConfig | null>(null);
  /** The module whose settings show; it is marked on the game's picture. */
  selected = $state("");
  /** Its settings are unfolded in the list. */
  open = $state(true);
  /** Modules picked together with Shift + click: dragging one of them moves them all. */
  picked = $state<string[]>([]);
  /** Grows when another layout comes in: another profile, a ready one, or one changed in the game. */
  layout = $state(0);

  private steps = $state.raw<HudConfig[]>([]);
  readonly canUndo = $derived(this.steps.length > 0);
  /** As it was saved last. */
  private saved: HudConfig | null = null;
  private timer: ReturnType<typeof setTimeout> | undefined;

  /** The in-game editor writes the same file: call it also when the player comes back to the launcher,
   *  so that a change here doesn't put modules back where they were. */
  async load() {
    if (this.timer !== undefined) return;
    try {
      const cfg = await commands.getHudConfig();
      if (this.timer !== undefined || (this.saved && sameData(cfg, this.saved))) return;
      this.steps = [];
      this.saved = cfg;
      this.show(cfg);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** Another layout is on the page. */
  private show(cfg: HudConfig) {
    this.cfg = cfg;
    this.layout++;
    this.picked = [];
    if (!cfg.modules[this.selected]?.enabled)
      this.selected = MODULE_IDS.find((id) => cfg.modules[id]?.enabled) ?? MODULE_IDS[0];
  }

  /** Something in `cfg` was changed. */
  changed = () => {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.save(), SETTLE_MS);
  };

  private save(undoing = false) {
    clearTimeout(this.timer);
    this.timer = undefined;
    const now = $state.snapshot(this.cfg) as HudConfig | null;
    if (!now || sameData(now, this.saved)) return;
    if (this.saved && !undoing) this.steps = [...this.steps, this.saved].slice(-MOST_STEPS);
    this.saved = now;
    commands.saveHudConfig(now).catch((e) => toasts.error(errorMessage(e)));
  }

  undo() {
    this.save();
    const before = this.steps.at(-1);
    if (!before) return;
    this.steps = this.steps.slice(0, -1);
    this.show(structuredClone(before));
    this.save(true);
  }

  // --- one module ---

  module = (id: string): HudModule | undefined => this.cfg?.modules[id];

  option(id: string, key: string, dflt: string): string {
    return this.module(id)?.options[key] ?? dflt;
  }
  setOption(id: string, key: string, value: string) {
    const m = this.module(id);
    if (!m) return;
    m.options = { ...m.options, [key]: value };
    this.changed();
  }
  private dropOption(id: string, key: string) {
    const m = this.module(id);
    if (m && key in m.options)
      m.options = Object.fromEntries(Object.entries(m.options).filter(([k]) => k !== key));
  }

  select(id: string, open = true) {
    this.selected = id;
    this.open = open;
  }
  turn(id: string, on: boolean) {
    const m = this.module(id);
    if (!m) return;
    m.enabled = on;
    this.changed();
  }
  readonly on = $derived(MODULE_IDS.filter((id) => this.cfg?.modules[id]?.enabled));

  /** The whole look of a module: its own over the shared one. */
  styleOf(m: HudModule): HudStyle {
    const own = Object.entries(m.style ?? {}).filter(([, v]) => v !== null && v !== undefined);
    return { ...this.cfg?.style, ...Object.fromEntries(own) };
  }
  hasOwnStyle = (m: HudModule) => Object.values(m.style ?? {}).some((v) => v !== null && v !== undefined);

  // --- where it stands ---

  locked = (id: string) => this.option(id, "lock", "0") === "1";
  /** The edge or corner it is kept at; "free" where it was put by hand. */
  anchor = (id: string) => this.option(id, "anchor", "free");
  setAnchor(id: string, anchor: string) {
    this.detach(id);
    this.setOption(id, "anchor", anchor);
  }
  /** It is moved by hand: it leaves its column and its edge. */
  free(id: string) {
    this.detach(id);
    const m = this.module(id);
    if (m && this.anchor(id) !== "free") m.options = { ...m.options, anchor: "free" };
  }

  /** The module this one sits under in a column (`options.attach`), as the mod reads it. */
  leaderOf(id: string): string | null {
    const lead = this.module(id)?.options.attach;
    const both = [id, lead ?? ""];
    if (!lead || lead === id || both.some((x) => ELEMENTS.includes(x)) || !this.module(lead)) return null;
    return lead;
  }
  attach(id: string, leader: string) {
    if (leader) this.setOption(id, "attach", leader);
    else {
      this.detach(id);
      this.changed();
    }
  }
  private detach(id: string) {
    this.dropOption(id, "attach");
  }
  /** Which modules it can be put under: any other, but not one that sits in its own column. */
  leadersFor(id: string): string[] {
    const under = (other: string) => {
      let cur: string | null = other;
      for (let i = 0; cur && i <= DEEPEST; i++, cur = this.leaderOf(cur)) if (cur === id) return true;
      return false;
    };
    return this.on.filter((other) => !ELEMENTS.includes(other) && !under(other));
  }

  // --- whole layouts ---

  readonly profile = $derived(this.cfg?.profile ?? t("hudEditor.profiles.main"));
  readonly profiles = $derived(
    this.cfg?.profiles?.length ? this.cfg.profiles.map((p) => p.name) : [this.profile],
  );
  readonly servers = $derived(this.cfg?.profiles?.find((p) => p.name === this.profile)?.servers ?? []);

  /** The settings with another profile in use, made when there is none of that name. */
  private async switched(name: string): Promise<HudConfig | null> {
    try {
      return await commands.switchHudProfile(
        $state.snapshot(this.cfg) as HudConfig,
        name,
        t("hudEditor.profiles.main"),
      );
    } catch (e) {
      toasts.error(errorMessage(e));
      return null;
    }
  }
  async use(name: string) {
    const next = await this.switched(name);
    if (!next) return;
    this.show(next);
    this.changed();
  }
  addProfile() {
    const name = (n: number) => t("hudEditor.profiles.newName", { n });
    let n = this.profiles.length + 1;
    while (this.profiles.includes(name(n))) n++;
    return this.use(name(n));
  }
  /** The profile in use has an entry of its own only once there are several, or it was edited. */
  private async entry() {
    const find = () => this.cfg?.profiles?.find((p) => p.name === this.profile);
    if (!find()) await this.use(this.profile);
    return find();
  }
  async rename(value: string) {
    const name = value.trim().slice(0, 32);
    if (!name || this.profiles.includes(name)) return;
    const p = await this.entry();
    if (!p || !this.cfg) return;
    p.name = name;
    this.cfg.profile = name;
    this.changed();
  }
  async setServers(value: string) {
    const p = await this.entry();
    if (!p) return;
    p.servers = value
      .toLowerCase()
      .split(/[,\s]+/)
      .filter(Boolean)
      .slice(0, 32);
    this.changed();
  }
  async deleteProfile() {
    const gone = this.profile;
    const next = this.profiles.find((name) => name !== gone);
    if (!next) return;
    await this.use(next);
    if (!this.cfg?.profiles || this.profile === gone) return;
    this.cfg.profiles = this.cfg.profiles.filter((p) => p.name !== gone);
    this.changed();
    toasts.success(t("hudEditor.profiles.deleted", { name: gone }));
  }

  /** Uses a ready layout in a profile of its name, as the sets in the game do: the player's own layout
   *  stays in its profile, and a ready one changed since is used as it was left. */
  async usePreset(id: string) {
    const name = t(`hudEditor.presets.${id}`);
    const known = this.cfg?.profiles?.some((p) => p.name === name);
    const next = await this.switched(name);
    if (!next) return;
    this.show(known ? next : PRESETS[id](next));
    this.changed();
    toasts.success(t("hudEditor.presetApplied", { name }));
  }
}
