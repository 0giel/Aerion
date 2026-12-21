// The window's heartbeat for the launcher's watchdog (src-tauri/src/watchdog.rs): every 2 s the
// page says it is alive, where it is and its last few steps. When a shown page stays silent, the
// launcher reloads it and the log tells what came before.
import { commands, events } from "./api";
import { router } from "./stores/router.svelte";

const trail: string[] = [];

/** A step worth knowing if the window stops answering soon after. */
export function note(step: string) {
  const now = new Date();
  const time = `${now.getHours()}:${String(now.getMinutes()).padStart(2, "0")}:${String(now.getSeconds()).padStart(2, "0")}`;
  trail.push(`${time} ${step}`);
  if (trail.length > 12) trail.shift();
}

function where() {
  const p = router.params;
  const extra = p.tab ?? p.kind ?? "";
  return extra ? `${router.page}/${extra}` : router.page;
}

/** Start the heartbeat; `onRecovered` runs when this page was loaded again by the watchdog. */
export function startHeartbeat(onRecovered: () => void): () => void {
  const beat = () =>
    void commands.uiHeartbeat(where(), document.visibilityState === "visible", trail).catch(() => {});
  const timer = setInterval(beat, 2000);
  const onVisibility = () => {
    note(`window ${document.visibilityState}`);
    beat();
  };
  const onFocus = () => note("window focus");
  const onBlur = () => note("window blur");
  document.addEventListener("visibilitychange", onVisibility);
  window.addEventListener("focus", onFocus);
  window.addEventListener("blur", onBlur);
  const stopGames = events.gameStateEvent.listen(({ payload: p }) => note(`game ${p.state} ${p.instanceId}`));
  beat();
  void commands
    .uiRecovered()
    .then((page) => page && onRecovered())
    .catch(() => {});
  return () => {
    clearInterval(timer);
    document.removeEventListener("visibilitychange", onVisibility);
    window.removeEventListener("focus", onFocus);
    window.removeEventListener("blur", onBlur);
    void stopGames.then((f) => f());
  };
}
