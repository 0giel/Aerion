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

export function about(p: Person): Line {
  const own = tie(p);
  if (own) return own;
  if (people.hosts(p) || p.chat !== "friend") return world(p);
  const last = people.last(p);
  if (!last) return muted(t("chat.sayHi"));
  return {
    text: last.mine ? t("friends.you", { text: last.text }) : last.text,
    tone: people.unread(p) ? "plain" : "muted",
  };
}
