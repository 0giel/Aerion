import { describe, expect, it } from "vitest";
import { badges, dayHours, months, records, servers, weekdays, type Play } from "./playBadges";

const at = (y: number, mo: number, d: number, h: number) => new Date(y, mo, d, h).getTime() / 1000;
const play = (start: number, hours: number, srv: [string, number][] = []): Play => ({
  start,
  secs: hours * 3600,
  servers: srv.map(([host, h]) => ({ host, secs: h * 3600 })),
});
const get = (list: ReturnType<typeof badges>, id: string) => list.find((b) => b.id === id)!;

describe("play badges", () => {
  it("early bird needs most play before 9 and a few games", () => {
    const mornings = [1, 2, 3, 4, 5].map((d) => play(at(2026, 11, d, 7), 1));
    expect(get(badges(mornings), "earlyBird").earned).toBe(true);
    expect(get(badges(mornings.slice(0, 3)), "earlyBird").earned).toBe(false);
    expect(get(badges(mornings), "nightOwl").earned).toBe(false);
  });
  it("marathon and a long day", () => {
    const b = badges([play(at(2026, 11, 1, 10), 3), play(at(2026, 11, 1, 18), 2.5)]);
    expect(get(b, "marathon").earned).toBe(false);
    expect(get(b, "gamer").earned).toBe(true);
    expect(get(badges([play(at(2026, 11, 2, 9), 8)]), "marathon").earned).toBe(true);
  });
  it("explorer and loyal from servers", () => {
    const many = Array.from({ length: 10 }, (_, i) => play(at(2026, 11, 1, 12), 1, [[`s${i}.net`, 1]]));
    expect(get(badges(many), "explorer").earned).toBe(true);
    const one = [
      play(at(2026, 11, 3, 12), 11, [
        ["home.net", 10],
        ["other.net", 0.5],
      ]),
    ];
    const loyal = get(badges(one), "loyal");
    expect(loyal.earned).toBe(true);
    expect(loyal.params.host).toBe("home.net");
    expect(servers(one)[0]).toEqual({ host: "home.net", secs: 36000 });
  });
  it("chart by the hour a game started", () => {
    const h = dayHours([
      play(at(2026, 11, 1, 21), 3),
      play(at(2026, 11, 2, 21), 1),
      play(at(2026, 11, 2, 0), 2),
    ]);
    expect(h).toHaveLength(24);
    expect([h[0], h[21], h[22]]).toEqual([2 * 3600, 4 * 3600, 0]);
  });
  it("charts by weekday and month", () => {
    const w = weekdays([play(at(2026, 11, 14, 12), 1), play(at(2026, 11, 20, 12), 2)]); // Mon, Sun
    expect(w[0]).toBe(3600);
    expect(w[6]).toBe(7200);
    const m = months([play(at(2026, 11, 1, 12), 1), play(at(2025, 0, 1, 12), 5)], new Date(2026, 11, 19));
    expect(m).toHaveLength(12);
    expect(m[11]).toEqual([2026, 11, 3600]);
    expect(m.reduce((n, x) => n + x[2], 0)).toBe(3600);
  });
});

describe("records", () => {
  it("is empty without plays", () => {
    expect(records([])).toEqual({ longest: null, average: 0, streak: 0, hour: null });
  });
  it("finds the longest session, the average, the streak and the hour", () => {
    const r = records([
      { start: at(2026, 11, 1, 20), secs: 3600, servers: [] },
      { start: at(2026, 11, 2, 20), secs: 7200, servers: [] },
      { start: at(2026, 11, 3, 9), secs: 600, servers: [] },
      { start: at(2026, 11, 10, 20), secs: 1200, servers: [] },
      { start: at(2026, 11, 11, 20), secs: 0, servers: [] },
    ]);
    expect(r.longest).toEqual({ secs: 7200, start: at(2026, 11, 2, 20) });
    expect(r.average).toBe(3150);
    expect(r.streak).toBe(3);
    expect(r.hour).toBe(20);
  });
});
