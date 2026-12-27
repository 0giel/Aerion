// The worlds of an instance and their copies (on this computer and on Google Drive), and what can be
// done with them. The Worlds tab shows it.
import { commands, errorMessage, type Instance } from "../../api";
import type { CloudBackup, WorldBackup, WorldInfo, WorldSync } from "../../bindings";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { cloud } from "../../stores/cloud.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";

export class Worlds {
  /** The one played last first; `null` until they are read. */
  list = $state.raw<WorldInfo[] | null>(null);
  private backups = $state.raw<WorldBackup[]>([]);
  /** What is being done: `b:` a copy of a world, `r:` bringing one back, `d:` and `c:` deleting one. */
  busy = $state<string | null>(null);
  /** The folders of the worlds that are kept on the Drive. */
  private cloudOn = $state.raw<string[]>([]);
  private cloudList = $state.raw<CloudBackup[]>([]);
  private cloudState = $state.raw<Record<string, WorldSync>>({});

  constructor(private instance: () => Instance) {}

  private get id() {
    return this.instance().id;
  }

  copiesOf = (w: WorldInfo) => this.backups.filter((b) => b.world === w.folder);
  /** Copies of worlds that are gone. */
  get orphaned() {
    return this.backups.filter((b) => !this.list?.some((w) => w.folder === b.world));
  }
  keptInCloud = (w: WorldInfo) => this.cloudOn.includes(w.folder);
  cloudCopiesOf = (w: WorldInfo) =>
    this.cloudList.filter((b) => b.instanceId === this.id && b.world === w.folder);
  /** Copies on the Drive from other instances and computers. */
  get fromElsewhere() {
    return this.cloudList.filter(
      (b) => b.instanceId !== this.id || !this.list?.some((w) => w.folder === b.world),
    );
  }

  uploading = (w: WorldInfo) =>
    app.tasks.some(
      (x) =>
        x.kind === "cloudUpload" &&
        x.status === "running" &&
        x.instanceId === this.id &&
        x.subject === w.name,
    );

  /** Where the copy of a chosen world stands: icon, colour and words. */
  syncLook(w: WorldInfo) {
    let st = this.uploading(w) ? "uploading" : (this.cloudState[w.folder] ?? "never");
    // No copy left on the Drive (deleted there by hand): not sent after all.
    if ((st === "synced" || st === "pending") && !this.cloudCopiesOf(w).length) st = "never";
    const icon = st === "synced" ? "cloudCheck" : "cloudUp";
    const tone = st === "synced" ? "ok" : st === "uploading" ? "busy" : "warn";
    return { icon, tone, label: t(`cloud.state.${st}`) };
  }

  async load() {
    const [list, backups] = await Promise.all([
      commands.listWorlds(this.id).catch(() => []),
      commands.listWorldBackups(this.id).catch(() => []),
    ]);
    this.list = list.sort((a, b) => b.lastPlayed - a.lastPlayed);
    this.backups = backups;
  }

  async loadCloud() {
    if (!cloud.ready) {
      this.cloudOn = [];
      this.cloudList = [];
      this.cloudState = {};
      return;
    }
    const [all, list] = await Promise.all([cloud.overview(), cloud.backups()]);
    const mine = all.filter((w) => w.instanceId === this.id);
    this.cloudOn = mine.map((w) => w.folder);
    this.cloudState = Object.fromEntries(mine.map((w) => [w.folder, w.state]));
    this.cloudList = list;
  }

  async toggleCloud(w: WorldInfo) {
    const on = !this.keptInCloud(w);
    try {
      this.cloudOn = await commands.cloudSetWorld(this.id, w.folder, on);
      // The first copy goes up right away.
      if (on) await commands.cloudUpload(this.id, w.folder);
    } catch (e) {
      cloud.fail(e);
    }
    void this.loadCloud();
  }

  async setEvery(on: boolean) {
    await cloud.setInstance(this.id, on);
    void this.loadCloud();
  }

  async upload(w: WorldInfo) {
    try {
      await commands.cloudUpload(this.id, w.folder);
    } catch (e) {
      cloud.fail(e);
    }
  }

  /** A world from another instance or computer: it comes in beside any world here. */
  async restoreCloud(b: CloudBackup) {
    try {
      await commands.cloudRestore(this.id, b, false);
    } catch (e) {
      cloud.fail(e);
    }
  }

  async removeCloud(b: CloudBackup) {
    const sure = await dialogs.confirm({
      title: t("cloud.deleteTitle"),
      text: t("cloud.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!sure) return;
    this.busy = `c:${b.id}`;
    try {
      await commands.cloudDelete(b.id);
      this.cloudList = this.cloudList.filter((x) => x.id !== b.id);
    } catch (e) {
      cloud.fail(e);
    } finally {
      this.busy = null;
    }
  }

  private async run(key: string, fn: () => Promise<unknown>, done?: string) {
    this.busy = key;
    try {
      await fn();
      if (done) toasts.success(done);
      await this.load();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      this.busy = null;
    }
  }

  backup = (w: WorldInfo) =>
    this.run(`b:${w.folder}`, () => commands.backupWorld(this.id, w.folder), t("instance.worlds.backedUp"));

  async restore(b: WorldBackup) {
    const sure = await dialogs.confirm({
      title: t("instance.worlds.restoreTitle", { world: b.world }),
      text: t("instance.worlds.restoreText"),
      confirmLabel: t("instance.worlds.restore"),
    });
    if (sure)
      await this.run(
        `r:${b.file}`,
        () => commands.restoreWorldBackup(this.id, b.file),
        t("instance.worlds.restored"),
      );
  }

  async remove(b: WorldBackup) {
    const sure = await dialogs.confirm({
      title: t("instance.worlds.deleteBackupTitle"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (sure) await this.run(`d:${b.file}`, () => commands.deleteWorldBackup(this.id, b.file));
  }
}
