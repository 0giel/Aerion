// Friends' chat as the interface sees it: the state from the launcher (on/off, connection,
// friends and invites, the newest message with each friend), refreshed on every chat event, and
// the friend whose talk is open. A message from a friend whose talk isn't open shows a notice
// and counts as unread until the talk is opened. The background work is in src-tauri/src/chat.rs.
import { commands, events, type ChatState } from "../api";
import { t } from "../i18n/index.svelte";
import { router } from "./router.svelte";
import { toasts } from "./toasts.svelte";

class Chat {
  state = $state.raw<ChatState | null>(null);
  /** The friend (UUID) whose talk is open on the Friends page. */
  open = $state<string | null>(null);
  /** Unread messages per friend, since the launcher started. */
  unread = $state<Record<string, number>>({});
  /** Bumped on every message event, so an open talk reloads. */
  tick = $state(0);

  async refresh() {
    this.state = await commands.chatState().catch(() => this.state);
  }

  /** Called once at start; returns the function that stops listening. */
  start(): () => void {
    void this.refresh();
    const stop = events.chatEvent.listen(({ payload: e }) => {
      if (e.kind === "message" && e.friend) {
        this.tick++;
        const visible = router.page === "friends" && this.open === e.friend;
        if (!visible) {
          this.unread = { ...this.unread, [e.friend]: (this.unread[e.friend] ?? 0) + 1 };
          const name = this.name(e.friend);
          toasts.info(t("chat.from", { name }), {
            label: t("chat.openTalk"),
            run: () => this.show(e.friend!),
          });
        }
      }
      if (e.kind === "sent") this.tick++;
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
    const { [uuid]: _, ...rest } = this.unread;
    this.unread = rest;
    router.go("friends");
  }

  /** Whether the UUID is a friend on the chat (both sides added). */
  isFriend(uuid: string | null | undefined): boolean {
    return !!uuid && !!this.state?.lists.friends.some((f) => f.uuid === uuid);
  }
}

export const chat = new Chat();
