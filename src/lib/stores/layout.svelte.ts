// The user's arrangement of the sidebar and the home screen (saved in settings.layout).
import { moved } from "../reorder";
import { getCurrentWindow } from "@tauri-apps/api/window";
import type { Page } from "./router.svelte";
import { app } from "./app.svelte";
import { themes } from "../theme/engine.svelte";
import type { LayoutItem } from "../bindings";

/** Shape of buttons, fields and chips, chosen apart from the menu look ("look" follows it). */
export const BUTTON_SHAPES = ["look", "square", "rounded", "pill"] as const;
export type ButtonShape = (typeof BUTTON_SHAPES)[number];
/** How the menu is laid out, chosen apart from its look ("look": classic look → classic menu). */
export const NAV_ARRANGEMENTS = ["look", "classic", "bar"] as const;
export type NavArrangement = (typeof NAV_ARRANGEMENTS)[number];

/** The looks of the Start page (pages/home/), the default first. */
export const HOME_STYLES = ["view", "names", "island"] as const;
export type HomeStyle = (typeof HOME_STYLES)[number];
export const HOME_SCENES = ["both", "player", "island"] as const;
export type HomeScene = (typeof HOME_SCENES)[number];

export interface NavDef {
  id: string;
  page: Page;
  icon: string;
  key: string;
  /** Shown unless the user hides it. */
  visible: boolean;
  /** Can't be hidden (so nobody locks themselves out). */
  locked?: boolean;
}

/** Rarely opened pages: out of the menu by default, under the account button instead. */
export const PROFILE_PAGES = ["stats", "performance"];

export const NAV: NavDef[] = [
  { id: "home", page: "home", icon: "navHome", key: "nav.home", visible: true, locked: true },
  { id: "instances", page: "instances", icon: "navInstances", key: "nav.instances", visible: true },
  { id: "mods", page: "mods", icon: "navMods", key: "nav.mods", visible: true },
  { id: "skins", page: "skins", icon: "navSkins", key: "nav.skins", visible: true },
  { id: "friends", page: "friends", icon: "navFriends", key: "nav.friends", visible: true },
  { id: "stats", page: "stats", icon: "navStats", key: "nav.stats", visible: false },
  { id: "screenshots", page: "screenshots", icon: "navShots", key: "nav.screenshots", visible: true },
  { id: "performance", page: "performance", icon: "navPerf", key: "nav.performance", visible: false },
  { id: "cloud", page: "cloud", icon: "cloud", key: "nav.cloud", visible: false },
  // The account button at the bottom of the sidebar opens Accounts too.
  { id: "accounts", page: "accounts", icon: "navAccount", key: "nav.accounts", visible: false },
  { id: "console", page: "console", icon: "navConsole", key: "nav.console", visible: true },
  { id: "settings", page: "settings", icon: "navSettings", key: "nav.settings", visible: true, locked: true },
];

export interface HomeDef {
  id: string;
  key: string;
  icon: string;
  visible: boolean;
  /** The looks of the page that have this part. */
  looks: readonly HomeStyle[];
  locked?: boolean;
}

export const HOME: HomeDef[] = [
  { id: "greeting", key: "layout.home.greeting", icon: "sparkles", visible: true, looks: HOME_STYLES },
  { id: "play", key: "layout.home.play", icon: "play", visible: true, locked: true, looks: HOME_STYLES },
  { id: "news", key: "layout.home.news", icon: "chat", visible: true, looks: HOME_STYLES },
  { id: "friends", key: "layout.home.friends", icon: "navFriends", visible: true, looks: HOME_STYLES },
  { id: "actions", key: "layout.home.actions", icon: "command", visible: true, looks: ["island"] },
  { id: "summary", key: "layout.home.summary", icon: "chart", visible: false, looks: ["island"] },
  { id: "recent", key: "layout.home.recent", icon: "star", visible: true, looks: ["view", "island"] },
];

