import { app } from "../../stores/app.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { errorMessage, type SettingsPatch } from "../../api";

/** Saves part of the settings; a failure shows as a toast. Shared by the Settings sections. */
export async function save(patch: SettingsPatch) {
  try {
    await app.saveSettings(patch);
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}
