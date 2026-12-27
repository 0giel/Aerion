<script lang="ts">
  // Problems found in the mods folder (wrong loader, duplicates, missing dependencies…), each with
  // what can be done about it.
  import Icon from "../../components/Icon.svelte";
  import type { ModIssue } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let {
    issues,
    oninstall,
    onupdates,
    onreplace,
    ondisable,
  }: {
    issues: ModIssue[];
    /** Install the missing mod with this id. */
    oninstall: (id: string) => void;
    onupdates: () => void;
    onreplace: (i: ModIssue) => void;
    ondisable: (file: string) => void;
  } = $props();

  const textOf = (i: ModIssue) =>
    t(`modHealth.kinds.${i.kind}`, {
      name: i.name,
      other: i.other ?? "",
      required: i.required ? ` (${i.required})` : "",
    });
</script>

<section class="issues card" aria-live="polite">
  <div class="row">
    <Icon name="alert" size={17} />
    <strong class="grow">{t("modHealth.title", { n: issues.length })}</strong>
  </div>
  <ul>
    {#each issues as i (i.kind + i.file + (i.other ?? ""))}
      <li>
        <span class="small grow">{textOf(i)}</span>
        {#if i.kind === "missingDependency" && i.other}
          <button class="btn sm" onclick={() => oninstall(i.other ?? "")}
            ><Icon name="download" size={14} />{t("modHealth.install", { name: i.other })}</button
          >
        {:else if i.kind === "dependencyVersion"}
          <button class="btn sm" onclick={onupdates}
            ><Icon name="refresh" size={14} />{t("instance.content.checkUpdates")}</button
          >
        {:else if i.kind === "wrongGameVersion" || i.kind === "wrongLoader"}
          <button class="btn sm" onclick={() => onreplace(i)}
            ><Icon name="search" size={14} />{t("modHealth.replacements")}</button
          >
        {/if}
        {#if i.kind !== "missingDependency" && i.kind !== "dependencyVersion"}
          <button class="btn sm ghost" onclick={() => ondisable(i.file)}
            >{t("instance.content.disable")}</button
          >
        {/if}
      </li>
    {/each}
  </ul>
</section>

<style>
  .issues {
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
    border-color: color-mix(in srgb, var(--c-warning) 45%, var(--c-border));
  }
  .issues > .row :global(.icon) {
    color: var(--c-warning);
  }
  ul {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 0.35rem;
  }
  li {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
</style>