/** Saved order and visibility applied to the definitions; unknown ids dropped, new ones appended. */
function merge<T extends { id: string; visible: boolean; locked?: boolean }>(
  defs: T[],
  saved: LayoutItem[],
): T[] {
  // eslint-disable-next-line svelte/prefer-svelte-reactivity -- local lookup, not UI state
  const byId = new Map(defs.map((d) => [d.id, d]));
  const out: T[] = [];
  for (const s of saved) {
    const d = byId.get(s.id);
    if (!d) continue;
    out.push({ ...d, visible: d.locked ? true : s.visible });
    byId.delete(s.id);
  }
  return [...out, ...byId.values()];
}

export type PlayerSide = "right" | "left" | "hidden";
export type NavSide = "theme" | "left" | "right" | "top" | "bottom" | "hotbar";
/** How the menu looks wherever it sits: the usual one, or a quieter "clean" one. */
export type NavLook = "classic" | "clean" | "glass" | "neon" | "float";
/** The small buttons at the menu's foot, in their first order: two of their own, the rest menu pages
 *  (by id) the player put down there instead of in the list. */
export const TOOLS = ["search", "console", "settings", "customize"];
/** Foot buttons that aren't pages, so they are always there. */
export const FOOT_OWN = ["search", "customize"];
/** Pages that can't go down to the foot (Accounts has the account button there already). */
const NOT_FOOT = new Set(["accounts"]);

export const NAV_LOOKS: NavLook[] = ["classic", "clean", "glass", "neon", "float"];
export type NavMode = "fixed" | "hover" | "icons";
export const NAV_SIDES: NavSide[] = ["theme", "left", "right", "top", "bottom", "hotbar"];
export const NAV_MODES: NavMode[] = ["fixed", "hover", "icons"];

type LayoutPrefs = NonNullable<typeof app.settings>["layout"];

/**
 * The look's and menu's choices, each saved in `settings.layout` under its key: the values it may
 * have and what an unset or unknown value means. To add one: a line here, the field in
 * `LayoutPrefs` (crates/launcher-core/src/settings.rs) and a row in AppearanceSection.svelte.
 */
const CHOICES = {
  navSide: { values: NAV_SIDES, fallback: "theme" },
  navLook: { values: ["theme", ...NAV_LOOKS], fallback: "theme" },
  navMode: { values: ["theme", ...NAV_MODES], fallback: "theme" },
  navArrangement: { values: NAV_ARRANGEMENTS, fallback: "look" },
  buttonShape: { values: BUTTON_SHAPES, fallback: "look" },
  cardStyle: { values: ["soft", "block"], fallback: "soft" },
  effects: { values: ["theme", "on", "off"], fallback: "theme" },
  homeStyle: { values: HOME_STYLES, fallback: "view" },
  homeScene: { values: HOME_SCENES, fallback: "both" },
  homePlayer: { values: ["right", "left", "hidden"], fallback: "right" },
  instanceLayout: { values: ["top", "side"], fallback: "top" },
  skinsLayout: { values: ["below", "beside"], fallback: "below" },
} as const;
export type ChoiceKey = keyof typeof CHOICES;
type ChoiceValue<K extends ChoiceKey> = (typeof CHOICES)[K]["values"][number];

/** On/off preferences in `settings.layout` and what they are until the player changes them. */
const FLAGS = {
  navFavorites: true,
  navLabels: true,
  bgParallax: true,
  systemTitleBar: false,
} as const;
type FlagKey = keyof typeof FLAGS;

class Layout {
  /** A choice from {@link CHOICES}, read fresh from the settings each time (so pages update). */
  choice<K extends ChoiceKey>(key: K): ChoiceValue<K> {
    const { values, fallback } = CHOICES[key];
    const v = app.settings?.layout[key] as string | undefined;
    return ((values as readonly string[]).includes(v ?? "") ? v : fallback) as ChoiceValue<K>;
  }
  setChoice<K extends ChoiceKey>(key: K, v: ChoiceValue<K>) {
    return this.save({ [key]: v } as Partial<LayoutPrefs>);
  }
  private flag(key: FlagKey): boolean {
    return app.settings?.layout[key] ?? FLAGS[key];
  }

