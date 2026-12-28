import { fadeAway } from "./motion";

/**
 * Moves an element out to the document's body (`use:toBody`). For whatever lies over the whole
 * window: inside a page that measures itself (`container-type`) or a moved or blurred bar,
 * `position: fixed` would be counted from that page or bar instead of the window. When it closes
 * it fades away by itself, so nothing on the page has to wait for it.
 */
export function toBody(node: HTMLElement) {
  /** How far its lists are scrolled: it is taken out and put back before it fades. */
  const scrolled = new Map<Element, number>();
  const note = (e: Event) => e.target instanceof Element && scrolled.set(e.target, e.target.scrollTop);
  node.addEventListener("scroll", note, { capture: true, passive: true });
  document.body.appendChild(node);
  return {
    destroy: () => {
      node.removeEventListener("scroll", note, { capture: true });
      fadeAway(node);
      for (const [el, top] of scrolled) el.scrollTop = top;
    },
  };
}
