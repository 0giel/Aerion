// What moving a background over the whole window costs here. On a very big window (1440p and up)
// where the webview paints on the CPU it repaints millions of pixels a frame and the launcher
// stutters (measured on a 3440×1388 window: ~90 ms a frame, 24 ms with a still background). With
// GPU painting it runs at 60 fps.
import { devicePixelRatio, innerHeight, innerWidth } from "svelte/reactivity/window";
import { app } from "./app.svelte";

const BIG_WINDOW = 3_200_000;

export const painting = {
  /** The webview paints without the graphics card. */
  get slow(): boolean {
    return app.info?.cpuPainting ?? false;
  },
  /** Too much to repaint every frame. */
  get tooBig(): boolean {
    const pixels =
      (innerWidth.current ?? 0) * (innerHeight.current ?? 0) * (devicePixelRatio.current ?? 1) ** 2;
    return this.slow && pixels > BIG_WINDOW;
  },
};
