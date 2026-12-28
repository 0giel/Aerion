import { describe, expect, it } from "vitest";
import type { LogLine } from "./api";
import { countLevels, logRows, pieces, type Level } from "./logLines";

const line = (level: LogLine["level"], text: string, thread: string | null = null): LogLine => ({
  time: 5,
  level,
  thread,
  logger: null,
  text,
});
const LOG = [
  line("info", "Loading"),
  line("warn", "Missing sound", "Render thread"),
  line("error", "Boom\n  at Waystone"),
  line("fatal", "Stopped"),
  line("trace", "tick"),
  line("raw", "Picked up options"),
];
const only = (...l: Level[]) => new Set<Level>(l);

describe("a game's log", () => {
  it("counts by the levels on the screen", () => {
    expect(countLevels(LOG)).toEqual({ info: 1, warn: 1, error: 2, debug: 1, raw: 1 });
  });

  it("shows everything but debug, until levels are chosen", () => {
    expect(logRows(LOG, only(), "").map((r) => r.text)).not.toContain("tick");
    expect(logRows(LOG, only(), "")).toHaveLength(6);
    expect(logRows(LOG, only("debug"), "").map((r) => r.text)).toEqual(["tick"]);
    expect(logRows(LOG, only("warn", "error"), "")).toHaveLength(4);
  });

  it("finds lines by their text or thread, whole with what follows", () => {
    expect(logRows(LOG, only(), " WAYSTONE ").map((r) => [r.text, r.head])).toEqual([
      ["Boom", true],
      ["  at Waystone", false],
    ]);
    expect(logRows(LOG, only(), "render")).toHaveLength(1);
  });

  it("cuts a text at the matches", () => {
    expect(pieces("a Mod and a mod", "mod")).toEqual(["a ", "Mod", " and a ", "mod", ""]);
    expect(pieces("text", "")).toEqual(["text"]);
  });
});
