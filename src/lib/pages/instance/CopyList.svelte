<script lang="ts" module>
  export interface Copy {
    key: string;
    text: string;
    /** Made by the launcher itself. */
    auto?: boolean;
    restore: () => unknown;
    remove: () => unknown;
  }
</script>

<script lang="ts">
  // Copies of worlds one under another: bring one back or delete it.
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";

  let {
    copies,
    action,
    busy,
    running,
  }: {
    copies: Copy[];
    /** What the button that brings one back says. */
    action: string;
    /** Something is being done with a copy right now. */
    busy: boolean;
    /** The game runs: nothing can be brought back. */
    running: boolean;
  } = $props();
</script>

<ul>
  {#each copies as c (c.key)}
    <li>
      <Icon name="clock" size={14} />
      <span class="truncate" title={c.text}>{c.text}</span>
      {#if c.auto}<span class="badge">{t("instance.worlds.auto")}</span>{/if}
      <span class="grow"></span>
      <button
        class="btn sm ghost"
        disabled={busy || running}
        title={running ? t("instance.worlds.closeGame") : ""}
        onclick={c.restore}><Icon name="undo" size={14} />{action}</button
      >
      <button
        class="icon-btn sm"
        title={t("common.delete")}
        aria-label={t("common.delete")}
        disabled={busy}
        onclick={c.remove}><Icon name="trash" size={15} /></button
      >
    </li>
  {/each}
</ul>

<style>
  ul {
    display: grid;
    gap: 2px;
    margin: 0;
    padding: 0;
    list-style: none;
    font-size: 0.92rem;
    color: var(--c-text-muted);
  }
  li {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    min-width: 0;
  }
</style>
