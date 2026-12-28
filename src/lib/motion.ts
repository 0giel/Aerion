// How things come in, go and move: one place for the speed and the order. Only opacity and position
// change, so nothing is laid out again, and nothing keeps moving afterwards: that is why the lite
// mode keeps all of it. A theme without animations, "Off" in Settings and a system that asks for
// less motion turn it off.
//
// Comes in:  `{@attach enter()}` for parts of a page, the class `opens` (app.css) for menus.
// Goes:      `out:leave` for what stands in the page, `use:toBody` for what lies over the window.
import { untrack } from "svelte";
import type { Attachment } from "svelte/attachments";
import type { TransitionConfig } from "svelte/transition";
import { themes } from "./theme/engine.svelte";

const DURATION = 340;
/** Nobody waits for what is leaving. */
const LEAVING = 120;
/** The same as `--ease` in app.css. */
const EASE = "cubic-bezier(0.2, 0.8, 0.2, 1)";
/** How much later each next thing of a row comes, and after how many they all come together. */
const STEP = 35;
const LAST = 7;

/** A time in milliseconds at the theme's speed; none when things may not move. */
const time = (ms: number) => (themes.moves ? ms / themes.active.motion.speed : 0);

export interface Entrance {
  /** It comes in again when this changes. Without it: once, when it appears. */
  of?: unknown;
  /** Its place among things that come in one after another. */
  at?: number;
  /** From where, in pixels. */
  x?: number;
  y?: number;
  /** False: not when it appears, as the page around it comes in then; only when `of` changes. */
  first?: boolean;
}

/** What each element showed when it came in last. */
const shown = new WeakMap<Element, unknown>();

/** `<div {@attach enter({ of: inst.id, at: 1 })}>` */
export function enter({ of, at = 0, x = 0, y = 12, first = true }: Entrance = {}): Attachment<HTMLElement> {
  return (node) => {
    const appears = !shown.has(node);
    // Something else on the page changed (a new list of instances with the same one chosen).
    if (!appears && shown.get(node) === of) return;
    shown.set(node, of);
    if (appears && !first) return;
    untrack(() => {
      if (!themes.moves) return;
      node.animate([{ opacity: 0, transform: `translate(${x}px, ${y}px)` }, {}], {
        duration: time(DURATION),
        delay: time(Math.min(at, LAST) * STEP),
        easing: EASE,
        // Hidden while it waits for its turn; afterwards its own styles count again.
        fill: "backwards",
      });
    });
  };
}

/** `<div out:leave>`: it fades away, `y` pixels down (or up) from its place. */
export function leave(_node: Element, { y = 4 }: { y?: number } = {}): TransitionConfig {
  // `translate`, not `transform`: some of these are centred with a transform of their own.
  return { duration: time(LEAVING), css: (t) => `opacity: ${t}; translate: 0 ${(1 - t) * y}px` };
}

/** The same for something that is no longer part of the page: it fades where it lay, then it is removed. */
export function fadeAway(node: HTMLElement): void {
  const duration = time(LEAVING);
  if (!duration) return node.remove();
  node.inert = true;
  // Its own entrance would start again when it is put back (app.css).
  node.classList.add("going");
  if (!node.isConnected) document.body.append(node);
  const remove = () => node.remove();
  node.animate([{}, { opacity: 0 }], { duration, fill: "forwards" }).finished.then(remove, remove);
}

/** How long things take to move to a new place in a list, in milliseconds. */
export const moving = () => time(240);
