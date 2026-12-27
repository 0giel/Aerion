<script lang="ts" module>
  import type { Instance } from "../../api";

  export interface OpenMenu {
    inst: Instance;
    x: number;
    y: number;
  }
  /** Room the menu needs, so that it stays inside the window. */
  const [WIDTH, HEIGHT] = [232, 340];

  /** Where a click or a key opened it. */
  export function menuAt(e: MouseEvent, inst: Instance): OpenMenu {
    e.preventDefault();
    // Opened with the keyboard there is no pointer: put it under the control instead.
    const at = e.clientX || e.clientY ? null : (e.currentTarget as Element).getBoundingClientRect();
    return {
      inst,
      x: Math.min(at?.left ?? e.clientX, window.innerWidth - WIDTH),
      y: Math.max(8, Math.min(at?.bottom ?? e.clientY, window.innerHeight - HEIGHT)),
    };
  }
</script>

<script lang="ts">
  // What can be done with an instance without opening it: on a right click and under "…".
  import Icon from "../../components/Icon.svelte";
  import { app } from "../../stores/app.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { router } from "../../stores/router.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { toBody } from "../../toBody";

  let { menu = $bindable() }: { menu: OpenMenu | null } = $props();

  async function run(fn: () => Promise<unknown>, success?: string) {
    menu = null;
    try {
      await fn();
      if (success) toasts.success(success);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
  /** Does something that changes the list. */
  const change = (fn: () => Promise<unknown>) =>
    run(async () => {
      await fn();
      await app.refreshInstances();
    });

  async function rename(inst: Instance) {
    menu = null;
    const name = await dialogs.prompt({ title: t("instances.renameTitle"), value: inst.name });
    if (name && name !== inst.name) await change(() => commands.updateInstance({ ...inst, name }));
  }
  async function clone(inst: Instance) {
    menu = null;
    const name = await dialogs.prompt({
      title: t("instances.cloneTitle"),
      value: t("instances.cloneName", { name: inst.name }),
    });
    if (name) await change(() => commands.cloneInstance(inst.id, name));
  }
  async function remove(inst: Instance) {
    menu = null;
    const ok = await dialogs.confirm({
      title: t("instances.deleteTitle", { name: inst.name }),
      text: t("instances.deleteText"),
      confirmLabel: t("common.delete"),
      danger: true,
    });
    if (ok) await change(() => commands.deleteInstance(inst.id));
  }
</script>

<svelte:window
  onkeydown={(e) => e.key === "Escape" && (menu = null)}
  onblur={() => (menu = null)}
  onresize={() => (menu = null)}
/>
{#if menu}
  {@const inst = menu.inst}
  {@const running = !!app.running[inst.id]}
  <div use:toBody>
    <div
      class="back"
      role="presentation"
      onclick={() => (menu = null)}
      oncontextmenu={(e) => (e.preventDefault(), (menu = null))}
    ></div>
    <div class="menu card raised" role="menu" style:left="{menu.x}px" style:top="{menu.y}px">
      <div class="title truncate">{inst.name}</div>
      <button
        role="menuitem"
        disabled={app.isBusy(inst.id) && !running}
        onclick={() => run(() => (running ? app.stop(inst.id) : app.launch(inst.id)))}
        ><Icon name={running ? "stop" : "play"} size={16} />{t(
          running ? "common.stop" : "common.play",
        )}</button
      >
      <button role="menuitem" onclick={() => ((menu = null), router.go("instance", { id: inst.id }))}
        ><Icon name="arrowRight" size={16} />{t("common.open")}</button
      >
      <button role="menuitem" onclick={() => rename(inst)}
        ><Icon name="pencil" size={16} />{t("instances.rename")}</button
      >
      <button role="menuitem" onclick={() => run(() => commands.openFolder({ kind: "gameDir", id: inst.id }))}
        ><Icon name="folder" size={16} />{t("common.openFolder")}</button
      >
      <button role="menuitem" onclick={() => run(() => app.toggleFavorite(inst.id))}
        ><Icon name="star" size={16} />{t(
          inst.favorite ? "instances.unfavorite" : "instances.favorite",
        )}</button
      >
      <button role="menuitem" onclick={() => clone(inst)}
        ><Icon name="copy" size={16} />{t("instances.clone")}</button
      >
      <button
        role="menuitem"
        onclick={() => run(() => commands.createShortcut(inst.id), t("instances.shortcutCreated"))}
        ><Icon name="link" size={16} />{t("instances.shortcut")}</button
      >
      <hr class="divider" />
      <button role="menuitem" class="danger-text" onclick={() => remove(inst)}
        ><Icon name="trash" size={16} />{t("common.delete")}</button
      >
    </div>
  </div>
{/if}

<style>
  .back {
    position: fixed;
    inset: 0;
    z-index: 40;
  }
  .menu {
    position: fixed;
    z-index: 41;
    width: 14rem;
    padding: 0.35rem;
    background: var(--c-surface);
    display: flex;
    flex-direction: column;
    animation: fade-up var(--dur) var(--ease);
  }
  .title {
    padding: 0.35rem 0.65rem 0.4rem;
    font-size: 0.78rem;
    font-weight: 650;
    color: var(--c-text-muted);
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
    font-size: 0.9rem;
    text-align: left;
    cursor: pointer;
  }
  .menu button:hover:not(:disabled),
  .menu button:focus-visible {
    background: var(--c-hover);
  }
  .menu button:disabled {
    opacity: 0.5;
    cursor: default;
  }
  .menu .danger-text {
    color: var(--c-danger);
  }
</style>
