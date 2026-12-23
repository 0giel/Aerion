// Names of Modrinth's categories in the launcher's language (Modrinth gives only English ids).
// English shows the id itself; CurseForge names and unknown ids show as they come.
import { i18n } from "./i18n/index.svelte";

const NAMES: Record<string, { pl: string; de: string }> = {
  adventure: { pl: "przygoda", de: "Abenteuer" },
  atmosphere: { pl: "atmosfera", de: "Atmosphäre" },
  audio: { pl: "dźwięk", de: "Audio" },
  blocks: { pl: "bloki", de: "Blöcke" },
  bloom: { pl: "poświata", de: "Bloom" },
  cartoon: { pl: "kreskówkowe", de: "Cartoon" },
  challenging: { pl: "wymagające", de: "herausfordernd" },
  "colored-lighting": { pl: "kolorowe światło", de: "farbiges Licht" },
  combat: { pl: "walka", de: "Kampf" },
  "core-shaders": { pl: "shadery rdzenia", de: "Core-Shader" },
  cursed: { pl: "dziwaczne", de: "verflucht" },
  decoration: { pl: "dekoracje", de: "Dekoration" },
  economy: { pl: "ekonomia", de: "Wirtschaft" },
  entities: { pl: "stworzenia", de: "Wesen" },
  environment: { pl: "otoczenie", de: "Umgebung" },
  equipment: { pl: "wyposażenie", de: "Ausrüstung" },
  fantasy: { pl: "fantasy", de: "Fantasy" },
  foliage: { pl: "roślinność", de: "Laub" },
  fonts: { pl: "czcionki", de: "Schriften" },
  food: { pl: "jedzenie", de: "Essen" },
  "game-mechanics": { pl: "mechanika gry", de: "Spielmechanik" },
  gui: { pl: "interfejs", de: "Oberfläche" },
  high: { pl: "wysokie", de: "hoch" },
  items: { pl: "przedmioty", de: "Gegenstände" },
  "kitchen-sink": { pl: "wszystko naraz", de: "alles drin" },
  library: { pl: "biblioteka", de: "Bibliothek" },
  lightweight: { pl: "lekkie", de: "leichtgewichtig" },
  locale: { pl: "język", de: "Sprache" },
  low: { pl: "niskie", de: "niedrig" },
  magic: { pl: "magia", de: "Magie" },
  management: { pl: "zarządzanie", de: "Verwaltung" },
  medium: { pl: "średnie", de: "mittel" },
  minigame: { pl: "minigry", de: "Minispiele" },
  mobs: { pl: "moby", de: "Mobs" },
  modded: { pl: "do modów", de: "für Mods" },
  models: { pl: "modele", de: "Modelle" },
  multiplayer: { pl: "gra wieloosobowa", de: "Mehrspieler" },
  optimization: { pl: "optymalizacja", de: "Optimierung" },
  "path-tracing": { pl: "śledzenie promieni", de: "Pathtracing" },
  pbr: { pl: "PBR", de: "PBR" },
  potato: { pl: "słaby komputer", de: "schwacher PC" },
  quests: { pl: "zadania", de: "Quests" },
  realistic: { pl: "realistyczne", de: "realistisch" },
  reflections: { pl: "odbicia", de: "Spiegelungen" },
  screenshot: { pl: "zrzuty ekranu", de: "Screenshots" },
  "semi-realistic": { pl: "półrealistyczne", de: "halbrealistisch" },
  shadows: { pl: "cienie", de: "Schatten" },
  simplistic: { pl: "proste", de: "schlicht" },
  social: { pl: "społeczność", de: "Soziales" },
  storage: { pl: "przechowywanie", de: "Lagerung" },
  technology: { pl: "technologia", de: "Technik" },
  themed: { pl: "tematyczne", de: "thematisch" },
  transportation: { pl: "transport", de: "Transport" },
  tweaks: { pl: "poprawki", de: "Anpassungen" },
  utility: { pl: "narzędzia", de: "Werkzeuge" },
  "vanilla-like": { pl: "jak vanilla", de: "wie Vanilla" },
  worldgen: { pl: "generowanie świata", de: "Weltgenerierung" },
};

/** A category's name to show: "game-mechanics" or "Game Mechanics" reads "Mechanika gry" in Polish. */
export function categoryName(idOrName: string): string {
  const key = idOrName.trim().toLowerCase().replace(/\s+/g, "-");
  const own = NAMES[key];
  const locale = i18n.locale;
  const name = own && (locale === "pl" || locale === "de") ? own[locale] : idOrName.replace(/-/g, " ");
  // Only the first letter large, as names are written in Polish and German ("Mechanika gry").
  return name.charAt(0).toUpperCase() + name.slice(1);
}
