// The theme being edited: a copy of the one in use (or a plain new one), shown on the whole launcher
// at once, and what can be done with it. Nothing is kept until `save`.
import { open as openDialog, save as saveDialog } from "@tauri-apps/plugin-dialog";
import { commands, errorMessage } from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { router } from "../../stores/router.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { themes } from "../../theme/engine.svelte";
import type { Theme } from "../../theme/schema";
import { encodeTheme } from "../../theme/shareCode";

const slug = (s: string) =>
  s
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "")
    .slice(0, 40) || "theme";

function uniqueId(name: string) {
  const stem = slug(name);
  let id = stem;
  for (let n = 2; themes.find(id); n++) id = `${stem}-${n}`;
  return id;
}

const copy = (theme: Theme) => structuredClone($state.snapshot(theme)) as Theme;
const cssOf = (id: string) => themes.user.find((u) => u.theme.id === id)?.css ?? "";

export class ThemeDraft {
  /** Made from scratch (Settings → New theme) instead of from the current one. */
  private readonly fresh: boolean;
  readonly base: Theme;
  /** Saving makes a new theme: a built-in one can't be changed. */
  readonly isNew: boolean;
  theme: Theme;
  css: string;

  constructor(fresh: boolean) {
    this.fresh = fresh;
    this.base = fresh ? (themes.find("amber") ?? themes.current) : themes.current;
    this.isNew = fresh || themes.isBuiltin(this.base.id);
    this.theme = $state(this.start());
    this.css = $state(fresh ? "" : cssOf(this.base.id));
  }

  private start(): Theme {
    const theme = copy(this.base);
    if (!this.isNew) return theme;
    theme.author = undefined;
    theme.name = this.fresh ? t("themeEditor.newName") : `${theme.name} ✦`;
    theme.id = uniqueId(this.fresh ? theme.name : `${this.base.name}-custom`);
    // A plain start: one background colour, no moving extras; everything is added here.
    if (this.fresh)
      Object.assign(theme.background, {
        type: "color",
        gradient: null,
        asset: null,
        dim: 0,
        blur: 0,
        ribbons: false,
        particles: "none",
      });
    return theme;
  }

  reset() {
    this.theme = this.start();
    this.css = this.fresh ? "" : cssOf(this.base.id);
  }

  private file() {
    const json = JSON.stringify({ $schema: "./theme.schema.json", ...$state.snapshot(this.theme) }, null, 2);
    return { id: this.theme.id, json, css: this.css };
  }

  async save() {
    try {
      await commands.saveUserTheme(this.file());
      await themes.loadUser();
      await app.saveSettings({ theme: this.theme.id, themeFollowSystem: false });
      themes.setPreview(null);
      toasts.success(t("themeEditor.savedAs", { name: this.theme.name }));
      router.go("settings");
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async exportFile() {
    const path = await saveDialog({
      defaultPath: `${this.theme.id}.json`,
      filters: [{ name: "Theme", extensions: ["json"] }],
    });
    if (path) await commands.exportTheme(this.file(), path).catch((e) => toasts.error(errorMessage(e)));
  }

  /** The theme as a short code for a chat (colours and fonts; no CSS, no background file). */
  async copyCode() {
    try {
      await navigator.clipboard.writeText(
        await encodeTheme($state.snapshot(this.theme) as unknown as Record<string, unknown>),
      );
      toasts.success(t("themeEditor.codeCopied"));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async remove() {
    const yes = await dialogs.confirm({
      title: t("themeEditor.deleteTheme"),
      text: this.theme.name,
      danger: true,
      confirmLabel: t("common.delete"),
    });
    if (!yes) return;
    await commands.deleteUserTheme(this.theme.id).catch((e) => toasts.error(errorMessage(e)));
    await themes.loadUser();
    await app.saveSettings({ theme: "amber" });
    themes.setPreview(null);
    router.go("settings");
  }

  async pickBackground() {
    const file = await openDialog({
      multiple: false,
      filters: [
        { name: "Image / video", extensions: ["png", "jpg", "jpeg", "webp", "gif", "avif", "mp4", "webm"] },
      ],
    });
    if (typeof file !== "string") return;
    try {
      const name = await commands.addThemeAsset(file);
      const bg = this.theme.background;
      bg.asset = name;
      bg.type = /\.(mp4|webm)$/i.test(name) ? "video" : "image";
      if (bg.dim < 0.2) bg.dim = 0.35;
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
}
