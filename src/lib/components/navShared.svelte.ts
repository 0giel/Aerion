// What both menus (Nav: side panel or hotbar slots; NavClean: the bar of tabs) work out the same
// way. Their markup and styles stay apart: each is drawn differently, and Svelte keeps a
// component's styles to its own elements.
import { tick } from "svelte";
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

export type Rect = { x: number; y: number; w: number; h: number };

/** Where `el` is inside `box`, through any positioned wrappers between them ("More" has one). */
function placeIn(box: HTMLElement, el: HTMLElement): Rect {
  let x = 0;
  let y = 0;
  for (
    let e: Element | null = el;
    e instanceof HTMLElement && e !== box && box.contains(e);
    e = e.offsetParent
  ) {
    x += e.offsetLeft;
    y += e.offsetTop;
  }
  return { x, y, w: el.offsetWidth, h: el.offsetHeight };
}

/**
 * The place of the current page's button inside `container()`, for a highlight that slides
 * between buttons. Measured again when anything in `watch()` changes and when the container
 * changes size. Create it while the component starts (it sets up effects).
 */
export class CurrentButton {
  rect = $state<Rect | null>(null);

  constructor(container: () => HTMLElement | undefined, selector: string, watch: () => unknown) {
    const measure = () => {
      const el = container()?.querySelector<HTMLElement>(selector);
      this.rect = el ? placeIn(container()!, el) : null;
    };
    $effect(() => {
      void [router.page, router.params.id, watch()];
      void tick().then(measure);
    });
    $effect(() => {
      const el = container();
      if (!el) return;
      const ro = new ResizeObserver(measure);
      ro.observe(el);
      return () => ro.disconnect();
    });
  }
}
