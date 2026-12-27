// How a talk reads: messages one after another from the same person are one run, with one time.
import type { ChatMessage } from "../../api";

const RUN_S = 5 * 60;

/** Whether the time stands under this message: it is the last of its run, or it has something of
 *  its own to say (it waits, or wasn't sent). */
export function endsRun(m: ChatMessage, next: ChatMessage | undefined): boolean {
  if (!next || m.pending || m.failed) return true;
  return next.mine !== m.mine || next.sent - m.sent > RUN_S;
}
