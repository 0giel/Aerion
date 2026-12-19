// Before installing a mod that causes trouble: say why and offer what to use instead.
import { flagForProject, type Flag } from "./flaggedMods";
import { dialogs } from "./stores/dialogs.svelte";
import { router } from "./stores/router.svelte";
import { t } from "./i18n/index.svelte";

/** The warning's text: why, and what instead. */
export function flagText(f: Flag): string {
  const why = t(`flagged.reasons.${f.reason}`);
  return f.alternatives.length
    ? `${why} ${t("flagged.instead", { names: f.alternatives.map((a) => a.name).join(" + ") })}`
    : why;
}

/** True when the install may go on: no warning, or the player chose to install anyway. */
export async function okToInstall(
  p: { slug: string; title: string },
  target: { id: string; gameVersion: string } | null | undefined,
): Promise<boolean> {
  const f = flagForProject(p.slug, target?.gameVersion);
  if (!f) return true;
  const alt = f.alternatives[0];
  const choice = await dialogs.choose({
    title: t("flagged.title", { name: p.title }),
    text: flagText(f),
    confirmLabel: alt ? t("flagged.showAlternative", { name: alt.name }) : t("flagged.skip"),
    cancelLabel: t("flagged.installAnyway"),
  });
  if (choice === "cancel") return true;
  if (choice === "confirm" && alt) {
    router.go("mods", { ...(target ? { instance: target.id } : {}), kind: "mod", q: alt.name });
  }
  return false;
}
