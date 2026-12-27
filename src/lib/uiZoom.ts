// The interface's size: a fixed percentage from Settings, or with "Auto" bigger as the window
// grows (a maximized window on a large screen shouldn't show a small launcher with empty space
// around it). The whole page is zoomed, so icons, pictures and the 3D views grow along.
import { getCurrentWindow } from "@tauri-apps/api/window";
import { getCurrentWebview } from "@tauri-apps/api/webview";

/** The window size the layout is made for, in logical pixels. */
const BASE_W = 1280;
const BASE_H = 800;
const MAX_AUTO = 1.5;

/** Auto: three quarters of how much bigger than the base the window is, in steps of 1 %: small
 *  enough that the page grows with the window instead of jumping. */
export function autoZoom(width: number, height: number): number {
  const grow = Math.min(width / BASE_W, height / BASE_H);
  if (grow <= 1) return 1;
  const z = 1 + (grow - 1) * 0.75;
  return Math.min(MAX_AUTO, Math.round(z * 100) / 100);
}

let applied = 0;

async function apply(percent: number) {
  let zoom = percent > 0 ? percent / 100 : 1;
  if (percent <= 0) {
    const win = getCurrentWindow();
    const [size, factor] = await Promise.all([win.innerSize(), win.scaleFactor()]);
    zoom = autoZoom(size.width / factor, size.height / factor);
  }
  if (zoom === applied) return;
  applied = zoom;
  await getCurrentWebview().setZoom(zoom);
}

/** Keeps the zoom right for `percent()` (0: Auto) as the window changes; returns the stop. */
export function startUiZoom(percent: () => number): { update: () => void; stop: () => void } {
  let busy = false;
  let again = false;
  // Dragging the window's edge sends many sizes: one is worked on at a time, and the last one
  // always gets its turn.
  const update = () => {
    again = true;
    if (busy) return;
    busy = true;
    void (async () => {
      while (again) {
        again = false;
        await apply(percent()).catch(() => {});
      }
      busy = false;
    })();
  };
  const off = getCurrentWindow().onResized(update);
  update();
  return {
    update,
    stop: () => void off.then((f) => f()),
  };
}
