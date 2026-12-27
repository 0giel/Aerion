// What can be done with someone on the chat: answering an invitation, ending the friendship,
// blocking and reporting. It goes through the Aerion server; the list on this computer is in
// local.ts.
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { commands, errorMessage } from "../../api";
import { t } from "../../i18n/index.svelte";
import * as local from "./local";
import type { Person } from "./people";

/** Whether it worked; if not, a notice says why. */
async function done(what: Promise<unknown>): Promise<boolean> {
  try {
    await what;
    return true;
  } catch (e) {
    toasts.error(errorMessage(e));
    return false;
  }
}

export const accept = (p: Person) => done(commands.chatAccept(p.uuid!));
/** Says no to an invitation, or takes back one's own. */
export const decline = (p: Person) => done(commands.chatRemove(p.uuid!));
export const unblock = (p: Person) => done(commands.chatBlock(p.uuid!, false));

export async function endFriendship(p: Person) {
  const ok = await dialogs.confirm({
    title: t("chat.removeTitle", { name: p.name }),
    confirmLabel: t("chat.remove"),
    danger: true,
  });
  if (ok && (await done(commands.chatRemove(p.uuid!))) && p.local) await local.forget(p.local);
}

export async function block(p: Person) {
  const ok = await dialogs.confirm({
    title: t("chat.blockTitle", { name: p.name }),
    text: t("chat.blockText"),
    confirmLabel: t("chat.block"),
    danger: true,
  });
  if (ok) await done(commands.chatBlock(p.uuid!, true));
}

export async function report(p: Person) {
  const reason = await dialogs.prompt({
    title: t("chat.reportTitle", { name: p.name }),
    text: t("chat.reportText"),
    value: "",
    placeholder: t("chat.reportPlaceholder"),
  });
  if (reason === null) return;
  // The last 20 of the friend's messages go with it: the server keeps none.
  const messages = await commands.chatHistory(p.uuid!).catch(() => []);
  const ids = messages
    .filter((m) => !m.mine)
    .slice(-20)
    .map((m) => m.id);
  if (await done(commands.chatReport(p.uuid!, reason, ids))) toasts.success(t("chat.reported"));
}
