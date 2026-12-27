// The worlds of the Cloud page: which there are and where their copies stand, which one is chosen,
// and what can be done with them.
import { commands } from "../../api";
import type { CloudBackup, CloudWorld, Place } from "../../bindings";
import { cloudCopies } from "./words";
import { formatBytes, t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { cloud, cloudRows, type CloudRow } from "../../stores/cloud.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { places } from "../../stores/places.svelte";
import { toasts } from "../../stores/toasts.svelte";

export type Sort = "instance" | "size" | "new";
export interface Group {
  /** Empty for one list of all. */
  name: string;
  /** The instance, when it is on this computer. */
  instance?: string;
  rows: CloudRow[];
}

const newest = (r: CloudRow) => r.copies[0]?.created ?? 0;
const waits = (r: CloudRow) => r.state === "pending" || r.state === "never";
/** Its copies but the newest. */
export const olderCopies = (r: CloudRow) => r.copies.slice(1);
export const bytesOf = (copies: CloudBackup[]) => copies.reduce((n, b) => n + b.sizeBytes, 0);
/** The world is on this computer, so it can be sent or switched on and off. */
export const isHere = (r: CloudRow) => r.hasInstance && r.state !== "missing";
/** It is in the cloud: sent from here, or there are copies of it. */
const inCloud = (r: CloudRow) => r.chosen || r.copies.length > 0;

export class CloudWorlds {
  private chosenWorlds = $state.raw<CloudWorld[]>([]);
  /** `null` until the Drive answers. */
  copies = $state.raw<CloudBackup[] | null>(null);
  sort = $state<Sort>("instance");
  query = $state("");
  /** Something is being changed on the Drive. */
  busy = $state(false);
  private picked = $state<string>();

  async load() {
    // The local part first: the Drive's list can take a moment.
    this.chosenWorlds = await cloud.overview();
    this.copies = await cloud.backups();
    // It stays on the stage, also once it is sent and another one waits.
    this.picked ??= this.chosen?.key;
  }

  /** Uploads that run now, also those started elsewhere (after a game, in the Worlds tab). */
  private uploads = $derived(app.tasks.filter((x) => x.kind === "cloudUpload" && x.status === "running"));
  private taskOf = (r: CloudRow) =>
    this.uploads.find((x) => x.instanceId === r.instanceId && x.subject === r.name);
  /** How much of a world is sent, from 0 to 1; `null` when it isn't known. */
  uploadOf(r: CloudRow): number | null {
    const p = this.taskOf(r)?.progress;
    return p?.totalBytes ? Math.min(1, p.doneBytes / p.totalBytes) : null;
  }

  /** Those in the cloud, then the ones played lately that are not. */
  private all = $derived.by(() => {
    const rows = cloudRows(this.chosenWorlds, this.copies).map((r): CloudRow => {
      // An instance still on this computer, even when none of its worlds is chosen here.
      const inst = app.instances.find((i) => i.id === r.instanceId);
      const row = inst ? { ...r, hasInstance: true, instanceName: inst.name } : r;
      return this.taskOf(row) ? { ...row, state: "uploading" } : row;
    });
    const others = places.all
      .filter(
        (p) => p.kind === "world" && !rows.some((r) => r.instanceId === p.instanceId && r.folder === p.key),
      )
      .map((p) => rowOf(p));
    return [...rows, ...others.filter((r) => r.hasInstance)];
  });
  get count() {
    return this.all.length;
  }
  private found = $derived.by(() => {
    const words = this.query.trim().toLocaleLowerCase();
    return words
      ? this.all.filter((r) => `${r.name} ${r.instanceName}`.toLocaleLowerCase().includes(words))
      : this.all;
  });

  /** The worlds in the cloud, by instance or as one list. */
  groups = $derived.by((): Group[] => {
    const rows = this.found.filter(inCloud);
    if (this.sort !== "instance") {
      const by = this.sort === "size" ? (r: CloudRow) => r.sizeBytes : newest;
      return rows.length ? [{ name: "", rows: rows.sort((a, b) => by(b) - by(a)) }] : [];
    }
    const out: Group[] = [];
    for (const r of rows) {
      const name = r.instanceName || t("cloud.noInstance");
      const instance = r.hasInstance ? r.instanceId : undefined;
      const last = out.at(-1);
      if (last?.name === name && last.instance === instance) last.rows.push(r);
      else out.push({ name, instance, rows: [r] });
    }
    return out;
  });
  /** Worlds on this computer that are not in the cloud. */
  outside = $derived(this.found.filter((r) => !inCloud(r)));

  /** The world on the stage: the picked one, else one that waits to be sent, else the last saved. */
  chosen = $derived(
    this.all.find((r) => r.key === this.picked) ??
      this.all.find((r) => r.chosen && waits(r)) ??
      this.all.filter(inCloud).sort((a, b) => newest(b) - newest(a))[0] ??
      this.all[0],
  );
  choose = (r: CloudRow) => (this.picked = r.key);

  /** Bytes of Aerion's copies on the Drive. */
  size = $derived(bytesOf(this.copies ?? []));
  /** Bytes that only older copies take. */
  spare = $derived(bytesOf(this.all.flatMap(olderCopies)));

  private async act(run: () => Promise<unknown>) {
    this.busy = true;
    try {
      await run();
    } catch (e) {
      cloud.fail(e);
    } finally {
      this.busy = false;
      await this.load();
    }
  }

  send = (r: CloudRow) => this.act(() => commands.cloudUpload(r.instanceId, r.folder));

  /** Keep a world in the cloud (its first copy goes up at once), or stop sending it. */
  toggle = (r: CloudRow) => {
    this.choose(r);
    return this.act(async () => {
      await commands.cloudSetWorld(r.instanceId, r.folder, !r.chosen);
      if (!r.chosen && !r.copies.length) await commands.cloudUpload(r.instanceId, r.folder);
    });
  };

  everyOn = (instance: string) => !!cloud.status?.every.includes(instance);
  /** All worlds of an instance, new ones too. */
  toggleEvery = (instance: string) => this.act(() => cloud.setInstance(instance, !this.everyOn(instance)));

  /** Leaves only the newest copy of a world, or of all of them. */
  async prune(world?: CloudRow) {
    const old = (world ? [world] : this.all).flatMap(olderCopies);
    if (!old.length) return;
    const size = formatBytes(bytesOf(old));
    const ok = await dialogs.confirm({
      title: world ? t("cloud.pruneWorldTitle", { world: world.name }) : t("cloud.pruneAllTitle"),
      text: t("cloud.pruneText", { copies: cloudCopies(old.length), size }),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    await this.act(async () => {
      for (const b of old) await commands.cloudDelete(b.id);
      toasts.success(t("cloud.pruned", { size }));
    });
  }

  /** Deletes every copy of a world and stops sending it. */
  async remove(r: CloudRow) {
    const ok = await dialogs.confirm({
      title: t("cloud.removeWorldTitle", { world: r.name }),
      text: [t("cloud.removeWorldText"), r.chosen && t("cloud.removeWorldKeep")].filter(Boolean).join(" "),
      confirmLabel: t("cloud.removeWorld"),
      danger: true,
    });
    if (!ok) return;
    await this.act(async () => {
      if (r.chosen) await commands.cloudSetWorld(r.instanceId, r.folder, false);
      for (const b of r.copies) await commands.cloudDelete(b.id);
    });
  }
}

/** A world played lately that is not in the cloud. */
function rowOf(p: Place): CloudRow {
  const inst = app.instances.find((i) => i.id === p.instanceId);
  return {
    key: `${p.instanceId}/${p.key}`,
    instanceId: p.instanceId,
    instanceName: inst?.name ?? "",
    hasInstance: !!inst,
    folder: p.key,
    name: p.name || p.key,
    chosen: false,
    state: null,
    copies: [],
    sizeBytes: 0,
  };
}

/** How a world looked last, if it is on this computer and the mod has seen it. */
export function pictureOf(r: CloudRow, small = false): string | undefined {
  const inst = app.instances.find((i) => i.id === r.instanceId);
  const place = places.of(r.instanceId).find((p) => p.kind === "world" && p.key === r.folder);
  return inst && place?.view ? places.picture(inst, place, small) : undefined;
}
