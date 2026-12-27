// A background that drifts a little against the mouse, which gives the page depth. It moves only
// while the mouse does and eases back to the middle when the mouse leaves the window, so an idle
// launcher draws nothing.
import type { Attachment } from "svelte/attachments";

/** Easing time constant: ~95 % of the way is done in 3× this. */
const EASE_MS = 200;
/** Closer than this to its place, it has arrived. */
const THERE = 0.004;

export interface Drift {
  on: boolean;
  /** How far it goes when the mouse is at the window's edge: `"14px"`, or a share of the
   *  background's own size (`"1.4%"`). The background has to stick out of the window by more. */
  by: `${number}px` | `${number}%`;
}

/** Where the background goes for a mouse there: from -1 to 1 each way, away from the mouse. */
export function against(mouse: { x: number; y: number }, window: { w: number; h: number }) {
  const way = (at: number, size: number) => Math.max(-1, Math.min(1, 1 - (2 * at) / size));
  return { x: way(mouse.x, window.w), y: way(mouse.y, window.h) };
}

/** `<div {@attach drift({ on, by: "14px" })}>` */
export function drift({ on, by }: Drift): Attachment<HTMLElement> {
  return (node) => {
    if (!on) return;
    let goal = { x: 0, y: 0 };
    let here = { x: 0, y: 0 };
    let frame = 0;
    let last = 0;
    const step = (now: number) => {
      const k = 1 - Math.exp(-Math.min(100, now - last) / EASE_MS);
      last = now;
      here = { x: here.x + (goal.x - here.x) * k, y: here.y + (goal.y - here.y) * k };
      const there = Math.abs(goal.x - here.x) + Math.abs(goal.y - here.y) < THERE;
      if (there) here = goal;
      const part = (v: number) => `calc(${by} * ${v.toFixed(4)})`;
      node.style.transform = `translate3d(${part(here.x)}, ${part(here.y)}, 0)`;
      frame = there ? 0 : requestAnimationFrame(step);
    };
    const go = (to: { x: number; y: number }) => {
      goal = to;
      if (frame) return;
      last = performance.now();
      frame = requestAnimationFrame(step);
    };
    const move = (e: PointerEvent) =>
      go(against({ x: e.clientX, y: e.clientY }, { w: innerWidth, h: innerHeight }));
    const leave = () => go({ x: 0, y: 0 });
    addEventListener("pointermove", move, { passive: true });
    document.documentElement.addEventListener("pointerleave", leave);
    return () => {
      removeEventListener("pointermove", move);
      document.documentElement.removeEventListener("pointerleave", leave);
      cancelAnimationFrame(frame);
      node.style.transform = "";
    };
  };
}
