<script lang="ts">
  // What the game of one instance writes, live; after a crash also what broke it and how to fix it.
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
  const mark = (i: string) => (app.running[i] ? "● " : app.crashes[i] ? "✕ " : "");
</script>

<div class="page console">
  <LogPanel {id}>
    {#snippet lead()}
      <h1>{t("console.title")}</h1>
      <select class="select" bind:value={id} aria-label={t("console.pick")}>
        {#each app.instances as i (i.id)}<option value={i.id}>{mark(i.id)}{i.name}</option>{/each}
      </select>
      {#if running}
        <span class="badge success"><span class="live"></span>{t("console.running")}</span>
        <button class="btn danger" onclick={() => app.stop(id)}
          ><Icon name="stop" size={15} />{t("common.stop")}</button
        >
      {:else if !crash && exit !== undefined && exit !== null}
        <span class="badge">{t("console.exited", { code: exit })}</span>
      {/if}
    {/snippet}
    {#snippet above()}
      {#if crash}<CrashCard {crash} instanceId={id} />{/if}
    {/snippet}
  </LogPanel>
</div>

<style>
  .console {
    --page-w: 140rem;
    display: flex;
    flex-direction: column;
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  .select {
    width: auto;
    max-width: 18rem;
  }
  .live {
    display: inline-block;
    width: 0.45rem;
    height: 0.45rem;
    border-radius: 50%;
    background: var(--c-success);
  }
</style>
