// Before a modpack file is imported: program files it would copy without the usual checks
// (anything in its overrides, outside the hashed Modrinth/CurseForge downloads) are shown, and
// the player decides. A pack from a stranger can't slip a program in unseen.
import { commands } from "./api";
import { t } from "./i18n/index.svelte";
import { dialogs } from "./stores/dialogs.svelte";

/** True when the pack may be imported: nothing unchecked in it, or the player agreed. */
export async function confirmPack(path: string): Promise<boolean> {
  let files: string[];
  try {
    files = await commands.packUnverifiedFiles(path);
  } catch {
    // Not a readable archive: the import itself says what is wrong.
    return true;
  }
  if (!files.length) return true;
  const shown = files.slice(0, 8).join("\n");
  const more = files.length > 8 ? `\n${t("instances.unverified.more", { n: files.length - 8 })}` : "";
  return dialogs.confirm({
    title: t("instances.unverified.title"),
    text: t("instances.unverified.body", { files: shown + more }),
    confirmLabel: t("instances.unverified.import"),
    danger: true,
  });
}
