// The arrow keys go through a list of choices laid out in rows (its buttons with `aria-pressed`)
// and choose on the way.
import type { Attachment } from "svelte/attachments";

const STEPS: Record<string, [x: number, y: number]> = {
  ArrowLeft: [-1, 0],
  ArrowRight: [1, 0],
  ArrowUp: [0, -1],
  ArrowDown: [0, 1],
};

export const walk: Attachment<HTMLElement> = (list) => {
  function go(e: KeyboardEvent) {
    const step = STEPS[e.key];
    const all = [...list.querySelectorAll<HTMLElement>("button[aria-pressed]")];
    const at = all.indexOf(e.target as HTMLElement);
    if (!step || at < 0) return;
    e.preventDefault();
    const top = all[0].offsetTop;
    const row = all.filter((b) => b.offsetTop === top).length;
    const next = all[at + step[0] + step[1] * row];
    next?.focus();
    next?.click();
  }
  list.addEventListener("keydown", go);
  return () => list.removeEventListener("keydown", go);
};
