// How big a picture that fills the window has to be, in the screen's own pixels. The launcher makes
// its copy of that size: sharp in a maximized window, and no memory wasted in a small one.
import { getCurrentWindow } from "@tauri-apps/api/window";
import { fillSize } from "../places";

class WindowFill {
  /** "<width>x<height>" for `viewUrl`; undefined until the window has said its size. */
  size = $state<string>();

  init() {
    const win = getCurrentWindow();
    let timer: ReturnType<typeof setTimeout> | undefined;
    void win.innerSize().then((s) => (this.size = fillSize(s.width, s.height)));
    void win.onResized(({ payload: s }) => {
      clearTimeout(timer);
      // Once the window has settled: dragging its edge sends many sizes.
      timer = setTimeout(() => (this.size = fillSize(s.width, s.height)), 200);
    });
  }
}

export const windowFill = new WindowFill();
