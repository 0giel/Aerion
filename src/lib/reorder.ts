// Dragging buttons into another order, right where they are (the menu's pages, its foot
// buttons). Pointer events, not HTML drag and drop: the window takes drags for dropped files.
// Items carry `data-reorder="<id>"`; a move of 5 px starts a drag, and the click that ends one
// is swallowed, so a plain click still opens the page.

export interface ReorderOptions {
  /** `from` was dropped on `to`: put it in `to`'s place. */
  onmove: (from: string, to: string) => void;
}

export function reorderable(node: HTMLElement, options: ReorderOptions) {
  let opts = options;
  let swallow = false;

  const itemAt = (x: number, y: number) => {
    const el = document.elementFromPoint(x, y)?.closest<HTMLElement>("[data-reorder]");
    return el && node.contains(el) ? el : null;
  };

  const down = (e: PointerEvent) => {
    if (e.button !== 0) return;
    const item = (e.target as HTMLElement).closest<HTMLElement>("[data-reorder]");
    if (!item || !node.contains(item)) return;
    const x0 = e.clientX,
      y0 = e.clientY;
    let dragging = false;
    let over: HTMLElement | null = null;
    const move = (ev: PointerEvent) => {
      if (!dragging) {
        if (Math.hypot(ev.clientX - x0, ev.clientY - y0) < 5) return;
        dragging = true;
        item.classList.add("reorder-held");
        document.body.classList.add("reordering");
      }
      const target = itemAt(ev.clientX, ev.clientY);
      const next = target && target !== item ? target : null;
      if (next !== over) {
        over?.classList.remove("reorder-over");
        over = next;
        over?.classList.add("reorder-over");
      }
    };
    const up = (ev: PointerEvent) => {
      removeEventListener("pointermove", move);
      removeEventListener("pointerup", up);
      if (!dragging) return;
      item.classList.remove("reorder-held");
      over?.classList.remove("reorder-over");
      document.body.classList.remove("reordering");
      // Only the click that follows this release (if any) belongs to the drag.
      swallow = true;
      setTimeout(() => (swallow = false));
      const target = itemAt(ev.clientX, ev.clientY);
      const from = item.dataset.reorder,
        to = target?.dataset.reorder;
      if (from && to && from !== to) opts.onmove(from, to);
    };
    addEventListener("pointermove", move);
    addEventListener("pointerup", up);
  };

  const click = (e: MouseEvent) => {
    if (!swallow) return;
    swallow = false;
    e.preventDefault();
    e.stopPropagation();
  };

  node.addEventListener("pointerdown", down);
  node.addEventListener("click", click, true);
  return {
    update(next: ReorderOptions) {
      opts = next;
    },
    destroy() {
      node.removeEventListener("pointerdown", down);
      node.removeEventListener("click", click, true);
    },
  };
}

/** `list` with `from` moved to where `to` is. */
export function moved<T>(list: T[], from: number, to: number): T[] {
  const next = [...list];
  if (from < 0 || to < 0 || from === to) return next;
  const [it] = next.splice(from, 1);
  next.splice(to, 0, it);
  return next;
}
