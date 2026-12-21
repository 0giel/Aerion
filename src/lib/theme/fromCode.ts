// A theme someone shared as a code, added to the player's themes: pasted in Settings or in the
// game's menu (which sends the code here, see App.svelte).
import { commands } from "../api";
import { app } from "../stores/app.svelte";
import { themes } from "./engine.svelte";
import type { Theme } from "./schema";
import { decodeTheme, freeThemeId, shareable } from "./shareCode";

export interface CodeTheme {
  theme: Record<string, unknown>;
  name: string;
  /** A theme the player already has with the same look (the code's id and name aside). */
  same: Theme | undefined;
}

/** What may differ between two copies of one look: nothing but the id and the name. */
function look(t: Record<string, unknown>): string {
  const { id: _id, name: _name, ...rest } = shareable(t);
  return JSON.stringify(rest);
}

/** The theme in a code; throws `not-a-theme-code`, `too-long` or `damaged` (see shareCode). */
export async function readThemeCode(code: string): Promise<CodeTheme> {
  const theme = await decodeTheme(code);
  const name = typeof theme.name === "string" && theme.name.trim() ? theme.name.trim().slice(0, 60) : "Theme";
  const key = look(theme);
  const same = themes.all.find((t) => look(t as unknown as Record<string, unknown>) === key);
  return { theme, name, same };
}

/** Adds the theme (or takes the same one the player has) and switches to it; returns its name. */
export async function addCodeTheme(c: CodeTheme): Promise<string> {
  if (c.same) {
    await app.saveSettings({ theme: c.same.id, themeFollowSystem: false });
    return c.same.name;
  }
  const id = freeThemeId(c.name, (i) => !!themes.find(i));
  await commands.saveUserTheme({
    id,
    json: JSON.stringify({ ...c.theme, id, name: c.name }, null, 2),
    css: null,
  });
  await themes.loadUser();
  await app.saveSettings({ theme: id, themeFollowSystem: false });
  return c.name;
}

/** The i18n key for a code that can't be read, or null for other errors. */
export function themeCodeErrorKey(e: unknown): string | null {
  const key = e instanceof Error ? e.message : "";
  return key === "not-a-theme-code" || key === "too-long" || key === "damaged"
    ? `settings.themeCodeErrors.${key}`
    : null;
}
