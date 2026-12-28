<script lang="ts" module>
  import type { Hint, SessionSummary_Serialize as SessionSummary } from "../../bindings";

  export interface Row {
    key: string;
    level: "warn" | "info" | "ok";
    title?: string;
    text: string;
    /** The hint of a game it comes from: it may have a fix. */
    of?: { session: SessionSummary; hint: Hint };
  }
</script>

<script lang="ts">
  // What to do, in rows: a name, what was measured, and the button that does it.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { app } from "../../stores/app.svelte";
  import { router } from "../../stores/router.svelte";
  import { fixes, fixOf } from "./fixes.svelte";

  let { rows, of }: { rows: Row[]; /** Whose advice it is: new rows come in. */ of: unknown } = $props();

  const ICONS = { warn: "alert", info: "info", ok: "check" };
  const known = (id: string) => app.instances.some((i) => i.id === id);
</script>

<ul>
  {#each rows as r, i (r.key)}
    {@const fix = r.of && fixOf(r.of.session, r.of.hint)}
    <li class={r.level} {@attach enter({ of, at: i })}>
      <Icon name={ICONS[r.level]} size={22} />
      <div class="text">
        {#if r.title}<strong>{r.title}</strong>{/if}
        <span class:alone={!r.title}>{r.text}</span>
      </div>
      {#if r.of && fix}
        {@const { session, hint } = r.of}
        {#if fixes.done(session, hint)}
          <span class="did"><Icon name="check" size={16} />{t("perf.tune.did")}</span>
        {:else}
          <button class="btn" disabled={fixes.busy} onclick={() => fixes.apply(session, [hint])}
            >{fix.button}</button
          >
        {/if}
      {:else if r.of?.hint.kind === "noSodium" && known(r.of.session.instanceId)}
        {@const id = r.of.session.instanceId}
        <button class="btn" onclick={() => router.go("instance", { id, tab: "content" })}
          >{t("perf.hints.openMods")}</button
        >
      {/if}
    </li>
  {/each}
</ul>

<style>
  ul {
    display: flex;
    flex: none;
    flex-direction: column;
    gap: var(--sp-2);
    margin: 0;
    padding: 0;
    list-style: none;
    container-type: inline-size;
  }
  li {
    display: flex;
    align-items: center;
    gap: var(--sp-4);
    padding: var(--sp-3) var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  li > :global(.icon) {
    flex: none;
    color: var(--c-info);
  }
  li.warn > :global(.icon) {
    color: var(--c-warning);
  }
  li.ok > :global(.icon) {
    color: var(--c-success);
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 0.15rem;
    min-width: 0;
  }
  strong {
    font-size: 1.05rem;
  }
  .text span {
    color: var(--c-text-muted);
    font-size: 0.92rem;
    line-height: 1.4;
  }
  .text .alone {
    color: var(--c-text);
  }
  .btn {
    flex: none;
  }
  .did {
    display: inline-flex;
    flex: none;
    align-items: center;
    gap: var(--sp-1);
    color: var(--c-success);
    font-weight: 600;
  }
  /* A small window: the button under the text. */
  @container (max-width: 32rem) {
    li {
      flex-wrap: wrap;
    }
    .text {
      flex-basis: calc(100% - 4rem);
    }
    .btn,
    .did {
      margin-left: calc(22px + var(--sp-4));
    }
  }
</style>
