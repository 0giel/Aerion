// For a highlight that slides from one button to the next (both menus, the tabs of a page).
import { tick } from "svelte";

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
 * The place of the chosen button (`selector`) inside `container()`. Measured again when anything in
 * `watch()` changes and when the container changes size. Create it while the component starts (it
 * sets up effects).
 */
export class ChosenButton {
  rect = $state<Rect | null>(null);

  constructor(container: () => HTMLElement | undefined, selector: string, watch: () => unknown) {
    const measure = () => {
      const el = container()?.querySelector<HTMLElement>(selector);
      this.rect = el ? placeIn(container()!, el) : null;
    };
    $effect(() => {
      void watch();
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
