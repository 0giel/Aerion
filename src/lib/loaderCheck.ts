// Mods need a mod loader: a plain Minecraft instance would get the file but the game would never
// load it. Before the first mod goes there, offer to turn the instance into a Fabric one.
import { commands, errorMessage } from "./api";
import { app } from "./stores/app.svelte";
import { dialogs } from "./stores/dialogs.svelte";
import { toasts } from "./stores/toasts.svelte";
import { t } from "./i18n/index.svelte";

/** Turns a plain Minecraft instance into a Fabric one (newest Fabric); false when it can't. */
export async function switchToFabric(instanceId: string): Promise<boolean> {
  const inst = app.instances.find((i) => i.id === instanceId);
  if (!inst) return false;
  try {
    const fabric = await commands.listLoaderVersions("fabric", inst.gameVersion);
    if (!fabric.length) {
      toasts.error(t("mods.needsLoader.noFabric", { version: inst.gameVersion }));
      return false;
    }
    await commands.updateInstance({ ...inst, loader: "fabric", loaderVersion: null });
    await app.refreshInstances();
    toasts.success(t("mods.needsLoader.switched", { name: inst.name }));
    return true;
  } catch (e) {
    toasts.error(errorMessage(e));
    return false;
  }
}

/** True when a mod can go to `target` now (after switching it to Fabric if the player agreed). */
export async function readyForMods(
  kind: string,
  target: { id: string; name: string; loader: string } | null | undefined,
): Promise<boolean> {
  if (kind !== "mod" || !target || target.loader !== "vanilla") return true;
  const yes = await dialogs.confirm({
    title: t("mods.needsLoader.title"),
    text: t("mods.needsLoader.text", { name: target.name }),
    confirmLabel: t("mods.needsLoader.switch"),
  });
  return yes && (await switchToFabric(target.id));
}
