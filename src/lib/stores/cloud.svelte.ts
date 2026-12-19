// Google Drive backups: connection state shared by Settings and the Worlds tab.
import { commands, errorMessage, events, toErrorInfo } from "../api";
import type { CloudBackup, CloudStatus } from "../bindings";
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