  get nav(): NavDef[] {
    return merge(NAV, app.settings?.layout.nav ?? []);
  }
  get home(): HomeDef[] {
    return merge(HOME, app.settings?.layout.home ?? []);
  }
  get navFavorites(): boolean {
    return this.flag("navFavorites");
  }
  /** Names under the bottom bar's icons. */
  get navLabels(): boolean {
    return this.flag("navLabels");
  }
  get player(): PlayerSide {
    return this.choice("homePlayer");
  }

  // Each menu option is the player's own choice, or "theme": whatever the active theme says.
  /** The player's choice for where the menu sits ("theme" follows the theme). */
  get navSide(): NavSide {
    return this.choice("navSide");
  }
  /** Where the menu actually sits. */
  get side(): Exclude<NavSide, "theme"> {
    return this.navSide === "theme" ? themes.active.layout.sidebar : this.navSide;
  }
  /** The player's menu look, or "theme" to use the theme's. */
  get navLook(): NavLook | "theme" {
    return this.choice("navLook");
  }
  /** How the menu actually looks. */
  get look(): NavLook {
    return this.navLook === "theme" ? (themes.active.layout.navLook ?? "classic") : this.navLook;
  }
  get navMode(): NavMode | "theme" {
    return this.choice("navMode");
  }
  get mode(): NavMode {
    return this.navMode === "theme" ? themes.active.layout.navMode : this.navMode;
  }
  /** The player's icon size; 0 follows the theme. */
  get navIconSize(): number {
    const v = app.settings?.layout.navIconSize ?? 0;
    return v === 0 ? 0 : Math.min(26, Math.max(15, v));
  }
  get iconSize(): number {
    return this.navIconSize || themes.active.layout.navIconSize;
  }
  /** The player's dividers, or null to follow the theme. */
  get navGaps(): string[] | null {
    return app.settings?.layout.navGaps ?? null;
  }
  get gaps(): string[] {
    return this.navGaps ?? themes.active.layout.navGaps;
  }
  get effectsPref(): "theme" | "on" | "off" {
    return this.choice("effects");
  }
  /** Springy animations and the other effects are on (before reduced motion is considered). */
  get springy(): boolean {
    return this.effectsPref === "theme" ? themes.active.motion.effects : this.effectsPref === "on";
  }

  /** How the Start page looks. */
  get homeStyle(): HomeStyle {
    return this.choice("homeStyle");
  }
  /** What the home scene shows: the player on the island, the player alone or the island alone. */
  get homeScene(): HomeScene {
    return this.choice("homeScene");
  }
  /** The background follows the mouse a little. */
  get bgParallax(): boolean {
    return this.flag("bgParallax");
  }
  setBgParallax(on: boolean) {
    return this.save({ bgParallax: on });
  }
  /** The system's window title bar in place of Aerion's own. */
  get systemTitleBar(): boolean {
    return this.flag("systemTitleBar");
  }
  setSystemTitleBar(on: boolean) {
    void getCurrentWindow()
      .setDecorations(on)
      .catch(() => {});
    return this.save({ systemTitleBar: on });
  }
  /** The interface's size in percent; 0: it grows with the window (`uiZoom.ts`). */
  get uiScale(): number {
    return app.settings?.layout.uiScale ?? 0;
  }
  setUiScale(percent: number) {
    return this.save({ uiScale: percent });
  }
  get navArrangement(): NavArrangement {
    return this.choice("navArrangement");
  }
  /** The menu actually drawn: the classic one (side panel or slots) or the bar of tabs. */
  get arrangement(): "classic" | "bar" {
    const v = this.navArrangement;
    return v === "look" ? (this.look === "classic" ? "classic" : "bar") : v;
  }
  get buttonShape(): ButtonShape {
    return this.choice("buttonShape");
  }
  /** Cards and buttons: rounded and see-through (`soft`, the default) or block-shaped. */
  get cardStyle(): "soft" | "block" {
    return this.choice("cardStyle");
  }

  private async save(patch: Partial<LayoutPrefs>) {
    await app.saveSettings({ layout: patch });
  }

