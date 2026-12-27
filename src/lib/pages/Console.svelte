<script lang="ts">
  import Icon from "../components/Icon.svelte";
  import LogPanel from "../components/LogPanel.svelte";
  import CrashCard from "../components/CrashCard.svelte";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import { t } from "../i18n/index.svelte";

  const firstRunning = Object.keys(app.running)[0];
  let id = $state(router.params.id ?? firstRunning ?? app.lastInstance?.id ?? "");
  const running = $derived(!!app.running[id]);
  const crash = $derived(app.crashes[id]);
  const exit = $derived(app.exitCodes[id]);
</script>

<div class="page console">
  <header class="page-header">
    <h1>{t("console.title")}</h1>
    <select class="select pick" bind:value={id} aria-label={t("console.pick")}>
      {#each app.instances as i (i.id)}<option value={i.id}>{app.running[i.id] ? "● " : ""}{i.name}</option
        >{/each}
    </select>
    <span class="grow"></span>
    {#if running}
      <span class="badge success"><span class="live"></span>{t("console.running")}</span>
      <button class="btn danger" onclick={() => app.stop(id)}
        ><Icon name="stop" size={15} />{t("common.stop")}</button
      >
    {:else if exit !== undefined && exit !== null}
      <span class="badge">{t("console.exited", { code: exit })}</span>
    {/if}
  </header>

  {#if crash}<CrashCard {crash} instanceId={id} />{/if}

  <LogPanel {id} />
</div>

<style>
  .console {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
  }
  .pick {
    width: auto;
    max-width: 20rem;
  }
  .live {
    width: 0.45rem;
    height: 0.45rem;
    border-radius: 50%;
    background: var(--c-success);
    display: inline-block;
  }
</style>
