// The status bar's facts: services that don't answer and an account that must sign in again,
// checked at start, every few minutes and when the window comes back to the front.
import { commands, type ServiceStatus } from "../api";

const EVERY = 5 * 60_000;
const FOCUS_GAP = 60_000;

class Status {
  now = $state<ServiceStatus | null>(null);
  /** The problem the player closed (shown again when it changes). */
  dismissed = $state("");
  private last = 0;
  private started = false;

  /** One word per problem, the worst first; "" when all is well. */
  get problem(): "" | "relogin" | "offline" | "login" | "session" {
    const s = this.now;
    if (!s) return "";
    if (!s.online) return "offline";
    if (s.relogin) return "relogin";
    if (s.down.some((d) => d !== "session")) return "login";
    if (s.down.includes("session")) return "session";
    return "";
  }

  async check() {
    this.last = Date.now();
    try {
      this.now = await commands.serviceStatus();
    } catch {
      // A failed check says nothing about the services: keep what was known.
    }
  }

  start() {
    if (this.started) return;
    this.started = true;
    void this.check();
    setInterval(() => void this.check(), EVERY);
    window.addEventListener("focus", () => {
      if (Date.now() - this.last > FOCUS_GAP) void this.check();
    });
  }
}

export const status = new Status();
