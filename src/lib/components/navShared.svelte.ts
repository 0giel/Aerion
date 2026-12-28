// What both menus (Nav: side panel or hotbar slots; NavClean: the bar of tabs) work out the same
// way. Their markup and styles stay apart: each is drawn differently, and Svelte keeps a
// component's styles to its own elements.
import { app } from "../stores/app.svelte";
import { router, type Page } from "../stores/router.svelte";
import { layout } from "../stores/layout.svelte";
import { themes } from "../theme/engine.svelte";

/** Whether a menu button stands for the page on screen (an instance belongs to Instances, the
 *  theme editor and the HUD editor to Settings). */
export function isActive(p: Page): boolean {
  return (
    router.page === p ||
    (p === "instances" && router.page === "instance") ||
    (p === "settings" && (router.page === "themeEditor" || router.page === "hud"))
  );
}

/** Whether the account button stands for the page on screen: one from its own menu. */
export function isAccountActive(): boolean {
  return (["accounts", "stats", "performance", "cloud"] as const).some(isActive);
}

/** Springy menu effects: wanted by the player or theme, and motion not reduced. */
export function menuSprings(): boolean {
  return layout.springy && themes.moves;
}

/** How many games run now (the badge on Instances). */
export function runningCount(): number {
  return Object.keys(app.running).length;
}
