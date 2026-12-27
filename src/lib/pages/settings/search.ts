// The search in Settings: every section is drawn, then cut down to the rows that match (with their
// controls, so a setting can be changed right there). A section or a group whose name matches stays whole.

/** Lower case without accents, so "jezyk" finds "Język". */
export const plain = (v: string) =>
  v
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/ł/g, "l");

/** What a row says, with the names of its controls. */
function words(el: Element): string {
  const named = [...el.querySelectorAll("[aria-label],[placeholder]")].map(
    (c) => `${c.getAttribute("aria-label") ?? ""} ${c.getAttribute("placeholder") ?? ""}`,
  );
  return plain([el.textContent, ...named].join(" "));
}

const show = (el: HTMLElement, on: boolean) => (el.style.display = on ? "" : "none");
const titled = (el: Element, tag: string, q: string) =>
  plain(el.querySelector(tag)?.textContent ?? "").includes(q);

/** Cuts the sections in `body` down to `query` (already `plain`); says how many rows are left. */
export function filterSettings(body: HTMLElement, query: string): number {
  let total = 0;
  for (const page of body.querySelectorAll<HTMLElement>("[data-set-page]")) {
    const wholePage = titled(page, "h2", query);
    let onPage = 0;
    for (const group of page.querySelectorAll<HTMLElement>("[data-set-group]")) {
      const whole = wholePage || titled(group, "h3", query);
      let inGroup = 0;
      for (const row of group.querySelectorAll<HTMLElement>("[data-search-row]")) {
        const hit = whole || words(row).includes(query);
        show(row, hit);
        if (hit) inGroup++;
      }
      show(group, inGroup > 0);
      if (inGroup && group instanceof HTMLDetailsElement) group.open = true;
      onPage += inGroup;
    }
    show(page, onPage > 0);
    total += onPage;
  }
  return total;
}
