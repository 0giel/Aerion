<script lang="ts">
  // Which worlds a data pack from the instance's library is in. A switch copies it into the
  // world's datapacks folder or takes it out; the world loads it when it is next opened.
  import Modal from "../../components/Modal.svelte";
  import Switch from "../../components/Switch.svelte";
  import Skeleton from "../../components/Skeleton.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import type { WorldInfo } from "../../bindings";
  import { t } from "../../i18n/index.svelte";

  let {
    open = $bindable(false),
    instance,
    file,
    title,
  }: { open?: boolean; instance: Instance; file: string; title: string } = $props();

  let worlds = $state.raw<WorldInfo[] | null>(null);
  /** World folders that have the pack. */
  let chosen = $state.raw<string[]>([]);
  const running = $derived(!!app.running[instance.id]);

  $effect(() => {
    if (!open) return;
    worlds = null;
    void load();
  });

  async function load() {
    try {
      const list = await commands.listWorlds(instance.id);
      const has = await Promise.all(
        list.map((w) => commands.worldDatapacks(instance.id, w.folder).then((p) => p.includes(file))),
      );
      chosen = list.filter((_, i) => has[i]).map((w) => w.folder);
      worlds = list;
    } catch (e) {
      toasts.error(errorMessage(e));
      open = false;
    }
  }

  async function set(folder: string, on: boolean) {
    const before = chosen;
    chosen = on ? [...chosen, folder] : chosen.filter((f) => f !== folder);
    try {
      await commands.setDatapackWorlds(instance.id, file, chosen);
    } catch (e) {
      chosen = before;
      toasts.error(errorMessage(e));
    }
  }
</script>

<Modal bind:open title={t("dataPackWorlds.title", { name: title })} width="30rem">
  <div class="col gap-3">
    <p class="small muted">{t("dataPackWorlds.hint")}</p>
    {#if running}<p class="small warn">{t("dataPackWorlds.running")}</p>{/if}
    {#if !worlds}
      <Skeleton rows={3} height="2.6rem" />
    {:else if worlds.length === 0}
      <p class="small">{t("dataPackWorlds.none")}</p>
    {:else}
      <div class="col gap-2">
        {#each worlds as w (w.folder)}
          <Switch
            label={w.name}
            hint={w.name !== w.folder ? w.folder : undefined}
            checked={chosen.includes(w.folder)}
            onchange={(v) => void set(w.folder, v)}
          />
        {/each}
      </div>
    {/if}
  </div>
  {#snippet footer()}
    <button class="btn" onclick={() => (open = false)}>{t("common.close")}</button>
  {/snippet}
</Modal>

<style>
  .warn {
    color: var(--c-warning);
  }
</style>
