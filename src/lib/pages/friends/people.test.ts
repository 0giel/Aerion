import { describe, expect, it } from "vitest";
import type { Friend_Serialize as Friend } from "../../bindings";
import { mergePeople, sortPeople } from "./people";

const BEA = "22222222222222222222222222222222";
const local = (name: string, uuid: string | null): Friend => ({
  name,
  uuid,
  skinUrl: null,
  address: null,
  instanceId: null,
  added: 0,
  pending: false,
});
const lists = (over: Partial<Parameters<typeof mergePeople>[1] & object> = {}) => ({
  friends: [],
  incoming: [],
  outgoing: [],
  blocked: [],
  ...over,
});

describe("people on the Friends page", () => {
  it("shows someone on both lists once, whatever the form of the UUID", () => {
    const dashed = "22222222-2222-2222-2222-222222222222";
    const people = mergePeople(
      [local("Bea", dashed)],
      lists({ friends: [{ uuid: BEA, name: "Bea", online: null }] }),
    );
    expect(people).toHaveLength(1);
    expect(people[0]).toMatchObject({ uuid: BEA, chat: "friend" });
  });

  it("keeps offline names and adds chat-only people", () => {
    const people = mergePeople(
      [local("Offline", null)],
      lists({ incoming: [{ uuid: BEA, name: null, online: null }], blocked: ["3".repeat(32)] }),
    );
    expect(people.map((p) => [p.name, p.chat])).toEqual([
      ["Offline", null],
      ["22222222", "incoming"],
    ]);
  });

  it("knows who is online only from the chat's friends", () => {
    const friends = [
      { uuid: BEA, name: "Bea", online: true },
      { uuid: "4".repeat(32), name: "Old", online: null },
    ];
    const people = mergePeople([local("Bea", BEA), local("Offline", null)], lists({ friends }));
    expect(people.map((p) => p.online)).toEqual([true, null, null]);
  });

  it("marks a blocked person on the local list, and shows no chat while it is off", () => {
    expect(mergePeople([local("Bea", BEA)], lists({ blocked: [BEA] }))[0].chat).toBe("blocked");
    expect(mergePeople([local("Bea", BEA)], null)[0].chat).toBeNull();
  });

  it("puts invites first, then unread, hosting, online and the newest talk", () => {
    const people = mergePeople(
      ["Zed", "Ann", "Host", "Talk", "New", "On"].map((n) => local(n, null)),
      null,
    );
    people.find((p) => p.name === "Zed")!.chat = "incoming";
    const sorted = sortPeople(
      people,
      (p) => (p.name === "New" ? 2 : 0),
      (p) => p.name === "Host",
      (p) => p.name === "On",
      (p) => (p.name === "Talk" ? 100 : 0),
    );
    expect(sorted.map((p) => p.name)).toEqual(["Zed", "New", "Host", "On", "Talk", "Ann"]);
  });

  it("counts an invited person as a friend only once they accept", () => {
    const invited = { ...local("Bea", BEA), pending: true };
    const sent = mergePeople([invited], lists({ outgoing: [{ uuid: BEA, name: null, online: null }] }));
    expect([sent[0].name, sent[0].chat]).toEqual(["Bea", "outgoing"]);
    const accepted = mergePeople([invited], lists({ friends: [{ uuid: BEA, name: "Bea", online: null }] }));
    expect(accepted[0].chat).toBe("friend");
    // Declined, or the chat switched off: gone, not left behind as a friend.
    expect(mergePeople([invited], lists())).toEqual([]);
    expect(mergePeople([invited], null)).toEqual([]);
    expect(mergePeople([{ ...invited, address: "a.e4mc.link" }], null)).toHaveLength(1);
  });
});
