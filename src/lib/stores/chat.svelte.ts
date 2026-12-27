// Friends' chat as the interface sees it: the state from the launcher (on/off, connection,
// friends and invites, the newest message with each friend, unread counts), refreshed on every
// chat event, and the friend whose talk is open. A message from a friend whose talk isn't open
// shows a notice. Unread counts live in the launcher, so a talk read in the game is read here too.
// The background work is in src-tauri/src/chat.rs.
import { commands, events, type ChatState } from "../api";
import { t } from "../i18n/index.svelte";
import { router } from "./router.svelte";
import { toasts } from "./toasts.svelte";

class Chat {
  state = $state.raw<ChatState | null>(null);
  /** The person chosen on the Friends page (their `key`: the UUID, if they have one). */
  open = $state<string | null>(null);
  /** Unread messages per friend (read here or in the game). */
  get unread(): Partial<Record<string, number>> {
    return this.state?.unread ?? {};
  }
  /** Bumped on every message event, so an open talk reloads. */
  tick = $state(0);

  /** Invitations already told about. */
  private invited = new Set<string>();

  async refresh() {
    this.state = await commands.chatState().catch(() => this.state);
    this.tellInvites();
  }

  private tellInvites() {
    for (const p of this.state?.lists.incoming ?? []) {
      if (this.invited.has(p.uuid)) continue;
      this.invited.add(p.uuid);
      if (router.page === "friends") continue;
      toasts.info(t("chat.invitedYou", { name: this.name(p.uuid) }), {
        label: t("chat.openTalk"),
        run: () => router.go("friends"),
      });
    }
  }

  /** Called once at start; returns the function that stops listening. */
  start(): () => void {
    void this.refresh();
    const stop = events.chatEvent.listen(({ payload: e }) => {
      if (e.kind === "message" && e.friend) {
        this.tick++;
        const visible = router.page === "friends" && this.open === e.friend;
        if (visible) void commands.chatRead(e.friend);
        else {
          const name = this.name(e.friend);
          toasts.info(t("chat.from", { name }), {
            label: t("chat.openTalk"),
            run: () => this.show(e.friend!),
          });
        }
      }
      // Sent, or written in the game: an open talk shows it.
      if (e.kind === "sent" || e.kind === "written") this.tick++;
      void this.refresh();
    });
    return () => void stop.then((f) => f());
  }

  name(uuid: string): string {
    const s = this.state?.lists;
    const p = [...(s?.friends ?? []), ...(s?.incoming ?? []), ...(s?.outgoing ?? [])].find(
      (x) => x.uuid === uuid,
    );
    return p?.name ?? uuid.slice(0, 8);
  }

  /** Opens the talk with a friend on the Friends page. */
  show(uuid: string) {
    this.open = uuid;
    void commands.chatRead(uuid);
    router.go("friends");
  }

  /** Whether the UUID is a friend on the chat (both sides added). */
  isFriend(uuid: string | null | undefined): boolean {
    return !!uuid && !!this.state?.lists.friends.some((f) => f.uuid === uuid);
  }
}

export const chat = new Chat();
