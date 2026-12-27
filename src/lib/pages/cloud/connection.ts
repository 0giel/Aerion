import { t } from "../../i18n/index.svelte";
import { cloud } from "../../stores/cloud.svelte";
import { dialogs } from "../../stores/dialogs.svelte";

/** Forgets the Google account after asking; the copies stay on the Drive. */
export async function disconnect() {
  const ok = await dialogs.confirm({
    title: t("cloud.disconnectTitle"),
    text: t("cloud.disconnectText"),
    confirmLabel: t("cloud.disconnect"),
  });
  if (ok) await cloud.disconnect();
}
