import { tick } from "svelte";
import { IS_WINDOWS } from "../api";

/** How long a change of look takes to fade in (ms). */
const FADE = 480;

/**
 * Runs `change` so the launcher fades from the old look to the new one instead of jumping:
 * a cross-fade of the whole window on Windows (WebView2), elsewhere colours, borders and
 * shadows ease over for a moment. Not WebKitGTK's view transitions: tested, they left the
 * window black and frozen without GPU compositing. Nothing fades when
 * the user asked for less motion or lite mode is on.
 */
export async function smoothly(change: () => void | Promise<void>, opts: { arrive?: boolean } = {}) {
  const root = document.documentElement;
  const calm =
    root.dataset.motion === "off" || root.dataset.lite === "on" || document.visibilityState !== "visible";
  if (calm) {
    await change();
    return;
  }
  const doc = document as Document & {
    startViewTransition?: (cb: () => Promise<void>) => { finished: Promise<void> };
  };
  if (IS_WINDOWS && doc.startViewTransition) {
    const vt = doc.startViewTransition(async () => {
      await change();
      await tick();
    });
    if (opts.arrive) arrive(root);
    await vt.finished.catch(() => {});
    return;
  }
  root.classList.add("look-fading");
  await change();
  await tick();
  if (opts.arrive) arrive(root);
  setTimeout(() => root.classList.remove("look-fading"), FADE + 40);
}

let arriveTimer: ReturnType<typeof setTimeout> | undefined;
/** The menu slides in from the edge it now sits on and the page settles in (app.css). */
function arrive(root: HTMLElement) {
  clearTimeout(arriveTimer);
  delete root.dataset.arrive;
  void root.offsetWidth; // restart the animation when changes come quickly
  root.dataset.arrive = "on";
  arriveTimer = setTimeout(() => delete root.dataset.arrive, 700);
}
