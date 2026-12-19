// The interface's size: a fixed percentage from Settings, or with "Auto" bigger as the window
// grows (a maximized window on a large screen shouldn't show a small launcher with empty space
// around it). The whole page is zoomed, so icons, pictures and the 3D views grow along.
import { getCurrentWindow } from "@tauri-apps/api/window";
import { getCurrentWebview } from "@tauri-apps/api/webview";

/** The window size the layout is made for, in logical pixels. */
const BASE_W = 1280;
const BASE_H = 800;
const MAX_AUTO = 1.5;

/** Auto: three quarters of how much bigger than the base the window is, in steps of 5 %. */
export function autoZoom(width: number, height: number): number {
  const grow = Math.min(width / BASE_W, height / BASE_H);
  if (grow <= 1) return 1;
  const z = 1 + (grow - 1) * 0.75;
  return Math.min(MAX_AUTO, Math.round(z * 20) / 20);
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
  let timer: ReturnType<typeof setTimeout> | undefined;
  const update = () => {
    clearTimeout(timer);
    // Once the window has settled: dragging its edge sends many sizes.
    timer = setTimeout(() => void apply(percent()).catch(() => {}), 120);
  };
  const off = getCurrentWindow().onResized(update);
  update();
  return {
    update,
    stop: () => {
      clearTimeout(timer);
      void off.then((f) => f());
    },
  };
}
