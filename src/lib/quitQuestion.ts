// "Close the launcher?" while something still runs. The launcher side is src-tauri/src/quit.rs: it
// holds the window open, asks here and waits for the answer.
import { commands, events } from "./api";
import { t } from "./i18n/index.svelte";
import { app } from "./stores/app.svelte";
import { dialogs } from "./stores/dialogs.svelte";

/** Starts listening; returns the promise of the function that stops it. */
export function listenForQuit(): Promise<() => void> {
  return events.quitAskedEvent.listen(async () => {
    const running = app.tasks
      .filter((task) => task.status === "running")
      .map((task) => {
        const title = t(`tasks.titles.${task.kind}`);
        return `• ${task.subject ? `${title}: ${task.subject}` : title}`;
      });
    const close = await dialogs.confirm({
      title: t("quit.title"),
      text: [t("quit.text"), ...running].join("\n"),
      confirmLabel: t("quit.confirm"),
      danger: true,
    });
    await commands.answerQuit(close);
  });
}
