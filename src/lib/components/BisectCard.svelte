<script lang="ts">
  // The search for the mod that breaks the game: what to do this round, and the result.
  import Icon from "./Icon.svelte";
  import { app } from "../stores/app.svelte";
  import { bisect } from "../stores/bisect.svelte";
  import { t } from "../i18n/index.svelte";

  let { instanceId }: { instanceId: string } = $props();

  $effect(() => {
    void bisect.load(instanceId);
  });

  const view = $derived(bisect.views[instanceId]);
  const running = $derived(!!app.running[instanceId]);
  const launching = $derived(
    app.tasks.some((x) => x.instanceId === instanceId && x.kind === "launch" && x.status === "running"),
  );
  let busy = $state(false);

  async function act(f: () => Promise<unknown>) {
    busy = true;
    await f();
    busy = false;
  }
  const names = (list: { name: string }[]) => list.map((m) => m.name).join(", ");
</script>

{#if view}
  <div class="alert bisect card" role="status">
    <Icon name="bug" size={20} />
    <div class="col grow gap-2">
      {#if !view.found}
        <strong>{t("bisect.title")} · {t("bisect.round", { n: view.round })}</strong>
        <p>
          {view.verify
            ? t("bisect.verifyText", { names: names(view.suspects) })
            : t("bisect.roundText", { n: view.off.length })}
        </p>
        <p class="small muted">
          {running ? t("bisect.closeGame") : t("bisect.howTo")}
          {#if !view.verify}· {t("bisect.left", { n: view.suspects.length, r: view.roundsLeft })}{/if}
        </p>
        {#if view.off.length}
          <details>
            <summary class="small">{t("bisect.offNow", { n: view.off.length })}</summary>
            <p class="small muted">{names(view.off)}</p>
          </details>
        {/if}
        <div class="row wrap gap-2">
          {#if !running}
            <button class="btn sm" disabled={busy || launching} onclick={() => app.launch(instanceId)}
              >{#if launching}<span class="spinner"></span>{:else}<Icon name="play" size={15} />{/if}{t(
                "bisect.play",
              )}</button
            >
          {/if}
          <button
            class="btn sm primary"
            disabled={busy || running}
            onclick={() => act(() => bisect.answer(instanceId, true))}>{t("bisect.stillBroken")}</button
          >
          <button
            class="btn sm primary"
            disabled={busy || running}
            onclick={() => act(() => bisect.answer(instanceId, false))}>{t("bisect.fixed")}</button
          >
          <button
            class="btn sm ghost"
            disabled={busy || running}
            onclick={() => act(() => bisect.finish(instanceId, []))}>{t("bisect.stop")}</button
          >
        </div>
      {:else if view.found.length === 0}
        <strong>{t("bisect.noneTitle")}</strong>
        <p>{t("bisect.noneText")}</p>
        <div class="row wrap gap-2">
          <button
            class="btn sm primary"
            disabled={busy || running}
            onclick={() => act(() => bisect.finish(instanceId, []))}>{t("bisect.done")}</button
          >
        </div>
      {:else}
        <strong
          >{view.found.length === 1
            ? t("bisect.foundOne", { name: view.found[0].name })
            : t("bisect.foundMany")}</strong
        >
        {#if view.found.length > 1}<p>{names(view.found)}</p>{/if}
        {#if view.with.length}<p class="small">{t("bisect.with", { names: names(view.with) })}</p>{/if}
        <p class="small muted">{t("bisect.foundHint")}</p>
        <div class="row wrap gap-2">
          <button
            class="btn sm primary"
            disabled={busy || running}
            onclick={() =>
              act(() =>
                bisect.finish(
                  instanceId,
                  view.found!.map((m) => m.file),
                ),
              )}
            ><Icon name="power" size={15} />{t(
              view.found.length === 1 ? "bisect.disableIt" : "bisect.disableThem",
            )}</button
          >
          <button
            class="btn sm ghost"
            disabled={busy || running}
            onclick={() => act(() => bisect.finish(instanceId, []))}>{t("bisect.restoreAll")}</button
          >
        </div>
      {/if}
    </div>
  </div>
{/if}

<style>
  .bisect {
    display: flex;
    gap: var(--sp-3);
    align-items: flex-start;
  }
  .bisect > :global(.icon) {
    color: var(--c-accent);
    margin-top: 0.15rem;
  }
  p {
    margin: 0;
  }
</style>
