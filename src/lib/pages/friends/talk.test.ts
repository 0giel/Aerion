import { describe, expect, it } from "vitest";
import type { ChatMessage } from "../../api";
import { endsRun } from "./talk";

const m = (mine: boolean, sent: number, more: Partial<ChatMessage> = {}) =>
  ({ id: `${sent}`, mine, text: "x", sent, seq: 0, pending: false, failed: false, ...more }) as ChatMessage;

describe("endsRun", () => {
  it("gives one time to messages sent one after another", () => {
    expect(endsRun(m(true, 100), m(true, 160))).toBe(false);
  });
  it("ends when the other person writes, after a break, and at the end", () => {
    expect(endsRun(m(true, 100), m(false, 110))).toBe(true);
    expect(endsRun(m(true, 100), m(true, 900))).toBe(true);
    expect(endsRun(m(true, 100), undefined)).toBe(true);
  });
  it("always tells about a message that wasn't sent", () => {
    expect(endsRun(m(true, 100, { failed: true }), m(true, 110))).toBe(true);
  });
});
