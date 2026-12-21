// Google Drive backups: connection state shared by Settings and the Worlds tab.
import { commands, errorMessage, events, toErrorInfo } from "../api";
import type { CloudBackup, CloudSpace, CloudStatus, CloudWorld, WorldSync } from "../bindings";
import { t } from "../i18n/index.svelte";
import { toasts } from "./toasts.svelte";

class Cloud {
  status = $state.raw<CloudStatus | null>(null);
  connecting = $state(false);
  /** Bumped when a cloud upload or restore ends, so lists reload. */
  version = $state(0);
  private listening = false;

  get ready() {
    return !!this.status?.connected && !this.status.needsReconnect;
  }

  async load() {
    this.status = await commands.cloudStatus().catch(() => null);
    if (this.listening) return;
    this.listening = true;
    void events.taskEvent.listen(({ payload }) => {
      const task = payload as unknown as { kind: string; status: string; error?: { code: string } | null };
      if (task.kind !== "cloudUpload" && task.kind !== "cloudRestore") return;
      if (task.status === "running") return;
      this.version++;
      if (task.kind === "cloudRestore" && task.status === "done")
        toasts.success(t("instance.worlds.restored"));
      if (task.error?.code === "cloud.reconnect") void this.load();
    });
  }

  /** Errors of list/delete calls: an ended sign-in refreshes the state instead of only a toast. */
  fail(e: unknown) {
    if (toErrorInfo(e).code === "cloud.reconnect") void this.load();
    toasts.error(errorMessage(e));
  }

  async connect() {
    this.connecting = true;
    try {
      this.status = await commands.cloudConnect();
      toasts.success(t("cloud.connected"));
    } catch (e) {
      if (toErrorInfo(e).code !== "cancelled") toasts.error(errorMessage(e));
    } finally {
      this.connecting = false;
    }
  }

  cancel() {
    void commands.cloudCancelConnect();
  }

  async disconnect() {
    try {
      this.status = await commands.cloudDisconnect();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async setOptions(keep: number, autoUpload: boolean) {
    try {
      this.status = await commands.cloudSetOptions(keep, autoUpload);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** Every world of an instance to the cloud (new ones too), or none of them. */
  async setInstance(id: string, on: boolean) {
    try {
      this.status = await commands.cloudSetInstance(id, on);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** Used and total space on the Drive; `null` when it can't be read. */
  async space(): Promise<CloudSpace | null> {
    if (!this.ready) return null;
    return commands.cloudSpace().catch(() => null);
  }

  /** Chosen worlds and how their copies stand; local only, so it is quick. */
  async overview(): Promise<CloudWorld[]> {
    if (!this.ready) return [];
    return commands.cloudOverview().catch(() => []);
  }

  async backups(): Promise<CloudBackup[]> {
    if (!this.ready) return [];
    try {
      return await commands.cloudBackups();
    } catch (e) {
      this.fail(e);
      return [];
    }
  }
}

export const cloud = new Cloud();

/** One world in the cloud view: chosen on this computer, or only copies on the Drive. */
export interface CloudRow {
  key: string;
  instanceId: string;
  instanceName: string;
  /** The instance is still on this computer. */
  hasInstance: boolean;
  folder: string;
  name: string;
  /** Chosen for the cloud on this computer. */
  chosen: boolean;
  /** `null` when only Drive copies are known (not chosen here). */
  state: WorldSync | null;
  /** Newest first. */
  copies: CloudBackup[];
  sizeBytes: number;
}

/** Chosen worlds and Drive copies joined by instance and world folder. */
/** `copies` is the Drive's list, or `null` while it loads. A chosen world with no copy left on
 * the Drive (deleted there by hand) counts as not sent. */
export function cloudRows(chosen: CloudWorld[], copies: CloudBackup[] | null): CloudRow[] {
  // eslint-disable-next-line svelte/prefer-svelte-reactivity -- local lookup, not UI state
  const rows = new Map<string, CloudRow>();
  for (const w of chosen) {
    const key = `${w.instanceId}/${w.folder}`;
    rows.set(key, {
      key,
      instanceId: w.instanceId,
      instanceName: w.instanceName ?? "",
      hasInstance: w.instanceName != null,
      folder: w.folder,
      name: w.name ?? "",
      chosen: true,
      state: w.state,
      copies: [],
      sizeBytes: 0,
    });
  }
  for (const b of copies ?? []) {
    const key = `${b.instanceId}/${b.world}`;
    let row = rows.get(key);
    if (!row) {
      row = {
        key,
        instanceId: b.instanceId,
        instanceName: "",
        hasInstance: false,
        folder: b.world,
        name: "",
        chosen: false,
        state: null,
        copies: [],
        sizeBytes: 0,
      };
      rows.set(key, row);
    }
    row.copies.push(b);
    row.sizeBytes += b.sizeBytes;
    row.name ||= b.worldName;
    row.instanceName ||= b.instanceName;
  }
  for (const r of rows.values()) {
    r.copies.sort((a, b) => b.created - a.created);
    r.name ||= r.folder;
    if (copies && !r.copies.length && (r.state === "synced" || r.state === "pending")) r.state = "never";
  }
  return [...rows.values()].sort(
    (a, b) => a.instanceName.localeCompare(b.instanceName) || a.name.localeCompare(b.name),
  );
}
