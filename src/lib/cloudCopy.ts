// What can be done with one copy of a world on Google Drive. The Cloud page and an instance's
// worlds use it.
import { commands } from "./api";
import type { CloudBackup } from "./bindings";
import { t } from "./i18n/index.svelte";
import { cloud } from "./stores/cloud.svelte";
import { dialogs } from "./stores/dialogs.svelte";

/** `over`: in place of the world, after asking. `beside`: as a new world. `into`: into another
 *  instance, where a world of the same name is never replaced. */
export type RestoreWay = "over" | "beside" | "into";

/** Brings a copy back into an instance. */
export async function restoreCopy(instance: string, copy: CloudBackup, way: RestoreWay) {
  if (way === "over") {
    const ok = await dialogs.confirm({
      title: t("instance.worlds.restoreTitle", { world: copy.worldName }),
      text: t("instance.worlds.restoreText"),
      confirmLabel: t("instance.worlds.restore"),
    });
    if (!ok) return;
  }
  await commands.cloudRestore(instance, copy, way === "beside").catch((e) => cloud.fail(e));
}

/** Deletes a copy from the Drive after asking; whether it is gone. */
export async function deleteCopy(copy: CloudBackup): Promise<boolean> {
  const ok = await dialogs.confirm({
    title: t("cloud.deleteTitle"),
    text: t("cloud.deleteText"),
    confirmLabel: t("common.delete"),
    danger: true,
  });
  if (!ok) return false;
  try {
    await commands.cloudDelete(copy.id);
    return true;
  } catch (e) {
    cloud.fail(e);
    return false;
  }
}
