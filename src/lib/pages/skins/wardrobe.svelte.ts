// The Skins page's data and what can be done with it: the library, the outfits, the account's
// capes, what is chosen and what is worn. The page and its parts only show it.
import {
  commands,
  DEFAULT_SKIN,
  errorMessage,
  savedSkinUrl,
  type Cape,
  type Outfit,
  type OutfitCape,
  type OutfitChoice,
  type SavedSkin,
  type SkinVariant,
} from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { dialogs } from "../../stores/dialogs.svelte";
import { toasts } from "../../stores/toasts.svelte";
import { PLAIN, readLook, type Look, type Tint } from "./look";

export type Tab = "outfits" | "skins" | "capes";
/** Downloaded skins are often named by their hash ("80c33094872dc9ad.png"): no use as a name. */
export const isHash = (name: string) => /^[0-9a-f]{12,}$/i.test(name.trim());
const stem = (path: string) => (path.split(/[\\/]/).pop() ?? "").replace(/\.png$/i, "").slice(0, 64);
/** Mojang gives the same texture with http and https. */
const texture = (url: string | null | undefined) => url?.split("/").pop() ?? "";
export const sameTexture = (a: string | null | undefined, b: string | null | undefined) =>
  texture(a) === texture(b);

export class Wardrobe {
  library = $state.raw<SavedSkin[]>([]);
  outfits = $state.raw<Outfit[]>([]);
  /** The account's capes; null: not known (no Microsoft account, or they couldn't be read). */
  capes = $state.raw<Cape[] | null>(null);
  /** The library and the outfits were read. */
  ready = $state(false);
  busy = $state<string | null>(null);
  private looks = $state.raw<Record<string, Look>>({});

  tab = $state<Tab>("skins");
  private outfitId = $state<string>();
  /** The skin chosen on Skins and Capes: null is the account's own, undefined what is worn. */
  private pickedSkin = $state<string | null>();
  /** The cape chosen there: null is none, undefined what is worn. */
  private pickedCape = $state.raw<OutfitCape | null>();

  readonly account = $derived(app.selectedAccount);
  readonly microsoft = $derived(this.account?.kind === "microsoft");
  readonly ownUrl = $derived(this.account?.skinUrl ?? DEFAULT_SKIN);

  /** The library's skin that the account wears. */
  readonly worn = $derived.by(() => {
    const own = this.account?.skinUrl ? this.looks[this.account.skinUrl]?.key : undefined;
    const slim = this.account?.skinVariant === "slim";
    return own
      ? this.library.find(
          (s) => this.looks[savedSkinUrl(s.id)]?.key === own && (s.variant === "slim") === slim,
        )
      : undefined;
  });
  readonly wornCape = $derived.by((): OutfitCape | null => {
    const url = this.account?.capeUrl;
    if (!url) return null;
    return this.capeChoices.find((c) => sameTexture(c.url, url)) ?? { id: "", url, name: t("skins.capes") };
  });
  readonly capeChoices = $derived(
    (this.capes ?? []).map((c): OutfitCape => ({ id: c.id, url: c.url, name: c.alias ?? "—" })),
  );

  readonly outfit = $derived(this.outfits.find((o) => o.id === this.outfitId) ?? this.outfits[0]);
  /** The chosen skin of the library; null: the account's own, which isn't in it. */
  readonly skin = $derived.by((): SavedSkin | null => {
    if (this.pickedSkin === null) return null;
    return this.library.find((s) => s.id === this.pickedSkin) ?? this.worn ?? null;
  });
  readonly cape = $derived(this.pickedCape === undefined ? this.wornCape : this.pickedCape);

  chooseOutfit = (id: string) => (this.outfitId = id);
  chooseSkin = (id: string | null) => (this.pickedSkin = id);
  chooseCape = (cape: OutfitCape | null) => (this.pickedCape = cape);

  skinOf(o: Outfit): SavedSkin | undefined {
    return this.library.find((s) => s.id === o.skinId);
  }
  /** Whether the account wears just this (null: its own skin). */
  isWorn(skin: SavedSkin | null, cape: OutfitCape | null): boolean {
    return (skin === null || skin.id === this.worn?.id) && sameTexture(cape?.url, this.account?.capeUrl);
  }
  nameOf(s: SavedSkin | null | undefined): string {
    if (!s) return t("skins.currentSkin");
    return s.name.trim() && !isHash(s.name) ? s.name : t("skins.unnamed");
  }
  tint(url: string): Tint {
    return this.looks[url]?.tint ?? PLAIN;
  }

