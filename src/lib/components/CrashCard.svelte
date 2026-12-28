<script lang="ts">
  // The game crashed: what is to blame, in plain words, and the button most likely to help. Under it
  // the rest: undoing the last mod update, looking for the broken mod, the report and sharing it.
  import Icon from "./Icon.svelte";
  import { commands, type CrashInfo } from "../api";
  import { t } from "../i18n/index.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { app } from "../stores/app.svelte";
  import { dialogs } from "../stores/dialogs.svelte";
  import { errorMessage } from "../api";
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { bisect } from "../stores/bisect.svelte";
  import { router } from "../stores/router.svelte";
  import { formatDecimal, formatRelative } from "../i18n/index.svelte";

  let { crash, instanceId, ondetails }: { crash: CrashInfo; instanceId?: string; ondetails?: () => void } =
    $props();

  let busy = $state(false);
  /** The last mod update, if it can still be undone: a crash right after it is likely its doing. */
  let lastUpdate = $state<number | null>(null);
  $effect(() => {
    if (!instanceId) return;
    void bisect.load(instanceId);
    commands
      .listContentBackups(instanceId)
      .then((b) => (lastUpdate = b[0] ? Number(b[0].created) : null))
      .catch(() => (lastUpdate = null));
  });
  const searching = $derived(!!instanceId && !!bisect.views[instanceId]);

  async function findCulprit() {
    if (!instanceId) return;
    if (await bisect.start(instanceId)) router.go("instance", { id: instanceId, tab: "content" });
  }

  async function undoUpdate() {
    if (!instanceId) return;
    busy = true;
    try {
      if (await commands.undoContentUpdate(instanceId)) {
        toasts.success(t("instance.content.undone"));
        lastUpdate = null;
        bisect.changed++;
      }
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
  let open = $state(false);
  let shared = $state<string | null>(null);
  const culprit = $derived(crash.modName ?? crash.modFile ?? "");

  /** Switch the suspected mod off (renamed to `.disabled`, re-enabled from the Content tab). */
  async function disableAndRelaunch() {
    if (!instanceId || !crash.modFile) return;
    busy = true;
    try {
      await commands.setContentEnabled(instanceId, "mod", crash.modFile, false);
      toasts.success(t("crash.disabled", { name: culprit }));
      await app.launch(instanceId);
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }

  /** More memory for the game, and back into it. */
  async function moreMemoryAndRelaunch() {
    const inst = app.instances.find((i) => i.id === instanceId);
    if (!inst) return;
    busy = true;
    try {
      await commands.updateInstance({ ...inst, maxMemoryMb: moreMemory });
      await app.refreshInstances();
      await app.launch(inst.id);
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }

  /** Publishing a log is outward-facing: always ask first. */
  async function share() {
    if (!instanceId) return;
    const ok = await dialogs.confirm({
      title: t("crash.shareTitle"),
      text: t("crash.shareText"),
      confirmLabel: t("crash.shareConfirm"),
    });
    if (!ok) return;
    busy = true;
    try {
      shared = await commands.shareGameLog(instanceId, crash.reportPath);
      await copy();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }

  async function copy() {
    if (!shared) return;
    try {
      await navigator.clipboard.writeText(shared);
      toasts.success(t("crash.linkCopied"));
    } catch {
      // Clipboard refused (no focus): the link stays visible to copy by hand.
    }
  }

  const running = $derived(!!instanceId && !!app.running[instanceId]);
  const canFind = $derived(!!instanceId && !searching);
  const moreMemory = $derived(crash.kind === "outOfMemory" ? Number(crash.params.suggested) || 0 : 0);
  /** Looking for the broken mod is the best that can be done when a mod is likely, but not known. */
  const MODS = ["generic", "mixin", "modConflict", "modCrash"];
  const findFirst = $derived(canFind && !crash.modFile && MODS.includes(crash.kind));
  const params = $derived({
    ...crash.params,
    option: crash.params.option ? ` (${crash.params.option})` : "",
    // Only this one names the mod inside its sentence.
    mod: !crash.params.mod || crash.kind === "modCrash" ? (crash.params.mod ?? "") : ` (${crash.params.mod})`,
  });
  const text = $derived(t(`crash.kinds.${crash.kind}`, params));

  async function openReport() {
    if (!crash.reportPath) return;
    await commands
      .openFolder({ kind: "path", path: crash.reportPath })
      .catch((e) => toasts.error(String(e?.message ?? e)));
  }
</script>

<section class="crash" role="alert">
  <span class="bug"><Icon name="bug" size={30} /></span>
  <div class="what">
    <h2>{culprit ? t("crash.titleMod", { name: culprit }) : t("crash.title")}</h2>
    <p>{text}</p>
  </div>
  {#if instanceId}
    <div class="help">
      {#if lastUpdate && !searching}
        <button class="btn" disabled={busy || running} onclick={undoUpdate}
          ><Icon name="undo" size={16} />{t("crash.undoUpdate", { when: formatRelative(lastUpdate) })}</button
        >
      {/if}
      {#if crash.modFile}
        <button
          class="btn primary"
          title={crash.modFile}
          disabled={busy || running}
          onclick={disableAndRelaunch}><Icon name="power" size={16} />{t("crash.disableAndRelaunch")}</button
        >
      {:else if moreMemory}
        <button class="btn primary" disabled={busy || running} onclick={moreMemoryAndRelaunch}
          ><Icon name="power" size={16} />{t("crash.moreMemory", {
            size: formatDecimal(moreMemory / 1024, 0),
          })}</button
        >
      {:else if findFirst}
        <button class="btn primary" disabled={busy || running} onclick={findCulprit}
          ><Icon name="search" size={16} />{t("bisect.start")}</button
        >
      {/if}
    </div>
  {/if}

  <div class="more">
    {#if crash.excerpt || crash.description}
      <button class="btn sm ghost" aria-expanded={open} onclick={() => (open = !open)}
        ><Icon name={open ? "chevronUp" : "chevronDown"} size={15} />{t("common.details")}</button
      >
    {/if}
    {#if canFind && !findFirst}
      <button class="btn sm ghost" disabled={busy || running} onclick={findCulprit}
        ><Icon name="search" size={15} />{t("bisect.start")}</button
      >
    {/if}
    {#if crash.reportPath}
      <button class="btn sm ghost" onclick={openReport}
        ><Icon name="folder" size={15} />{t("console.openReport")}</button
      >
    {/if}
    {#if instanceId && !shared}
      <button class="btn sm ghost" disabled={busy} onclick={share}
        ><Icon name="link" size={15} />{t("crash.share")}</button
      >
    {/if}
    {#if ondetails}
      <button class="btn sm ghost" onclick={ondetails}
        ><Icon name="terminal" size={15} />{t("crash.viewLogs")}</button
      >
    {/if}
    {#if shared}
      <code class="selectable">{shared}</code>
      <button class="btn sm ghost" onclick={copy}><Icon name="copy" size={14} />{t("common.copy")}</button>
      <button class="btn sm ghost" onclick={() => shared && openUrl(shared)}
        ><Icon name="external" size={14} />{t("crash.openLink")}</button
      >
    {/if}
    {#if crash.exitCode !== null}<span class="code">{t("crash.exitCode", { code: crash.exitCode })}</span
      >{/if}
  </div>

  {#if open}
    <div class="details opens">
      {#if crash.description}<p>„{crash.description}”</p>{/if}
      {#if crash.excerpt}<pre class="mono selectable">{crash.excerpt}</pre>{/if}
    </div>
  {/if}
</section>

<style>
  .crash {
    display: grid;
    flex: none;
    grid-template-columns: auto minmax(0, 1fr) auto;
    align-items: center;
    gap: var(--sp-2) var(--sp-4);
    padding: var(--sp-4) var(--sp-5) var(--sp-3);
    border-radius: var(--r-lg);
    background: linear-gradient(
      90deg,
      color-mix(in srgb, var(--c-danger) 26%, var(--c-surface)),
      color-mix(in srgb, var(--c-danger) 8%, var(--c-surface))
    );
    box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--c-danger) 50%, transparent);
  }
  .bug {
    color: var(--c-danger);
  }
  h2 {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.55rem;
    font-weight: 800;
    letter-spacing: -0.03em;
    line-height: 1.2;
    overflow-wrap: anywhere;
  }
  p {
    margin: 0.2rem 0 0;
    max-width: 60rem;
    color: var(--c-text-muted);
    line-height: 1.4;
  }
  .help {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--sp-2);
  }
  .more {
    display: flex;
    grid-column: 2 / -1;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-1);
    /* The first one's text starts where the lines above do. */
    margin-left: -0.6rem;
  }
  .code {
    margin-left: auto;
    color: var(--c-text-muted);
    font-size: 0.86rem;
  }
  .details {
    grid-column: 1 / -1;
  }
  pre {
    max-height: 14rem;
    margin: var(--sp-2) 0;
    padding: var(--sp-3);
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-bg) 60%, transparent);
    font-size: 0.8rem;
    white-space: pre-wrap;
    overflow: auto;
  }
</style>
