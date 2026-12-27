// What the Friends page does with the local list: saving it, adding by nickname, the address a
// friend shared, and joining them. Kept on this computer, no Aerion server involved.
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { ui } from "../../stores/ui.svelte";
import { commands, errorMessage } from "../../api";
import type { Friend_Serialize as Friend } from "../../bindings";
import { t } from "../../i18n/index.svelte";

export const validName = (n: string) => /^[A-Za-z0-9_]{1,16}$/.test(n);
export const localFriends = () => app.settings?.friends ?? [];

export async function saveFriends(next: Friend[]) {
  try {
    await app.saveSettings({ friends: next });
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}

/** Changes one entry; a person not on the list yet (a chat friend) is put on it. */
export async function update(entry: Friend, patch: Partial<Friend>) {
  const list = localFriends();
  const next = { ...entry, ...patch };
  await saveFriends(
    list.some((f) => f.name === entry.name)
      ? list.map((f) => (f.name === entry.name ? next : f))
      : [...list, next],
  );
}

export const entry = (
  name: string,
  uuid: string | null = null,
  skinUrl: string | null = null,
  pending = false,
): Friend => ({
  pending,
  name,
  uuid,
  skinUrl,
  address: null,
  instanceId: null,
  added: Math.floor(Date.now() / 1000),
});

/**
 * With the chat on, "add" is an invitation: the other side has to accept before the two are
 * friends. The nickname is kept (as pending) so the invitation shows with a name and a face.
 */
export async function inviteByName(n: string): Promise<boolean> {
  try {
    const p = await commands.lookupPlayer(n);
    const real = await commands.chatInvite(n);
    toasts.success(t("chat.invited", { name: real }));
    if (p && !localFriends().some((f) => f.name.toLowerCase() === p.name.toLowerCase())) {
      await saveFriends([...localFriends(), entry(p.name, p.uuid, p.skinUrl, true)]);
    }
    return true;
  } catch (e) {
    toasts.error(errorMessage(e));
    return false;
  }
}

/** Takes someone off the list without asking (their friendship was just ended). */
export async function forget(f: Friend) {
  await saveFriends(localFriends().filter((x) => x.name !== f.name));
}

/** Adds a nickname; false when the player changed their mind about an unknown one. */
export async function addByName(n: string): Promise<boolean> {
  const p = await commands.lookupPlayer(n).catch(() => undefined);
  if (p === null) {
    const ok = await dialogs.confirm({
      title: t("friends.unknownTitle", { name: n }),
      text: t("friends.unknownText"),
      confirmLabel: t("friends.addAnyway"),
    });
    if (!ok) return false;
  }
  await saveFriends([...localFriends(), entry(p?.name ?? n, p?.uuid ?? null, p?.skinUrl ?? null)]);
  return true;
}

export async function remove(f: Friend) {
  const ok = await dialogs.confirm({
    title: t("friends.removeTitle", { name: f.name }),
    confirmLabel: t("common.delete"),
    danger: true,
  });
  if (ok) await saveFriends(localFriends().filter((x) => x.name !== f.name));
}

export async function refreshSkin(f: Friend) {
  const p = await commands.lookupPlayer(f.name).catch(() => null);
  if (p) await update(f, { name: p.name, uuid: p.uuid, skinUrl: p.skinUrl });
}

/**
 * The address from the clipboard, or typed in when the clipboard can't be read. Returns the new
 * address, or null when none was set.
 */
export async function setAddress(f: Friend, fromClipboard: boolean): Promise<string | null> {
  let text: string | null = null;
  if (fromClipboard) text = await navigator.clipboard.readText().catch(() => null);
  let address = text ? await commands.parseFriendAddress(text) : null;
  if (!address) {
    const typed = await dialogs.prompt({
      title: t("friends.addressTitle", { name: f.name }),
      text: t("friends.addressText"),
      value: f.address ?? "",
      placeholder: "abc-def.eu.e4mc.link",
    });
    if (typed === null) return null;
    if (!typed.trim()) {
      await update(f, { address: null });
      return null;
    }
    address = await commands.parseFriendAddress(typed);
    if (!address) {
      toasts.error(t("friends.badAddress"));
      return null;
    }
  }
  await update(f, { address });
  return address;
}

export const instanceFor = (f: Friend) =>
  app.instances.find((i) => i.id === f.instanceId) ?? app.lastInstance ?? app.instances[0] ?? null;

/** There is an address and an instance that isn't busy. */
export function canJoin(f: Friend): boolean {
  const inst = instanceFor(f);
  return !!f.address && !!inst && !app.isBusy(inst.id);
}

export async function join(f: Friend) {
  const inst = instanceFor(f);
  if (!inst || !f.address) return;
  if (!app.selectedAccount) {
    ui.accountHelp = "auth.noAccount";
    return;
  }
  try {
    await commands.joinServer(inst.id, f.address);
    toasts.info(t("friends.joining", { name: f.name, instance: inst.name }));
  } catch (e) {
    toasts.error(errorMessage(e));
  }
}
