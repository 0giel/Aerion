// What an instance has installed (mods, packs, shaders) and what can be done with it. The
// Content tab shows it.
import { SvelteMap } from "svelte/reactivity";
import {
  commands,
  errorMessage,
  type BoostItem,
  type ContentEntry,
  type ContentKind,
  type Instance,
  type ModIssue,
  type Provider,
  type UpdateInfo,
} from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";

/** What each project is, in a sentence: kept while the launcher runs. */
const told = new SvelteMap<string, string>();
const keyOf = (e: ContentEntry) => (e.provider && e.projectId ? `${e.provider}:${e.projectId}` : null);

/** Runs it and says what went wrong, if anything. */
async function tried(run: () => Promise<unknown>) {
  try {
    await run();
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}

export class InstalledContent {
  entries = $state.raw<ContentEntry[]>([]);
  loading = $state(true);
  updates = $state.raw<UpdateInfo[] | null>(null);
  checking = $state(false);
  issues = $state.raw<ModIssue[]>([]);
  /** The performance pack against this instance (`null` where it isn't offered). */
  boost = $state.raw<BoostItem[] | null>(null);
  /** Mods were changed while the game runs: they need a restart, which can bring the player back. */
  changed = $state(false);
  restarting = $state(false);

  constructor(private instance: () => Instance) {}

  private get id() {
    return this.instance().id;
  }

  count = (k: ContentKind) => this.entries.filter((e) => e.kind === k).length;
  updateFor = (e: ContentEntry) => this.updates?.find((u) => u.kind === e.kind && u.fileName === e.fileName);
  /** What it is, in a sentence; nothing for a file added by hand or without the internet. */
  describe = (e: ContentEntry) => told.get(keyOf(e) ?? "");

  load = () =>
    tried(async () => {
      try {
        this.entries = await commands.listContent(this.id);
        void this.checkChanged();
        void this.readAbout();
        this.boost = await commands.boostStatus(this.id).catch(() => null);
        if (this.instance().loader !== "vanilla") this.issues = await commands.checkModHealth(this.id);
        // Updates found in the background are shown without another check.
        if (this.updates === null) {
          const pending = await commands.pendingContentUpdates(this.id);
          if (pending.length) this.updates = pending;
        }
      } finally {
        this.loading = false;
      }
    });

  private async readAbout() {
    const ask = (provider: Provider) => {
      const of = this.entries.filter((e) => e.provider === provider && !told.has(keyOf(e)!));
      const ids = of.flatMap((e) => e.projectId ?? []).sort();
      // Only a nicety: without the internet the rows say the version alone.
      return ids.length ? commands.getProjects(provider, ids).catch(() => []) : [];
    };
    const found = (await Promise.all([ask("modrinth"), ask("curseforge")])).flat();
    for (const p of found) told.set(`${p.provider}:${p.id}`, p.description);
  }

  async checkChanged() {
    const running = !!app.running[this.id];
    this.changed = running && (await commands.modsChangedWhileRunning(this.id).catch(() => false));
  }

  async restart() {
    this.restarting = true;
    await tried(async () => {
      await commands.restartInstance(this.id);
      this.changed = false;
    });
    this.restarting = false;
  }

  toggle = (e: ContentEntry) =>
    tried(async () => {
      await commands.setContentEnabled(this.id, e.kind, e.fileName, !e.enabled);
      this.entries = this.entries.map((x) => (x === e ? { ...x, enabled: !x.enabled } : x));
      void this.checkChanged();
    });

  async remove(e: ContentEntry) {
    const sure = await dialogs.confirm({
      title: t("instance.content.removeTitle", { name: e.title }),
      confirmLabel: t("common.remove"),
      danger: true,
    });
    if (!sure) return;
    await tried(async () => {
      await commands.removeContent(this.id, e.kind, e.fileName);
      this.entries = this.entries.filter((x) => x !== e);
      void this.checkChanged();
    });
  }

  /** Files from the disk, the ones of each kind together. */
  add = (files: [ContentKind, string[]][]) =>
    tried(async () => {
      for (const [kind, paths] of files)
        if (paths.length) await commands.addContentFiles(this.id, kind, paths);
      await this.load();
    });

  checkUpdates = async () => {
    this.checking = true;
    await tried(async () => {
      this.updates = await commands.checkContentUpdates(this.id);
      if (!this.updates.length) toasts.success(t("instance.content.noUpdates"));
    });
    this.checking = false;
  };

  update = (which: UpdateInfo[]) =>
    tried(async () => {
      await commands.applyContentUpdates(this.id, which, false);
      this.updates = this.updates?.filter((u) => !which.includes(u)) ?? null;
      if (!this.updates?.length) this.updates = null;
    });

  disableFile = (file: string) =>
    tried(async () => {
      await commands.setContentEnabled(this.id, "mod", file, false);
      await this.load();
    });

  undo = () =>
    tried(async () => {
      if (!(await commands.undoContentUpdate(this.id))) return;
      toasts.success(t("instance.content.undone"));
      await this.load();
    });

  identify = () =>
    tried(async () => {
      const n = await commands.identifyContent(this.id);
      toasts.success(t("instance.content.identified", { n }));
      await this.load();
    });
}
