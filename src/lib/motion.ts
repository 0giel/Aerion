// How things come in: a short fade with a small move, once. Used where a page opens and where it
// shows something else (another instance, another world). Only opacity and transform change, so
// nothing is laid out again, and nothing keeps moving afterwards: that is why the lite mode keeps
// it. A theme without animations and a system that asks for less motion turn it off.
import { flushSync, untrack } from "svelte";
import type { Attachment } from "svelte/attachments";
import { themes } from "./theme/engine.svelte";

const DURATION = 340;
/** The same as `--ease` in app.css. */
const EASE = "cubic-bezier(0.2, 0.8, 0.2, 1)";
/** How much later each next thing of a row comes, and after how many they all come together. */
const STEP = 35;
const LAST = 7;

export interface Entrance {
  /** It comes in again when this changes. Without it: once, when it appears. */
  of?: unknown;
  /** Its place among things that come in one after another. */
  at?: number;
  /** From where, in pixels. */
  x?: number;
  y?: number;
}

/** What each element showed when it came in last. */
const shown = new WeakMap<Element, unknown>();

/** `<div {@attach enter({ of: inst.id, at: 1 })}>` */
export function enter({ of, at = 0, x = 0, y = 12 }: Entrance = {}): Attachment<HTMLElement> {
  return (node) => {
    // Something else on the page changed (a new list of instances with the same one chosen).
    if (shown.has(node) && shown.get(node) === of) return;
    shown.set(node, of);
    untrack(() => {
      if (!themes.moves) return;
      const { speed } = themes.active.motion;
      node.animate([{ opacity: 0, transform: `translate(${x}px, ${y}px)` }, {}], {
        duration: DURATION / speed,
        delay: (Math.min(at, LAST) * STEP) / speed,
        easing: EASE,
        // Hidden while it waits for its turn; afterwards its own styles count again.
        fill: "backwards",
      });
    });
  };
}

/** How long things take to move to a new place in a list, in milliseconds. */
export const moving = () => (themes.moves ? 240 / themes.active.motion.speed : 0);

/** Makes a change that gives the children of `list` other sizes (one opens, another closes), and
 *  lets them glide from where they were. `settle` runs before their new places are measured, e.g.
 *  to scroll. */
export function glide(list: HTMLElement, change: () => void, settle?: () => void) {
  const tops = new Map([...list.children].map((c) => [c, c.getBoundingClientRect().top]));
  change();
  flushSync();
  settle?.();
  const duration = moving();
  if (!duration) return;
  for (const child of list.children) {
    const moved = (tops.get(child) ?? 0) - child.getBoundingClientRect().top;
    if (tops.has(child) && moved)
      child.animate([{ transform: `translateY(${moved}px)` }, {}], { duration, easing: EASE });
  }
}
