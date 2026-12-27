// The sections of Settings, in the order of the list. To add one: a line here, its name in the
// texts (`settings.sections`) its component in Settings.svelte and what the list says
// about it (`now` in SectionList.svelte).
export const SECTIONS = [
  ["general", "settings"],
  ["appearance", "palette"],
  ["performance", "cpu"],
  ["updates", "refresh"],
  ["java", "coffee"],
  ["game", "play"],
  ["ingame", "sliders"],
  ["mods", "package"],
  ["data", "database"],
  ["advanced", "wrench"],
  ["about", "info"],
] as const;
export type SectionId = (typeof SECTIONS)[number][0];

export const isSection = (id: string | undefined): id is SectionId => SECTIONS.some(([s]) => s === id);
