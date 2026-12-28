// What can be done with screenshots. The gallery of all instances and an instance's own tab use it.
import { join } from "@tauri-apps/api/path";
import { open as openDialog, save as saveDialog } from "@tauri-apps/plugin-dialog";
import { commands, errorMessage, screenshotUrl } from "../../api";
import type { GalleryShot } from "../../bindings";
import { formatBytes, t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";

/** Two instances can have a screenshot of the same name. */
export const shotKey = (s: GalleryShot) => `${s.instanceId}/${s.name}`;
export const bytesOf = (shots: GalleryShot[]) => shots.reduce((n, s) => n + s.sizeBytes, 0);

/** Puts the picture on the clipboard, for a chat. */
export async function copyShot(s: GalleryShot) {
  try {
    const blob = await fetch(screenshotUrl(s.instanceId, s.name)).then((r) => r.blob());
    await navigator.clipboard.write([new ClipboardItem({ "image/png": blob })]);
    toasts.success(t("shots.copied"));
  } catch {
    toasts.error(t("shots.copyFailed"));
  }
}

/** Saves one under a name the player picks, or several into a folder; whether it was done. */
export async function saveShots(shots: GalleryShot[]): Promise<boolean> {
  try {
    if (shots.length === 1) {
      const [s] = shots;
      const dest = await saveDialog({
        defaultPath: s.name,
        filters: [{ name: "PNG", extensions: ["png"] }],
      });
      if (!dest) return false;
      await commands.saveScreenshotCopy(s.instanceId, s.name, dest);
      toasts.success(t("shots.saved"));
    } else {
      const folder = await openDialog({ directory: true, multiple: false });
      if (!folder) return false;
      // The instance in the name keeps two of the same second apart.
      for (const s of shots)
        await commands.saveScreenshotCopy(
          s.instanceId,
          s.name,
          await join(folder, `${s.instanceId} - ${s.name}`),
        );
      toasts.success(t("shots.savedMany", { n: shots.length }));
    }
    return true;
  } catch (e) {
    toasts.error(errorMessage(e));
    return false;
  }
}

/** Deletes them after asking once; whether anything was deleted. */
export async function deleteShots(shots: GalleryShot[]): Promise<boolean> {
  const one = shots.length === 1;
  const ok = await dialogs.confirm({
    title: one ? t("instance.screenshots.deleteTitle") : t("shots.deleteMany", { n: shots.length }),
    text: one
      ? `${shots[0].name} · ${shots[0].instanceName}`
      : t("shots.deleteManyText", { size: formatBytes(bytesOf(shots)) }),
    confirmLabel: t("common.delete"),
    danger: true,
  });
  if (!ok) return false;
  let gone = 0;
  try {
    for (const s of shots) {
      await commands.deleteScreenshot(s.instanceId, s.name);
      gone++;
    }
  } catch (e) {
    toasts.error(errorMessage(e));
  }
  return gone > 0;
}

/** Makes it the picture of its instance. */
export async function useAsPicture(s: GalleryShot) {
  try {
    await commands.setInstanceBanner(s.instanceId, `shot:${s.name}`);
    await app.refreshInstances();
    toasts.success(t("instance.screenshots.isPicture"));
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}
