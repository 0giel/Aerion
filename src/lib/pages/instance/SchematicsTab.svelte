<script lang="ts">
  // Litematica schematics in `<game>/schematics`: list, add from a file (or drop), show, delete.
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Icon from "../../components/Icon.svelte";
  import Notice from "./Notice.svelte";
  import RowCard from "./RowCard.svelte";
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

<div class="tab-top">
  <input
    class="input tab-find"
    bind:value={filter}
    disabled={!items?.length}
    data-page-search
    placeholder={t("instance.schematics.search")}
    aria-label={t("instance.schematics.search")}
  />
  {#if items?.length}<span class="small muted">{t("instance.schematics.count", { n: items.length })}</span
    >{/if}
  <div class="tab-acts">
    <button class="btn" onclick={pick}><Icon name="upload" size={16} />{t("instance.schematics.add")}</button>
    <button class="btn" onclick={() => commands.openFolder({ kind: "schematics", id: instance.id })}
      ><Icon name="folder" size={16} />{t("common.openFolder")}</button
    >
  </div>
</div>

<div class="tab-scroll">
  {#if hasLitematica === false}
    <Notice
      icon="info"
      title="Litematica"
      text={t("instance.schematics.needMod")}
      action={t("instance.schematics.findMod")}
      actionIcon="search"
      onaction={() => router.go("mods", { instance: instance.id, kind: "mod", q: "Litematica" })}
    />
  {/if}

  {#if items === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !items.length}
    <div class="empty card">
      <Icon name="grid" size={34} />
      <p>{t("instance.schematics.empty")}</p>
    </div>
  {:else}
    <ul class="row-grid">
      {#each shown as s (s.path)}
        <RowCard>
          {#snippet picture()}<span><Icon name="grid" size={24} /></span>{/snippet}
          {#snippet title()}
            <strong class="truncate" title={s.path}>{name(s)}</strong>
            <span class="badge">.{ext(s)}</span>
          {/snippet}
          {#snippet line()}<span class="truncate">{meta(s)}</span>{/snippet}
          {#snippet end()}
            <div class="row gap-2">
              <button
                class="icon-btn"
                title={t("instance.schematics.reveal")}
                aria-label={`${name(s)}: ${t("instance.schematics.reveal")}`}
                onclick={() => reveal(s)}><Icon name="folder" size={17} /></button
              >
              <button
                class="icon-btn"
                title={t("common.delete")}
                aria-label={`${name(s)}: ${t("common.delete")}`}
                onclick={() => remove(s)}><Icon name="trash" size={17} /></button
              >
            </div>
          {/snippet}
        </RowCard>
      {/each}
    </ul>
    {#if !shown.length}<p class="muted">{t("instance.schematics.noMatch")}</p>{/if}
    <p class="small muted">{t("instance.schematics.howTo")}</p>
  {/if}
</div>
