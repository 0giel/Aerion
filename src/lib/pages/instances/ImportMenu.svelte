<script lang="ts">
  // Every way in under one button: a friend's code, a pack file, other launchers.
  import { open as openDialog } from "@tauri-apps/plugin-dialog";
  import Icon from "../../components/Icon.svelte";
  import ImportLaunchersModal from "../ImportLaunchersModal.svelte";
  import PasteCodeModal from "../instance/PasteCodeModal.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { leave } from "../../motion";
  import { confirmPack } from "../../packCheck";

  let shown = $state(false);
  let pasting = $state(false);
  let launchers = $state(false);
  let wrap = $state<HTMLElement>();

  async function importPack() {
    const file = await openDialog({
      multiple: false,
      filters: [{ name: "Modpack", extensions: ["mrpack", "zip"] }],
    });
    if (typeof file === "string" && (await confirmPack(file)))
      await commands.importPack(file).catch((e) => toasts.error(errorMessage(e)));
  }
  const pick = (fn: () => unknown) => () => {
    shown = false;
    fn();
  };
</script>

<svelte:window
  onclick={(e) => {
    if (shown && !wrap?.contains(e.target as Node)) shown = false;
  }}
  onkeydown={(e) => e.key === "Escape" && (shown = false)}
/>
<div class="wrap" bind:this={wrap}>
  <button class="btn" aria-haspopup="menu" aria-expanded={shown} onclick={() => (shown = !shown)}
    ><Icon name="download" size={16} />{t("common.import")}</button
  >
  {#if shown}
    <div class="menu card raised opens" role="menu" out:leave>
      <button role="menuitem" onclick={pick(() => (pasting = true))}
        ><Icon name="link" size={16} />{t("instances.paste")}</button
      >
      <button role="menuitem" onclick={pick(importPack)}
        ><Icon name="upload" size={16} />{t("instances.import")}</button
      >
      <button role="menuitem" onclick={pick(() => (launchers = true))}
        ><Icon name="download" size={16} />{t("importLaunchers.button")}</button
      >
    </div>
  {/if}
</div>

<ImportLaunchersModal bind:open={launchers} />
<PasteCodeModal bind:open={pasting} />

<style>
  .wrap {
    position: relative;
  }
  .menu {
    position: absolute;
    right: 0;
    top: calc(100% + 0.3rem);
    z-index: 10;
    min-width: 14rem;
    padding: 0.35rem;
    background: var(--c-surface);
    display: flex;
    flex-direction: column;
  }
  .menu button {
    display: flex;
    align-items: center;
    gap: 0.6rem;
    padding: 0.5rem 0.65rem;
    border: 0;
    border-radius: var(--r-sm);
    background: transparent;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .menu button:hover,
  .menu button:focus-visible {
    background: var(--c-hover);
  }
</style>
