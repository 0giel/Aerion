<script lang="ts">
  // Settings → Data: what takes the disk, and a button for what can go without losing anything.
  import Icon from "./Icon.svelte";
  import SetRow from "../pages/settings/SetRow.svelte";
  import { commands, errorMessage, type StorageReport } from "../api";
  import { app } from "../stores/app.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { formatBytes, t } from "../i18n/index.svelte";

  let report = $state.raw<StorageReport | null>(null);
  let loading = $state(false);
  let busy = $state<string | null>(null);

  async function load() {
    loading = true;
    try {
      report = await commands.storageReport();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      loading = false;
    }
  }
  $effect(() => {
    void load();
  });

  /** Less than this isn't worth a button. */
  const WORTH = 1024 * 1024;
  const total = $derived(
    report
      ? report.instances.reduce((n, i) => n + i.bytes, 0) + report.game + report.java + report.launcher
      : 0,
  );
  const biggest = $derived(Math.max(1, ...(report?.instances.map((i) => i.bytes) ?? [1])));

  async function clean(key: string, f: () => Promise<number>) {
    busy = key;
    try {
      const freed = await f();
      toasts.success(t("storage.freed", { size: formatBytes(freed) }));
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = null;
    }
  }
</script>

<SetRow
  icon="hardDrive"
  label={report ? `${t("storage.title")} · ${formatBytes(total)}` : t("storage.title")}
  hint={t("storage.hint")}
  wide
>
  <button
    class="icon-btn sm"
    aria-label={t("storage.refresh")}
    title={t("storage.refresh")}
    disabled={loading}
    onclick={load}
    >{#if loading}<span class="spinner"></span>{:else}<Icon name="refresh" size={15} />{/if}</button
  >
  {#snippet below()}
    {#if report}
      <ul class="list">
        {#each report.instances as i (i.id)}
          <li>
            <span class="name">{i.name}</span>
            <span class="bar"><span style="width: {(i.bytes / biggest) * 100}%"></span></span>
            <span class="size">{formatBytes(i.bytes)}</span>
            {#if i.cleanable >= WORTH}
              <button
                class="btn sm ghost"
                disabled={!!busy || !!app.running[i.id]}
                title={t("storage.instanceHint")}
                onclick={() => clean(i.id, () => commands.cleanInstance(i.id))}
                >{t("storage.clean", { size: formatBytes(i.cleanable) })}</button
              >
            {/if}
          </li>
        {/each}
        <li>
          <span class="name muted">{t("storage.game")}</span><span class="bar"></span><span class="size"
            >{formatBytes(report.game)}</span
          >
        </li>
        <li>
          <span class="name muted">{t("storage.java")}</span><span class="bar"></span><span class="size"
            >{formatBytes(report.java)}</span
          >
        </li>
        <li>
          <span class="name muted">{t("storage.launcher")}</span><span class="bar"></span><span class="size"
            >{formatBytes(report.launcher)}</span
          >
          {#if report.launcherCleanable >= WORTH}
            <button
              class="btn sm ghost"
              disabled={!!busy}
              title={t("storage.launcherHint")}
              onclick={() => clean("launcher", () => commands.cleanLauncher())}
              >{t("storage.clean", { size: formatBytes(report.launcherCleanable) })}</button
            >
          {/if}
        </li>
      </ul>
    {/if}
  {/snippet}
</SetRow>

<style>
  .list {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    gap: 0.35rem;
  }
  li {
    display: grid;
    grid-template-columns: minmax(8rem, 18rem) 1fr 5.5rem 8.5rem;
    align-items: center;
    gap: var(--sp-3);
    min-height: 1.9rem;
    font-size: 0.88rem;
  }
  .name {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .bar {
    height: 6px;
    border-radius: 3px;
    background: color-mix(in srgb, var(--c-text) 8%, transparent);
    overflow: hidden;
  }
  .bar:empty {
    background: none;
  }
  .bar span {
    display: block;
    height: 100%;
    background: var(--c-accent);
  }
  li > .btn {
    justify-self: end;
  }
  .size {
    text-align: right;
    font-variant-numeric: tabular-nums;
  }
</style>
