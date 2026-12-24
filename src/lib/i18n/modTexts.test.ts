import { describe, expect, it } from "vitest";
// The Aerion mod's texts: English and Polish in Lang.java, German in de_de.json. A text missing in
// German would silently show in English, so these tests fail instead.
import langJava from "../../../mod/common/src/main/java/pl/aerion/mod/Lang.java?raw";
import deJson from "../../../mod/common/src/main/resources/assets/aerion/lang/de_de.json?raw";

/** Every `Map.entry("key", new String[] {"English", "Polish"})` in Lang.java. */
function javaTexts(): Map<string, string[]> {
  const out = new Map<string, string[]>();
  const entry = /Map\.entry\("([^"]+)",\s*new String\[\]\s*\{\s*((?:"(?:[^"\\]|\\.)*"\s*,?\s*)+)\}\)/g;
  for (const m of langJava.matchAll(entry)) {
    const values = [...m[2].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((v) => v[1]);
    expect(out.has(m[1]), `"${m[1]}" appears twice in Lang.java`).toBe(false);
    out.set(m[1], values);
  }
  return out;
}

// The command keys also take {gracz} for {player} (CommandKeys), so the Polish help may say it.
const ALIASES: Record<string, string> = { gracz: "player" };
const placeholders = (s: string) => [...s.matchAll(/\{(\w+)\}/g)].map((m) => ALIASES[m[1]] ?? m[1]).sort();

describe("mod texts", () => {
  const java = javaTexts();
  const de = JSON.parse(deJson) as Record<string, string>;

  it("reads Lang.java", () => {
    expect(java.size).toBeGreaterThan(1000);
    // Each entry read: none written in a way this reader skips.
    expect(java.size).toBe(langJava.match(/Map\.entry\("/g)?.length);
  });

  it("has English and Polish for every text", () => {
    const bad = [...java].filter(([, v]) => v.length !== 2 || !v[0] || !v[1]).map(([k]) => k);
    expect(bad).toEqual([]);
  });

  it("has German for every text", () => {
    expect([...java.keys()].filter((k) => !(k in de))).toEqual([]);
  });

  it("has no German text the mod no longer uses", () => {
    expect(Object.keys(de).filter((k) => !java.has(k))).toEqual([]);
  });

  it("keeps the same {placeholders} in every language", () => {
    const bad: string[] = [];
    for (const [k, [en, pl]] of java) {
      const want = placeholders(en).join(",");
      if (placeholders(pl).join(",") !== want) bad.push(`${k} (pl)`);
      if (k in de && placeholders(de[k]).join(",") !== want) bad.push(`${k} (de)`);
    }
    expect(bad).toEqual([]);
  });
});
