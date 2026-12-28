<script lang="ts">
  // HUD profiles: separate layouts, switched here, by a key in the game or by joining a server.
  import Icon from "../components/Icon.svelte";
  import Modal from "../components/Modal.svelte";
  import { t } from "../i18n/index.svelte";
  import type { Hud } from "./hud.svelte";

  let { hud }: { hud: Hud } = $props();
  let editing = $state(false);
</script>

<div class="profiles">
  <div class="segmented wrap" role="group" aria-label={t("hudEditor.profiles.label")}>
    {#each hud.profiles as name (name)}
      <button aria-pressed={name === hud.profile} onclick={() => name !== hud.profile && hud.use(name)}
        >{name}</button
      >
    {/each}
    <button class="icon" title={t("hudEditor.profiles.add")} onclick={() => hud.addProfile()}
      ><Icon name="plus" size={16} /></button
    >
  </div>
  <button
    class="icon-btn"
    title={t("hudEditor.profiles.edit", { name: hud.profile })}
    aria-label={t("hudEditor.profiles.edit", { name: hud.profile })}
    onclick={() => (editing = true)}><Icon name="pencil" size={17} /></button
  >
</div>

<Modal bind:open={editing} title={t("hudEditor.profiles.edit", { name: hud.profile })} width="32rem">
  <div class="col gap-3">
    <label class="field">
      <span class="label">{t("hudEditor.profiles.name")}</span>
      <input
        class="input"
        maxlength="32"
        value={hud.profile}
        onchange={(e) => hud.rename(e.currentTarget.value)}
      />
    </label>
    <label class="field">
      <span class="label">{t("hudEditor.profiles.servers")}</span>
      <input
        class="input"
        placeholder="hypixel.net"
        value={hud.servers.join(", ")}
        onchange={(e) => hud.setServers(e.currentTarget.value)}
      />
    </label>
    <p>{t("hudEditor.profiles.serversHint")}</p>
    <p>{t("hudEditor.profiles.keyHint")}</p>
  </div>
  {#snippet footer()}
    {#if hud.profiles.length > 1}
      <button class="btn ghost danger" onclick={() => ((editing = false), hud.deleteProfile())}
        ><Icon name="trash" size={16} />{t("hudEditor.profiles.delete")}</button
      >
    {/if}
    <span class="grow"></span>
    <button class="btn primary" onclick={() => (editing = false)}>{t("common.done")}</button>
  {/snippet}
</Modal>

<style>
  .profiles {
    display: flex;
    align-items: center;
    gap: var(--sp-1);
    min-width: 0;
  }
  .icon {
    display: grid;
    place-items: center;
    padding-inline: 0.6rem;
  }
  p {
    margin: 0;
    font-size: 0.88rem;
    line-height: 1.45;
    color: var(--c-text-muted);
  }
</style>
