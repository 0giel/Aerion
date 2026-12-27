<script lang="ts">
  // The Skins page: the chosen outfit or skin as a big poster and everything to choose from under it,
  // or beside it (Settings → Appearance). What is known and done is in skins/wardrobe.svelte.ts.
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import { onMount, untrack } from "svelte";
  import Icon from "../components/Icon.svelte";
  import MoreMenu, { type MenuItem } from "../components/MoreMenu.svelte";
  import SkinEditor from "../components/SkinEditor.svelte";
  import { DEFAULT_SKIN, savedSkinUrl, type OutfitCape, type SavedSkin, type SkinVariant } from "../api";
  import { t } from "../i18n/index.svelte";
  import { remPx } from "../rem";
  import { layout } from "../stores/layout.svelte";
  import { router } from "../stores/router.svelte";
  import { ui } from "../stores/ui.svelte";
  import CapePicker from "./skins/CapePicker.svelte";
  import OutfitList from "./skins/OutfitList.svelte";
  import OutfitModal, { type OutfitDraft } from "./skins/OutfitModal.svelte";
  import Poster from "./skins/Poster.svelte";
  import SkinList from "./skins/SkinList.svelte";
  import SkinModal from "./skins/SkinModal.svelte";
  import { isHash, Wardrobe, type Tab } from "./skins/wardrobe.svelte";

  const w = new Wardrobe();
  /** From so many on there is a search. */
  const MANY = 16;
  /** Under so many rem the list has no room beside the poster. */
  const BESIDE = 60;

  const tabs = $derived<[Tab, string, number][]>([
    ["outfits", t("skins.outfits"), w.outfits.length],
    ["skins", t("skins.title"), w.library.length],
    ["capes", t("skins.capesTab"), w.capeChoices.length],
  ]);
  /** What is on the poster: the outfit, or the skin and cape chosen on the other two tabs. */
  const outfit = $derived(w.tab === "outfits" ? w.outfit : undefined);
  const skin = $derived(outfit ? (w.skinOf(outfit) ?? null) : w.skin);
  const cape = $derived(outfit ? (outfit.cape ?? null) : w.cape);
  const skinUrl = $derived(skin ? savedSkinUrl(skin.id) : w.ownUrl);
  const slim = $derived((skin ? skin.variant : w.account?.skinVariant) === "slim");
  const worn = $derived(w.isWorn(skin, cape));
  const line = $derived(
    [outfit ? w.nameOf(skin) : "", cape ? t("skins.withCape", { name: cape.name }) : t("skins.noCape")]
      .filter(Boolean)
      .join(" · "),
  );

  let query = $state("");
  const searched = $derived(w.tab === "outfits" ? w.outfits : w.tab === "skins" ? w.library : []);
  const wanted = $derived(searched.length > MANY ? query.trim().toLowerCase() : "");
  const outfits = $derived(w.outfits.filter((o) => o.name.toLowerCase().includes(wanted)));
  const skins = $derived(w.library.filter((s) => w.nameOf(s).toLowerCase().includes(wanted)));

  let [width, height] = $state([0, 0]);
  const beside = $derived(layout.choice("skinsLayout") === "beside" && width >= BESIDE * remPx());

  /** So many capes fit in the poster's corner without covering the player. */
  const CORNER = 5;
  /** Under so many rem of height there is no room for them: they have their own tab. */
  const TALL = 28;
  /** With the skins come the capes: a few in the poster's corner, more in a row over the skins. */
  const pickCapes = $derived(
    w.tab !== "skins" || !w.capeChoices.length || height < TALL * remPx()
      ? ""
      : beside || w.capeChoices.length > CORNER
        ? "row"
        : "corner",
  );

  let draft = $state.raw<OutfitDraft | null>(null);
  let editing = $state.raw<SavedSkin | null>(null);
  let drawing = $state(false);
  let drawFrom = $state.raw<{ from: { id: string } | { url: string }; name: string; variant: SkinVariant }>({
    from: { url: DEFAULT_SKIN },
    name: "",
    variant: "classic",
  });

  onMount(() => {
    void w.load();
    // PNGs dropped on this page go to the library.
    ui.dropHandler = (paths) => {
      const pngs = paths.filter((p) => /\.png$/i.test(p));
      if (pngs.length) void add(pngs);
      return !!pngs.length;
    };
    return () => (ui.dropHandler = null);
  });
  // By id: reading the accounts anew makes new objects of the same ones.
  const accountId = $derived(w.account?.id);
  $effect(() => {
    void accountId;
    untrack(() => void w.loadCapes());
  });
  $effect(() => {
    void [w.library, w.ownUrl];
    untrack(() => void w.readLooks());
  });

  async function add(paths: string[]) {
    // One skin gets its name and arms right away.
    editing = (await w.addFiles(paths)) ?? null;
  }
  async function pick() {
    const picked = await openDialog({
      multiple: true,
      filters: [{ name: t("skins.pngFiles"), extensions: ["png"] }],
    });
    if (picked?.length) await add([picked].flat());
  }
  function draw(s: SavedSkin | null) {
    drawFrom = s
      ? { from: { id: s.id }, name: isHash(s.name) ? "" : s.name, variant: s.variant }
      : { from: { url: w.ownUrl }, name: w.account?.username ?? "", variant: slim ? "slim" : "classic" };
    drawing = true;
  }
  function drawNew() {
    drawFrom = { from: { url: DEFAULT_SKIN }, name: "", variant: "classic" };
    drawing = true;
  }
  /** An outfit needs a skin of the library: the account's own is saved to it first. */
  async function makeOutfit(from: SavedSkin | null, withCape: OutfitCape | null) {
    const base = from ?? (w.account?.skinUrl ? await w.saveOwn() : w.library[0]);
    // The one worn is known only by its address until the account's capes are read.
    if (base) draft = { id: null, name: "", skinId: base.id, cape: withCape?.id ? withCape : null };
  }
  const mayMake = $derived(!!w.library.length || !!w.account?.skinUrl);

  const more = $derived.by((): MenuItem[] => {
    const items: MenuItem[] = [];
    if (outfit) {
      items.push({ icon: "brush", text: t("skins.drawSkin"), run: () => draw(skin) });
      items.push({
        icon: "trash",
        text: t("skins.deleteOutfit"),
        run: () => w.removeOutfit(outfit),
        danger: true,
      });
      return items;
    }
    if (skin) items.push({ icon: "pencil", text: t("skins.edit"), run: () => (editing = skin) });
    else if (w.account?.skinUrl)
      items.push({ icon: "download", text: t("skins.saveCurrent"), run: () => w.saveOwn() });
    if (w.microsoft) items.push({ icon: "undo", text: t("skins.reset"), run: () => w.reset() });
    if (skin)
      items.push({ icon: "trash", text: t("skins.deleteSkin"), run: () => w.remove(skin), danger: true });
    return items;
  });
