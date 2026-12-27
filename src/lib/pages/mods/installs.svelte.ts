// Installing from the Mods page in one click: the newest version that fits, with the mods it needs.
// Made while the page is being created.
import { okToInstall } from "../../flaggedInstall";
import { readyForMods } from "../../loaderCheck";
import { router } from "../../stores/router.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { commands, errorMessage, type Instance, type ProjectSummary } from "../../api";
import { t } from "../../i18n/index.svelte";
import { keyOf, type Catalog } from "./catalog.svelte";

/** A data pack only works inside a world: points the player to where they pick the worlds. */
export function pointToWorlds(target: Instance) {
  toasts.info(
    t("dataPackWorlds.added"),
    {
      label: t("dataPackWorlds.choose"),
      run: () => router.go("instance", { id: target.id, tab: "content", kind: "dataPack" }),
    },
    12000,
  );
}

export class Installs {
  /** What the chosen instance has. */
  private installed = $state.raw<string[]>([]);
  private busy = $state.raw<string[]>([]);
  /** An install that needs a decision (optional or conflicting mods) goes through the full plan. */
  planFor = $state.raw<ProjectSummary | null>(null);

  constructor(private readonly catalog: Catalog) {
    $effect(() => {
      const id = this.catalog.targetId;
      let stale = false;
      this.installed = [];
      if (!id) return;
      commands
        .listContent(id)
        .then((list) => {
          if (stale) return;
          this.installed = list.filter((e) => e.projectId).map((e) => `${e.provider}:${e.projectId}`);
        })
        .catch(() => {});
      return () => (stale = true);
    });
  }

  has = (p: ProjectSummary) => this.catalog.kind !== "modpack" && this.installed.includes(keyOf(p));
  isBusy = (p: ProjectSummary) => this.busy.includes(keyOf(p));
  add(key: string) {
    this.installed = [...this.installed, key];
  }

  /** What the install button of a project does, in words. */
  label(): string {
    const { kind, target } = this.catalog;
    if (kind === "modpack") return t("mods.installNewInstance");
    return target ? t("mods.installTo", { name: target.name }) : t("mods.pickInstance");
  }

  async install(p: ProjectSummary) {
    const { kind, target } = this.catalog;
    const key = keyOf(p);
    if (this.isBusy(p)) return;
    if (kind !== "modpack" && !target) {
      toasts.info(t("mods.pickInstance"));
      return;
    }
    this.busy = [...this.busy, key];
    try {
      if (kind === "modpack") {
        await commands.installModpack(p.provider, p.id, null, p.title);
        toasts.info(t("mods.quickStarted", { name: p.title }));
        return;
      }
      if (!(await okToInstall(p, target))) return;
      if (!(await readyForMods(kind, target))) return;
      const plan = await commands.planContentInstall(target!.id, p.provider, p.id, null, kind);
      if (plan.optional.length || plan.incompatible.length || plan.unavailable.length) {
        this.planFor = p;
        return;
      }
      await commands.installContent(target!.id, p.provider, p.id, null, kind, [], p.title);
      // The player may be looking at another instance by now.
      if (this.catalog.targetId === target!.id) this.add(key);
      toasts.success(t("mods.quickDone", { name: p.title, target: target!.name }));
      if (kind === "dataPack") pointToWorlds(target!);
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      this.busy = this.busy.filter((k) => k !== key);
    }
  }
}
