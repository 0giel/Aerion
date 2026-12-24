// What a new install starts with, from the launcher itself (`Settings::default()`), so each
// setting can be put back on its own. Loaded once, when Settings or the account menu opens.
import { commands, type Settings } from "../../api";
import { app } from "../../stores/app.svelte";
import { save } from "./save";
import { layout, type ChoiceKey } from "../../stores/layout.svelte";

let value = $state<Settings | null>(null);
let loading = false;

export function loadDefaults() {
  if (value || loading) return;
  loading = true;
  commands
    .defaultSettings()
    .then((d) => (value = d))
    .catch(() => {})
    .finally(() => (loading = false));
}

const same = (a: unknown, b: unknown) => JSON.stringify(a ?? null) === JSON.stringify(b ?? null);

/**
 * For a setting's row: whether it still has its default, and how to put the default back.
 * Spread into a `Switch` (`{...dflt("closeToTray")}`) or a `ResetButton`.
 */
export function dflt<K extends keyof Settings>(key: K): { isDefault: boolean; onreset: () => void } {
  const d = value;
  const cur = (app.settings as Settings | null)?.[key];
  return {
    isDefault: !d || same(cur, d[key]),
    onreset: () => {
      if (d) void save({ [key]: d[key] } as Partial<Settings>);
    },
  };
}

/** The same for a look or menu choice kept in `settings.layout` (see `CHOICES` in the layout store). */
export function dfltLayout(key: ChoiceKey): { isDefault: boolean; onreset: () => void } {
  const d = value?.layout[key];
  const cur = (app.settings as Settings | null)?.layout[key];
  return {
    isDefault: !value || same(cur, d),
    onreset: () => {
      if (d !== undefined) void layout.setChoice(key, d as never);
    },
  };
}
