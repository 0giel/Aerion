<script lang="ts">
  // Shown instead of the pages when some of the launcher's own data files didn't read at
  // startup: put back the last good copy, start those parts over, or look at the folder.
  import Icon from "./Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, errorMessage } from "../api";
  import type { StartupIssue } from "../bindings";
  import { formatRelative, t } from "../i18n/index.svelte";

  let busy = $state<"restore" | "reset" | null>(null);
  const anyCopy = $derived(app.issues.some((i) => i.backupAt !== null));

  const title = (i: StartupIssue) =>
    i.file === "instance" ? t("rescue.instance", { name: i.id ?? "" }) : t(`rescue.${i.file}`);

  async function choose(how: "restore" | "reset") {
    busy = how;
    try {
      // Restoring restarts the launcher; this only returns when nothing was restored.
      await commands.resolveStartupIssues(how);
      app.issues = [];
      await Promise.all([app.refreshInstances(), app.refreshAccounts()]);
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = null;
    }
  }
</script>

<div class="center rescue">
  <div class="card col gap-3">
    <div class="row gap-2">
      <span class="sign"><Icon name="alert" size={22} /></span>
      <h2>{t("rescue.title")}</h2>
    </div>
    <p class="muted">{t("rescue.text")}</p>
    <ul class="col gap-2">
      {#each app.issues as i (i.file + (i.id ?? ""))}
        <li class="col">
          <strong>{title(i)}</strong>
          <span class="small muted">{t(`rescue.${i.file}Hint`)}</span>
          <span class="small" class:faint={i.backupAt === null}
            >{i.backupAt === null
              ? t("rescue.noCopy")
              : t("rescue.copyFrom", { when: formatRelative(i.backupAt) })}</span
          >
        </li>
      {/each}
    </ul>
    <div class="row wrap gap-2">
      <button class="btn primary" disabled={!anyCopy || !!busy} onclick={() => choose("restore")}
        >{#if busy === "restore"}<span class="spinner"></span>{:else}<Icon name="undo" size={15} />{/if}{t(
          "rescue.restore",
        )}</button
      >
      <button class="btn" disabled={!!busy} onclick={() => choose("reset")}
        ><Icon name="refresh" size={15} />{t("rescue.reset")}</button
      >
      <button class="btn ghost" onclick={() => commands.openFolder({ kind: "root" })}
        ><Icon name="folder" size={15} />{t("rescue.folder")}</button
      >
    </div>
    <p class="tiny faint">{t("rescue.kept")}</p>
  </div>
</div>

<style>
  .rescue {
    padding: var(--sp-4);
  }
  .card {
    max-width: 34rem;
  }
  h2 {
    margin: 0;
  }
  .sign {
    color: var(--c-warning);
  }
  ul {
    list-style: none;
    margin: 0;
    padding: 0;
  }
  li {
    padding: 0.6rem 0.75rem;
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
    gap: 0.15rem;
  }
</style>