  /** One-time changes to a saved menu (`navRev`): Statistics and Performance moved under the
   *  account button; they can be put back in "Customize menu". */
  async migrate() {
    const l = app.settings?.layout;
    if (!l || (l.navRev ?? 0) >= 1) return;
    const nav = l.nav.length
      ? l.nav.map((i) => (PROFILE_PAGES.includes(i.id) ? { ...i, visible: false } : i))
      : l.nav;
    await this.save({ nav, navRev: 1 });
  }

  /** The page `from` dragged onto `to` in the menu: it takes `to`'s place. */
  moveNav(from: string, to: string) {
    const items = this.nav;
    return this.saveNav(
      moved(
        items,
        items.findIndex((i) => i.id === from),
        items.findIndex((i) => i.id === to),
      ),
    );
  }
  moveTool(from: string, to: string) {
    const tools = this.tools;
    return this.setTools(moved(tools, tools.indexOf(from), tools.indexOf(to)));
  }
  saveNav(items: { id: string; visible: boolean }[]) {
    return this.save({ nav: items.map(({ id, visible }) => ({ id, visible })) });
  }
  saveHome(items: { id: string; visible: boolean }[]) {
    return this.save({ home: items.map(({ id, visible }) => ({ id, visible })) });
  }
  setNavFavorites(on: boolean) {
    return this.save({ navFavorites: on });
  }
  setNavLabels(on: boolean) {
    return this.save({ navLabels: on });
  }
  setPlayer(side: PlayerSide) {
    return this.setChoice("homePlayer", side);
  }
  setNavSide(v: NavSide) {
    return this.setChoice("navSide", v);
  }
  setNavMode(v: NavMode | "theme") {
    return this.setChoice("navMode", v);
  }
  setNavIconSize(v: number) {
    return this.save({ navIconSize: Math.round(v) });
  }
  /** The small buttons at the menu's foot, in the player's order (pages by id, hidden ones too). */
  get tools(): string[] {
    const saved = app.settings?.layout.tools ?? [];
    const ok = (x: string) => FOOT_OWN.includes(x) || (NAV.some((d) => d.id === x) && !NOT_FOOT.has(x));
    const list = (saved.length ? saved : TOOLS).filter(ok);
    return [...new Set([...list, ...FOOT_OWN])];
  }
  setTools(order: string[]) {
    return this.save({ tools: order });
  }
  /** Whether a page can sit at the foot as a small icon. */
  canFoot(id: string) {
    return !NOT_FOOT.has(id);
  }
  /** Moves a page between the list and the foot's small icons. */
  setFoot(id: string, foot: boolean) {
    const tools = this.tools.filter((x) => x !== id);
    if (foot) tools.splice(Math.max(0, tools.indexOf("customize")), 0, id);
    return this.setTools(tools);
  }
  setNavGaps(ids: string[] | undefined) {
    return this.save({ navGaps: ids });
  }
  setEffects(v: "theme" | "on" | "off") {
    return this.setChoice("effects", v);
  }
  setHomeStyle(v: HomeStyle) {
    return this.setChoice("homeStyle", v);
  }
  setHomeScene(v: HomeScene) {
    return this.setChoice("homeScene", v);
  }
  setNavArrangement(v: NavArrangement) {
    return this.setChoice("navArrangement", v);
  }
  setButtonShape(v: ButtonShape) {
    return this.setChoice("buttonShape", v);
  }
  setCardStyle(v: "soft" | "block") {
    return this.setChoice("cardStyle", v);
  }
  setLook(v: NavLook | "theme") {
    return this.setChoice("navLook", v);
  }
  resetNav() {
    return this.save({
      nav: [],
      navFavorites: true,
      navLabels: true,
      navSide: "hotbar",
      navMode: "theme",
      navLook: "theme",
      navIconSize: 0,
      navGaps: undefined,
      effects: "theme",
      tools: [],
    });
  }
  resetHome() {
    return this.save({ home: [], homeStyle: "view", homePlayer: "right", homeScene: "both" });
  }
}

export const layout = new Layout();
