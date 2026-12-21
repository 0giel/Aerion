<script lang="ts">
  // Litematica schematics in `<game>/schematics`: list, add from a file (or drop), show, delete.
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Icon from "../../components/Icon.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import type { Schematic } from "../../bindings";
  import { formatBytes, formatRelative, t } from "../../i18n/index.svelte";

  const EXTENSIONS = ["litematic", "schem", "schematic", "nbt"];
  const isSchematic = (p: string) => new RegExp(`\\.(${EXTENSIONS.join("|")})$`, "i").test(p);

  let { instance }: { instance: Instance } = $props();
  let items = $state.raw<Schematic[] | null>(null);
  // Unknown until the mod list loads: no hint flashes in the meantime.
  let hasLitematica = $state<boolean | null>(null);
  let filter = $state("");

  async function load() {
    items = await commands.listSchematics(instance.id).catch(() => []);
  }
  $effect(() => {
    void instance.id;
    void load();
    hasLitematica = null;
    commands
      .listContent(instance.id)
      .then((list) => {
        hasLitematica = list.some(
          (e) => e.kind === "mod" && e.enabled && /litematica/i.test(`${e.fileName} ${e.title}`),
        );
      })
      .catch(() => (hasLitematica = null));
  });

  const name = (s: Schematic) =>
    s.path
      .split("/")
      .pop()!
      .replace(/\.[^.]+$/, "");
  const folder = (s: Schematic) => s.path.split("/").slice(0, -1).join("/");
  const meta = (s: Schematic) =>
    [folder(s), formatRelative(s.modified), formatBytes(s.sizeBytes)].filter(Boolean).join(" · ");
  const ext = (s: Schematic) => s.path.split(".").pop()!.toLowerCase();
  const shown = $derived.by(() => {
    const q = filter.trim().toLowerCase();
    return q ? (items ?? []).filter((s) => s.path.toLowerCase().includes(q)) : (items ?? []);
  });

  async function add(paths: string[]) {
    try {
      const n = await commands.addSchematics(instance.id, paths);
      if (n) toasts.success(t("instance.schematics.added", { n }));
      else toasts.info(t("instance.schematics.noneAdded"));
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function pick() {
    const files = await openDialog({
      multiple: true,
      filters: [{ name: t("instance.tabSchematics"), extensions: EXTENSIONS }],
    });
    if (files) await add(Array.isArray(files) ? files : [files]);
  }

  // Files dropped on the window while this tab is open land here.
  $effect(() => {
    ui.dropHandler = (paths) => {
      const files = paths.filter(isSchematic);
      if (!files.length) return false;
      void add(files);
      return true;
    };
    return () => (ui.dropHandler = null);
  });

  async function remove(s: Schematic) {
    const ok = await dialogs.confirm({
      title: t("instance.schematics.deleteTitle"),
      text: s.path,
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (!ok) return;
    try {
      await commands.deleteSchematic(instance.id, s.path);
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async function reveal(s: Schematic) {
    await commands.revealSchematic(instance.id, s.path).catch((e) => toasts.error(errorMessage(e)));
  }
</script>

<div class="col gap-3">
  <div class="row wrap">
    {#if items?.length}
      <input
        class="input filter"
        bind:value={filter}
        data-page-search
        placeholder={t("instance.schematics.search")}
        aria-label={t("instance.schematics.search")}
      />
    {/if}
    <span class="hint grow">{items?.length ? t("instance.schematics.count", { n: items.length }) : ""}</span>
    <button class="btn sm" onclick={pick}
      ><Icon name="upload" size={15} />{t("instance.schematics.add")}</button
    >
    <button class="btn sm ghost" onclick={() => commands.openFolder({ kind: "schematics", id: instance.id })}
      ><Icon name="folder" size={14} />{t("common.openFolder")}</button
    >
  </div>

  {#if hasLitematica === false}
    <div class="need row gap-2">
      <Icon name="info" size={18} />
      <span class="small grow">{t("instance.schematics.needMod")}</span>
      <button
        class="btn sm primary"
        onclick={() => router.go("mods", { instance: instance.id, kind: "mod", q: "Litematica" })}
        >{t("instance.schematics.findMod")}</button
      >
    </div>
  {/if}

  {#if items === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !items.length}
    <div class="empty card">
      <Icon name="grid" size={32} />
      <p class="muted">{t("instance.schematics.empty")}</p>
    </div>
  {:else}
    <ul class="list card">
      {#each shown as s (s.path)}
        <li class="row gap-2">
          <span class="ficon"><Icon name="grid" size={18} /></span>
          <div class="col grow" style="min-width:0">
            <strong class="truncate" title={s.path}>{name(s)}</strong>
            <span class="tiny faint truncate">{meta(s)}</span>
          </div>
          <span class="badge">.{ext(s)}</span>
          <button
            class="icon-btn sm"
            title={t("instance.schematics.reveal")}
            aria-label={t("instance.schematics.reveal")}
            onclick={() => reveal(s)}><Icon name="folder" size={16} /></button
          >
          <button
            class="icon-btn sm"
            title={t("common.delete")}
            aria-label={t("common.delete")}
            onclick={() => remove(s)}><Icon name="trash" size={16} /></button
          >
        </li>
      {:else}
        <li class="muted small">{t("instance.schematics.noMatch")}</li>
      {/each}
    </ul>
    <span class="hint">{t("instance.schematics.howTo")}</span>
  {/if}
</div>

<style>
  .filter {
    width: min(18rem, 100%);
  }
  .list {
    list-style: none;
    margin: 0;
    padding: var(--sp-1) 0;
    display: grid;
  }
  .list li {
    padding: 0.45rem var(--sp-3);
  }
  .list li + li {
    border-top: 1px solid var(--c-border);
  }
  .ficon {
    width: 32px;
    height: 32px;
    flex: none;
    border-radius: var(--r-sm);
    display: grid;
    place-items: center;
    background: var(--c-surface-2);
    color: var(--c-text-faint);
  }
  .need {
    padding: 0.55rem 0.8rem;
    border-radius: var(--r-md);
    border: 1px dashed var(--c-border);
    color: var(--c-text-muted);
  }
  .empty {
    display: grid;
    justify-items: center;
    gap: var(--sp-2);
    padding: var(--sp-5);
    color: var(--c-text-faint);
  }
</style>
