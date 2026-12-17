// A number box beside a slider, so a value can be typed instead of dragged. The slider stays the
// source of truth: a typed value (kept within its range and step) is put on the slider and sent
// as an ordinary "input" event, so the slider's own handler saves it.
export function typeable(range: HTMLInputElement, value: number) {
  const box = document.createElement("input");
  box.type = "number";
  box.className = "range-num";
  box.min = range.min;
  box.max = range.max;
  box.step = range.step || "1";
  box.value = String(value);
  box.setAttribute("aria-label", range.getAttribute("aria-label") ?? "");
  const row = document.createElement("span");
  row.className = "range-row";
  range.before(row);
  row.append(range, box);

  const fromRange = () => (box.value = range.value);
  const fromBox = () => {
    const n = Number(box.value);
    if (box.value.trim() === "" || !Number.isFinite(n)) {
      box.value = range.value;
      return;
    }
    const min = Number(range.min || 0),
      max = Number(range.max || 100),
      step = Number(range.step || 1);
    const v = Math.min(max, Math.max(min, Math.round((n - min) / step) * step + min));
    box.value = String(v);
    range.value = String(v);
    range.dispatchEvent(new Event("input", { bubbles: true }));
  };
  const onKey = (e: KeyboardEvent) => {
    if (e.key === "Enter") fromBox();
  };
  range.addEventListener("input", fromRange);
  box.addEventListener("change", fromBox);
  box.addEventListener("keydown", onKey);
  return {
    update(v: number) {
      if (document.activeElement !== box) box.value = String(v);
    },
    destroy() {
      range.removeEventListener("input", fromRange);
      row.remove();
    },
  };
}
