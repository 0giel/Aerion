// One row per person on the Friends page: the local list (nicknames and hosting addresses, kept
// on this computer) merged with the chat's friends and invites (from the Aerion server).
import type { Friend_Serialize as Friend, FriendLists_Serialize as ChatLists } from "../../bindings";

export type ChatTie = "friend" | "incoming" | "outgoing" | "blocked";

export interface Person {
  key: string;
  name: string;
  /** Without dashes, as the chat uses it; null for a name Mojang doesn't know. */
  uuid: string | null;
  /** The entry in the local list, if there is one. */
  local: Friend | null;
  /** How this person stands on the chat; null when not there (or the chat is off). */
  chat: ChatTie | null;
  /** A friend has Aerion open right now. Null when nobody says. */
  online: boolean | null;
}

export const plainUuid = (uuid: string) => uuid.replaceAll("-", "").toLowerCase();

/** `lists` is null while the chat is off: then only the local list shows. */
export function mergePeople(local: Friend[], lists: ChatLists | null): Person[] {
  const people = new Map<string, Person>();
  for (const f of local) {
    const uuid = f.uuid ? plainUuid(f.uuid) : null;
    const key = uuid ?? `name:${f.name.toLowerCase()}`;
    people.set(key, { key, name: f.name, uuid, local: f, chat: null, online: null });
  }
  const tie = (id: string, name: string | null, chat: ChatTie, online: boolean | null = null) => {
    const uuid = plainUuid(id);
    const known = people.get(uuid);
    if (known) Object.assign(known, { chat, online });
    else people.set(uuid, { key: uuid, name: name ?? uuid.slice(0, 8), uuid, local: null, chat, online });
  };
  for (const p of lists?.friends ?? []) tie(p.uuid, p.name, "friend", p.online ?? null);
  for (const p of lists?.incoming ?? []) tie(p.uuid, p.name, "incoming");
  for (const p of lists?.outgoing ?? []) tie(p.uuid, p.name, "outgoing");
  // A blocked person only marks a local entry; the others are listed apart, to unblock.
  for (const id of lists?.blocked ?? []) {
    const known = people.get(plainUuid(id));
    if (known) known.chat = "blocked";
  }
  // Invited once and nothing came of it (declined, taken back, the chat off): not a friend.
  return [...people.values()].filter((p) => !(p.local?.pending && !p.local.address && isLoose(p)));
}

const isLoose = (p: Person) => p.chat === null || p.chat === "blocked";

/** Invites first, then unread talks, who is hosting, who is online, the newest talk, and by name. */
export function sortPeople(
  people: Person[],
  unread: (p: Person) => number,
  hosting: (p: Person) => boolean,
  online: (p: Person) => boolean,
  lastSent: (p: Person) => number,
): Person[] {
  const rank = (p: Person) =>
    p.chat === "incoming" ? 0 : unread(p) ? 1 : hosting(p) ? 2 : online(p) ? 3 : 4;
  return [...people].sort(
    (a, b) =>
      rank(a) - rank(b) ||
      lastSent(b) - lastSent(a) ||
      a.name.localeCompare(b.name, undefined, { numeric: true }),
  );
}
