// The lines about a person on the Friends page: what matters most about them right now (on a
// tile, beside the chosen one), and whether there is a world to join (the chosen one).
import { people } from "../../stores/people.svelte";
import { t } from "../../i18n/index.svelte";
import type { Person } from "./people";

export interface Line {
  text: string;
  tone: "muted" | "ok" | "plain";
}
const muted = (text: string): Line => ({ text, tone: "muted" });

/** The world they host, or why there is none to join. */
export function world(p: Person): Line {
  const st = people.hosts(p);
  if (st)
    return { text: t("friends.hosting", { online: st.online, max: st.max, ping: st.pingMs }), tone: "ok" };
  if (!p.local?.address)
    return muted(t(people.chatOn && !p.chat ? "friends.savedShort" : "friends.noAddressShort"));
  return muted(st === false ? t("friends.notHosting") : p.local.address);
}

/** An invitation or a block; null for everyone else. */
export function tie(p: Person): Line | null {
  if (p.chat === "incoming") return { text: t("chat.wantsFriend"), tone: "plain" };
  if (p.chat === "outgoing") return muted(t("chat.invitedShort"));
  if (p.chat === "blocked") return muted(t("chat.isBlocked"));
  return null;
}

/** Under a name: an invitation, a world, or that they aren't a friend yet. Nothing for a friend with
 *  no world: their new messages are counted beside the name, and the talk is a click away. */
export function about(p: Person): Line | null {
  if (!tie(p) && p.chat === "friend" && !people.hosts(p)) return null;
  return tie(p) ?? world(p);
}