  async load() {
    [this.library, this.outfits] = await Promise.all([
      commands.listSkins().catch(() => []),
      commands.listOutfits().catch(() => []),
    ]);
    if (!this.ready && this.outfits.length) this.tab = "outfits";
    this.ready = true;
  }
  /** Reads the pictures of the skins shown; again when the library or the account changes. */
  async readLooks() {
    const urls = [this.ownUrl, ...this.library.map((s) => savedSkinUrl(s.id))];
    const read = await Promise.all(urls.map(async (url) => [url, await readLook(url)] as const));
    const found = read.filter((r): r is [string, Look] => !!r[1]);
    this.looks = { ...this.looks, ...Object.fromEntries(found) };
  }
  /** Capes belong to the account: they are read anew when it changes. */
  async loadCapes() {
    this.capes = null;
    this.pickedCape = undefined;
    this.pickedSkin = undefined;
    const id = this.account?.id;
    if (!id || !this.microsoft) return;
    const capes = await this.run("capes", () => commands.accountCapes(id));
    // Another account may have been chosen meanwhile.
    if (this.account?.id !== id) return;
    this.capes = capes ?? null;
    await app.refreshAccounts();
  }

  private async run<T>(what: string, fn: () => Promise<T>, success?: string): Promise<T | undefined> {
    this.busy = what;
    try {
      const out = await fn();
      if (success) toasts.success(success);
      return out;
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      this.busy = null;
    }
  }

  /** Puts on a skin (null: the one worn stays) and a cape, whichever of them isn't worn yet. */
  async wear(skin: SavedSkin | null, cape: OutfitCape | null) {
    const acc = this.account;
    if (!acc || !this.microsoft || this.busy) return;
    const newSkin = skin && skin.id !== this.worn?.id ? skin : null;
    const newCape = !sameTexture(cape?.url, acc.capeUrl);
    /** An outfit made with another account's cape. */
    const lacking = newCape && cape && this.capes && !this.capes.some((c) => c.id === cape.id);
    await this.run("wear", async () => {
      if (newSkin) await commands.applySkin(acc.id, newSkin.id);
      if (newCape && !lacking) await commands.setCape(acc.id, cape?.id ?? null);
      if (lacking) toasts.info(t("skins.capeLacking", { name: cape.name }));
      else toasts.success(t(newSkin ? "skins.applied" : "skins.capeChanged"));
    });
    // Also when only the cape failed: the skin is on by then.
    await app.refreshAccounts();
    if (this.account?.id !== acc.id) return;
    this.pickedSkin = undefined;
    this.pickedCape = undefined;
  }

  /** Adds files to the library; the only one of them is returned, to be named. */
  async addFiles(paths: string[]): Promise<SavedSkin | undefined> {
    let last: SavedSkin | undefined;
    for (const path of paths) {
      const name = isHash(stem(path)) ? "" : stem(path);
      last = (await this.run("add", () => commands.addSkin(path, name || "Skin", "classic"))) ?? last;
    }
    await this.load();
    if (last) this.show(last.id);
    return paths.length === 1 ? last : undefined;
  }
  /** Goes to a skin that was just added or drawn. */
  show(id: string) {
    this.tab = "skins";
    this.pickedSkin = id;
  }
  async change(s: SavedSkin, name: string, variant: SkinVariant): Promise<boolean> {
    const done = await this.run("edit", () => commands.updateSkin(s.id, name.trim() || s.name, variant));
    if (done) await this.load();
    return !!done;
  }
  async remove(s: SavedSkin) {
    const used = this.outfits.filter((o) => o.skinId === s.id).map((o) => o.name);
    const sure = await dialogs.confirm({
      title: t("skins.deleteTitle", { name: this.nameOf(s) }),
      text: used.length ? t("skins.deleteOutfits", { names: used.join(", ") }) : undefined,
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!sure) return;
    await this.run("delete", () => commands.deleteSkin(s.id));
    await this.load();
  }
  /** Copies the account's own skin to the library. */
  async saveOwn(): Promise<SavedSkin | undefined> {
    const acc = this.account;
    if (!acc?.skinUrl) return;
    const name = await dialogs.prompt({ title: t("skins.saveCurrentTitle"), value: acc.username });
    if (!name) return;
    const saved = await this.run("own", () => commands.saveAccountSkin(acc.id, name), t("skins.saved"));
    await this.load();
    if (saved) this.pickedSkin = saved.id;
    return saved;
  }
  async reset() {
    const acc = this.account;
    if (!acc) return;
    if (!(await dialogs.confirm({ title: t("skins.resetTitle"), text: t("skins.resetText") }))) return;
    await this.run("reset", () => commands.resetSkin(acc.id), t("skins.applied"));
    await app.refreshAccounts();
    this.pickedSkin = undefined;
  }

  async saveOutfit(id: string | null, choice: OutfitChoice): Promise<boolean> {
    const saved = await this.run("outfit", () => commands.saveOutfit(id, choice));
    if (!saved) return false;
    await this.load();
    this.outfitId = saved.id;
    this.tab = "outfits";
    return true;
  }
  async removeOutfit(o: Outfit) {
    const sure = await dialogs.confirm({
      title: t("skins.deleteOutfitTitle", { name: o.name }),
      text: t("skins.deleteOutfitText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!sure) return;
    await this.run("outfit", () => commands.deleteOutfit(o.id));
    await this.load();
  }
}
