// A new name for an instance: from its menu and from the pencil beside its name.
import { commands, errorMessage, type Instance } from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";

export async function renameInstance(inst: Instance) {
  const name = await dialogs.prompt({ title: t("instances.renameTitle"), value: inst.name });
  if (!name || name === inst.name) return;
  try {
    await commands.updateInstance({ ...inst, name });
    await app.refreshInstances();
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}
