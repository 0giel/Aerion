/**
 * Moves an element out to the document's body (`use:toBody`). For whatever lies over the whole
 * window: inside a page that measures itself (`container-type`) or a moved or blurred bar,
 * `position: fixed` would be counted from that page or bar instead of the window.
 */
export function toBody(node: HTMLElement) {
  document.body.appendChild(node);
  return { destroy: () => node.remove() };
}
