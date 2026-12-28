// Dragging HUD modules on the game's picture: one of them snaps to the edges and middles of the screen
// and of the others; several picked together move as they stand.
import type { Hud } from "./hud.svelte";
import { share, snap } from "./place";

/** Lines a dragged module has jumped to, in pixels of the picture. */
export interface Guides {
  x: number | null;
  y: number | null;
}
export const NO_GUIDES: Guides = { x: null, y: null };

/** Starts, middles and ends of the boxes, and of the picture itself. */
const linesOf = (spans: [from: number, to: number][]) => spans.flatMap(([a, b]) => [a, (a + b) / 2, b]);

/** `ids` follow the pointer until it is let go; `on` is the element that was pressed. */
export function drag(
  hud: Hud,
  ids: string[],
  e: PointerEvent,
  on: HTMLElement,
  screen: HTMLElement,
  guide: (g: Guides) => void,
) {
  const frame = screen.getBoundingClientRect();
  const boxes = [...screen.querySelectorAll<HTMLElement>("[data-id]")].map((el) => {
    const r = el.getBoundingClientRect();
    return { id: el.dataset.id!, x: r.left - frame.left, y: r.top - frame.top, w: r.width, h: r.height };
  });
  const moved = boxes.filter((b) => ids.includes(b.id));
  if (!moved.length) return;
  const still = boxes.filter((b) => !ids.includes(b.id));
  const xs = linesOf([[0, frame.width], ...still.map((b): [number, number] => [b.x, b.x + b.w])]);
  const ys = linesOf([[0, frame.height], ...still.map((b): [number, number] => [b.y, b.y + b.h])]);
  const [x0, y0] = [e.clientX, e.clientY];

  let started = false;
  const move = (ev: PointerEvent) => {
    let [dx, dy] = [ev.clientX - x0, ev.clientY - y0];
    // A click with an unsteady hand moves nothing.
    started ||= Math.hypot(dx, dy) > 3;
    if (!started) return;
    // Alt turns snapping off for fine placement.
    if (moved.length === 1 && !ev.altKey) {
      const [b] = moved;
      const [x, atX] = snap(b.x + dx, b.w, xs);
      const [y, atY] = snap(b.y + dy, b.h, ys);
      [dx, dy] = [x - b.x, y - b.y];
      guide({ x: atX, y: atY });
    } else guide(NO_GUIDES);
    for (const b of moved) {
      const m = hud.module(b.id);
      if (!m) continue;
      hud.free(b.id);
      m.x = share(b.x + dx, frame.width - b.w);
      m.y = share(b.y + dy, frame.height - b.h);
    }
  };
  const end = () => {
    on.removeEventListener("pointermove", move);
    on.removeEventListener("pointerup", end);
    on.removeEventListener("pointercancel", end);
    guide(NO_GUIDES);
    hud.changed();
  };
  on.setPointerCapture(e.pointerId);
  on.addEventListener("pointermove", move);
  on.addEventListener("pointerup", end);
  on.addEventListener("pointercancel", end);
}

const STEPS: Record<string, [x: number, y: number]> = {
  ArrowLeft: [-10, 0],
  ArrowRight: [10, 0],
  ArrowUp: [0, -10],
  ArrowDown: [0, 10],
};
/** Arrow keys move a module by a hundredth of the free room, with Shift by five. */
export function nudge(hud: Hud, id: string, e: KeyboardEvent) {
  const m = hud.module(id);
  const step = STEPS[e.key];
  if (!m || !step) return;
  e.preventDefault();
  if (hud.locked(id)) return;
  hud.free(id);
  const to = (at: number, by: number) => Math.min(1000, Math.max(0, at + by * (e.shiftKey ? 5 : 1)));
  [m.x, m.y] = [to(m.x, step[0]), to(m.y, step[1])];
  hud.changed();
}
