// Where the Aerion mod runs, asked in one place. The backend knows the versions
// (`aerion_mod/versions.rs`); nothing here or in the texts names them.
import { app } from "./stores/app.svelte";
import { i18n } from "./i18n/index.svelte";
import type { Instance } from "./api";

export const modVersions = () => app.info?.aerionModVersions ?? [];

export const modRunsOn = (loader: string, gameVersion: string) =>
  loader === "fabric" && modVersions().includes(gameVersion);

/** The mod is on and running in this instance, and wouldn't after a move to `target`. */
export const losesMod = (instance: Instance, target: string) =>
  instance.aerionMod &&
  modRunsOn(instance.loader, instance.gameVersion) &&
  !modRunsOn(instance.loader, target);

/** "26.4.1, 26.4, 26.3 and 1.21.11", for texts. */
export const modVersionsText = () =>
  new Intl.ListFormat(i18n.locale, { type: "conjunction" }).format(modVersions());