</script>

{#snippet capesHint()}
  <div class="none muted">
    <p>{t(!w.microsoft ? "skins.capesNeedMicrosoft" : w.capes ? "skins.noCapes" : "skins.capesUnknown")}</p>
    {#if w.microsoft && !w.capes}
      <button class="btn sm" disabled={!!w.busy} onclick={() => w.loadCapes()}
        ><Icon name="refresh" size={14} />{t("common.retry")}</button
      >
    {/if}
  </div>
{/snippet}

<div class="page enters">
  <header>
    <h1>{t("skins.title")}</h1>
    <div class="segmented" role="tablist">
      {#each tabs as [tab, name, n] (tab)}
        <button role="tab" aria-selected={w.tab === tab} onclick={() => (w.tab = tab)}
          >{name}{#if n}&nbsp;<span class="count">{n}</span>{/if}</button
        >
      {/each}
    </div>
    {#if searched.length > MANY}
      <label class="search">
        <Icon name="search" size={16} />
        <input
          class="input"
          bind:value={query}
          data-page-search
          placeholder={t("skins.search")}
          aria-label={t("skins.search")}
        />
      </label>
    {/if}
    <div class="end">
      <button class="btn" onclick={drawNew}><Icon name="brush" size={16} />{t("skins.draw")}</button>
      <button class="btn" onclick={pick} disabled={w.busy === "add"}
        ><Icon name="plus" size={16} />{t("skins.fromFile")}</button
      >
    </div>
  </header>

  {#if !w.account}
    <div class="alert">
      <Icon name="info" size={18} /><span class="small grow">{t("skins.noAccount")}</span>
      <button class="btn sm" onclick={() => router.go("accounts")}>{t("nav.accounts")}</button>
    </div>
  {:else if !w.microsoft}
    <div class="alert">
      <Icon name="info" size={18} /><span class="small">{t("skins.offlineHint")}</span>
    </div>
  {/if}

  <div
    class="room"
    class:beside
    class:both={pickCapes === "row"}
    bind:clientWidth={width}
    bind:clientHeight={height}
  >
    {#if !w.ready}
      <div class="skeleton"></div>
    {:else if w.tab === "outfits" && !outfit}
      <div class="empty card">
        <Icon name="layers" size={34} />
        <h2>{t("skins.noOutfits")}</h2>
        <p class="muted">{t("skins.noOutfitsText")}</p>
        <button class="btn primary" disabled={!mayMake} onclick={() => makeOutfit(w.skin, w.cape)}
          ><Icon name="plus" size={16} />{t("skins.newOutfit")}</button
        >
      </div>
    {:else}
      <Poster
        id={outfit?.id ?? skin?.id ?? "own"}
        name={outfit?.name ?? w.nameOf(skin)}
        {line}
        {skinUrl}
        {slim}
        capeUrl={cape?.url ?? null}
        tint={w.tint(skinUrl)}
        corner={pickCapes === "corner" ? corner : undefined}
      >
        <button
          class="btn primary xl"
          disabled={!w.microsoft || worn || !!w.busy}
          title={w.microsoft ? "" : t("skins.needsMicrosoft")}
          onclick={() => w.wear(skin, cape)}
          >{#if w.busy === "wear"}<span class="spinner"></span>{:else}<Icon name="check" size={18} />{/if}{t(
            worn && w.microsoft ? "skins.wornNow" : "skins.wear",
          )}</button
        >
        {#if outfit}
          <button class="btn beside" onclick={() => (draft = { ...outfit, cape })}
            ><Icon name="pencil" size={16} />{t("skins.changeOutfit")}</button
          >
        {:else}
          <button class="btn beside" disabled={!skin && !mayMake} onclick={() => makeOutfit(skin, cape)}
            ><Icon name="layers" size={16} />{t("skins.asOutfit")}</button
          >
          <button class="btn beside" onclick={() => draw(skin)}
            ><Icon name="brush" size={16} />{t("skinEditor.open")}</button
          >
        {/if}
        <MoreMenu items={more} />
      </Poster>
      <div class="list">
        {#if w.tab === "outfits"}
          <OutfitList wardrobe={w} list={outfits} onnew={() => makeOutfit(w.skin, w.cape)} />
        {:else if w.tab === "skins"}
          {#if pickCapes === "row"}{@render corner()}{/if}
          {#if wanted && !skins.length}<p class="none muted">{t("skins.noneFound")}</p>
          {:else}<SkinList wardrobe={w} list={skins} own={!w.worn && !wanted} />{/if}
        {:else if w.capeChoices.length}
          <CapePicker
            big
            capes={w.capeChoices}
            chosen={w.cape}
            worn={w.account?.capeUrl ?? null}
            onchoose={w.chooseCape}
          />
        {:else}{@render capesHint()}{/if}
      </div>
    {/if}
  </div>
</div>

{#snippet corner()}
  <CapePicker
    wide={pickCapes === "row"}
    capes={w.capeChoices}
    chosen={w.cape}
    worn={w.account?.capeUrl ?? null}
    onchoose={w.chooseCape}
  />
{/snippet}

{#if draft}<OutfitModal wardrobe={w} {draft} onclose={() => (draft = null)} />{/if}
{#if editing}<SkinModal wardrobe={w} skin={editing} onclose={() => (editing = null)} />{/if}
<SkinEditor
  bind:open={drawing}
  source={drawFrom.from}
  name={drawFrom.name}
  variant={drawFrom.variant}
  onsaved={async (id) => {
    await w.load();
    w.show(id);
  }}
/>

<style>
  /* The poster has use for all of a wide window. */
  .page {
    --page-w: 240rem;
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-4);
  }
  h1 {
    margin: 0;
  }
  .count {
    opacity: 0.7;
  }
  .search {
    position: relative;
    display: flex;
    flex: 0 1 20rem;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.8rem;
  }
  .search .input {
    padding-left: 2.4rem;
  }
  .end {
    display: flex;
    gap: var(--sp-2);
    margin-left: auto;
  }
  .room {
    display: grid;
    flex: 1;
    grid-template-rows: minmax(0, 1fr) fit-content(38%);
    gap: var(--sp-4);
    min-height: 0;
  }
  /* Capes and skins need more of the window than either alone. */
  .room.both {
    grid-template-rows: minmax(0, 1fr) fit-content(46%);
  }
  .room.beside {
    grid-template-rows: minmax(0, 1fr);
    grid-template-columns: minmax(0, 1.75fr) minmax(0, 1fr);
  }
  .list {
    display: grid;
    align-content: start;
    grid-template-rows: minmax(0, auto);
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
    overflow: hidden;
  }
  /* The outfits and a small library are the same cards. */
  .list :global(.cards) {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr));
    grid-auto-rows: clamp(6.5rem, 16vh, 11rem);
    gap: var(--sp-3);
    max-height: 100%;
    margin: 0;
    padding: 3px;
    list-style: none;
    overflow: auto;
    scrollbar-width: thin;
  }
  .list:has(> :global(:nth-child(2))) {
    grid-template-rows: auto minmax(0, auto);
  }
  .beside .list :global(.cards) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .skeleton,
  .empty {
    grid-row: 1 / -1;
    grid-column: 1 / -1;
  }
  .empty {
    display: grid;
    place-content: center;
    justify-items: center;
    gap: var(--sp-3);
    text-align: center;
  }
  .none {
    display: grid;
    justify-items: start;
    gap: var(--sp-2);
    padding: var(--sp-3);
  }
</style>
