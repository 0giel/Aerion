// The player's friends as every page shows them: the local list merged with the chat's friends
// (pages/friends/people.ts), their faces, who is online and who is hosting a world right now. The
// Aerion server says who has Aerion open; without the chat only an address they shared can be asked.
import { chat } from "./chat.svelte";
import { app } from "./app.svelte";
import { commands, DEFAULT_SKIN } from "../api";
import type { ServerStatus_Serialize as ServerStatus } from "../bindings";
import { mergePeople, sortPeople, type Person } from "../pages/friends/people";

const PING_MS = 30_000;

class People {
  /** Live status per address: a status, `false` when nobody answers, absent while unknown. */
  private status = $state.raw<Record<string, ServerStatus | false>>({});
  /** Faces of chat people not on the local list, looked up once by name. */
  private looked = $state.raw<Record<string, string | null>>({});

  private readonly local = $derived(app.settings?.friends ?? []);
  readonly chatOn = $derived(!!app.settings?.aerionServer && !!chat.state?.enabled);
  /** Only then it is fresh who is online. */
  private readonly connected = $derived(this.chatOn && !!chat.state?.online);
  /** Everyone, invitations too; who matters most right now comes first. */
  readonly all = $derived(
    sortPeople(
      mergePeople(this.local, this.chatOn ? chat.state!.lists : null),
      (p) => this.unread(p),
      (p) => !!this.hosts(p),
      (p) => this.online(p),
      (p) => this.last(p)?.sent ?? 0,
    ),
  );
  /** Friends only: with the chat on, those who accepted. */
  readonly friends = $derived(this.all.filter((p) => !this.chatOn || p.chat === "friend"));
  readonly hosting = $derived(this.all.filter((p) => p.chat !== "blocked" && this.hosts(p)));

  /** Friends who are here right now, whoever hosts a world first. */
  readonly active = $derived(
    this.friends
      .filter((p) => this.online(p) || this.hosts(p))
      .sort((a, b) => Number(!!this.hosts(b)) - Number(!!this.hosts(a))),
  );
  /** Whether it is known who is online: the chat is connected, and its server says so. */
  readonly known = $derived(this.connected && this.friends.some((p) => p.online !== null));

  /** A friend has Aerion open. */
  online(p: Person): boolean {
    return this.connected && p.online === true;
  }
  /** The world a person hosts: its status, `false` when nobody answers, absent while unknown. */
  hosts(p: Person) {
    return p.local?.address ? this.status[p.local.address] : undefined;
  }
  unread(p: Person) {
    return p.uuid ? (chat.unread[p.uuid] ?? 0) : 0;
  }
  /** Something is waiting: their invitation, a new message, a world to join. */
  matters(p: Person) {
    return p.chat === "incoming" || this.unread(p) > 0 || (p.chat !== "blocked" && !!this.hosts(p));
  }
  /** The newest message with them. */
  last(p: Person) {
    return this.chatOn && p.uuid ? chat.state?.last[p.uuid] : undefined;
  }
  skin(p: Person): string {
    return p.local?.skinUrl ?? (p.uuid ? this.looked[p.uuid] : null) ?? DEFAULT_SKIN;
  }

  async ping(address: string) {
    let answer: ServerStatus | false = false;
    try {
      const s = await commands.serverStatus(address);
      // The e4mc relay answers for addresses nobody hosts right now, with 0 slots.
      if (s.max > 0) answer = s;
    } catch {
      /* nobody there */
    }
    this.status = { ...this.status, [address]: answer };
  }

  /** Called by a page that shows friends: while it is open, faces and hosted worlds stay fresh. */
  follow() {
    $effect(() => {
      const addresses = [...new Set(this.local.map((f) => f.address).filter((a): a is string => !!a))];
      const ask = () => !document.hidden && addresses.forEach((a) => void this.ping(a));
      ask();
      const timer = setInterval(ask, PING_MS);
      return () => clearInterval(timer);
    });
    $effect(() => {
      for (const p of this.all) {
        if (p.local || !p.uuid || p.uuid in this.looked) continue;
        const uuid = p.uuid;
        this.looked = { ...this.looked, [uuid]: null };
        void commands
          .lookupPlayer(p.name)
          .then((x) => (this.looked = { ...this.looked, [uuid]: x?.skinUrl ?? null }))
          .catch(() => {});
      }
    });
  }
}

export const people = new People();
