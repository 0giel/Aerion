<script lang="ts">
  // Every HUD module as a row: the switched on first, the rest by the groups of the game's menu. A
  // click shows a module's settings under its row, or beside the list when there is room.
  import { tick, untrack } from "svelte";
  import Icon from "../components/Icon.svelte";
  import Toggle from "../components/Toggle.svelte";
  import { modVersionsText } from "../aerionMod";
  import { t } from "../i18n/index.svelte";
  import type { Hud } from "./hud.svelte";
  import { MODULE_GROUPS, MODULE_IDS } from "./modules";
  import ModuleSettings from "./ModuleSettings.svelte";

  let { hud, beside }: { hud: Hud; /** The settings are beside the list. */ beside: boolean } = $props();

  const name = (id: string) => t(`hudEditor.modules.${id}`);
  const about = (id: string) => t(`hudEditor.about.${id}`);

  /** Which stand on top. A switch pressed doesn't move its row: they change only with the layout. */
  let first = $state.raw<string[]>([]);
  $effect.pre(() => {
    void hud.layout;
    first = untrack(() => hud.on);
  });

  let query = $state("");
  const wanted = $derived(query.trim().toLowerCase());
  const groups = $derived.by(() => {
    if (wanted) {
      const fits = (id: string) => `${name(id)} ${about(id)}`.toLowerCase().includes(wanted);
      return [{ key: "found", title: "", ids: MODULE_IDS.filter(fits) }].filter((g) => g.ids.length);
    }
    const rest = Object.entries(MODULE_GROUPS).map(([key, ids]) => ({
      key,
      title: t(`hudEditor.groups.${key}`),
      ids: ids.filter((id) => !first.includes(id)),
    }));
    const on = { key: "on", title: t("hudEditor.onCount", { n: hud.on.length }), ids: first };
    return [on, ...rest].filter((g) => g.ids.length);
  });

  let list = $state<HTMLElement>();
  const rowOf = (id: string) => list?.querySelector<HTMLElement>(`[data-module="${id}"]`);
  /** Does something to a row that stays under the mouse, whatever folds above it. */
  async function keep(id: string, act: () => void) {
    const before = rowOf(id)?.getBoundingClientRect().top;
    pressed = true;
    act();
    await tick();
    const after = rowOf(id)?.getBoundingClientRect().top;
    if (list && before !== undefined && after !== undefined) list.scrollTop += after - before;
    pressed = false;
  }
  let pressed = false;
  // One chosen on the game's picture comes into sight. (Only the list scrolls, never the page.)
  $effect(() => {
    const id = hud.selected;
    if (pressed) return;
    void tick().then(() => {
      const [row, box] = [rowOf(id)?.getBoundingClientRect(), list?.getBoundingClientRect()];
      if (!list || !row || !box) return;
      if (row.top < box.top || row.bottom > box.bottom)
        list.scrollTop += row.top - box.top - Math.max(0, (box.height - row.height) / 3);
    });
  });

  const press = (id: string) => keep(id, () => hud.select(id, beside || hud.selected !== id || !hud.open));
</script>

<div class="modules">
  <label class="search">
    <Icon name="search" size={16} />
    <input
      class="input"
      bind:value={query}
      data-page-search
      placeholder={t("hudEditor.searchModules")}
      aria-label={t("hudEditor.searchModules")}
    />
  </label>
  <div class="list" bind:this={list}>
    {#each groups as g (g.key)}
      <section aria-label={g.title || undefined}>
        {#if g.title}<h2>{g.title}</h2>{/if}
        <ul>
          {#each g.ids as id (id)}
            {@const m = hud.module(id)}
            {#if m}
              {@const chosen = hud.selected === id}
              {@const open = chosen && hud.open && !beside}
              <li class:chosen data-module={id}>
                <div class="row">
                  <button
                    class="show"
                    aria-label={name(id)}
                    aria-expanded={beside ? undefined : open}
                    aria-pressed={beside ? chosen : undefined}
                    onclick={() => press(id)}
                  ></button>
                  <div class="text">
                    <strong class="truncate">{name(id)}</strong>
                    <span class:truncate={!open} title={open ? undefined : about(id)}>{about(id)}</span>
                  </div>
                  <Toggle
                    label={name(id)}
                    checked={m.enabled}
                    onchange={(on) => keep(id, () => (hud.turn(id, on), !chosen && hud.select(id, false)))}
                  />
                </div>
                {#if open}<div class="under opens"><ModuleSettings {hud} {id} {m} /></div>{/if}
              </li>
            {/if}
          {/each}
        </ul>
      </section>
    {:else}
      <p>{t("hudEditor.nothingFound")}</p>
    {/each}
    {#if !wanted}<p>{t("hudEditor.intro", { versions: modVersionsText() })}</p>{/if}
  </div>
</div>

<style>
  .modules {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 0;
    min-height: 0;
  }
  .search {
    position: relative;
    display: flex;
    flex: none;
    align-items: center;
    color: var(--c-text-faint);
  }
  .search :global(.icon) {
    position: absolute;
    left: 0.75rem;
  }
  .search .input {
    width: 100%;
    padding-left: 2.3rem;
  }
  .list {
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: var(--sp-4);
    min-height: 0;
    /* The scrollbar beside the rows, not over them. */
    margin-right: calc(-1 * var(--sp-3));
    padding: 2px var(--sp-3) var(--sp-3) 2px;
    overflow: hidden auto;
  }
  h2 {
    margin: 0 0 var(--sp-2);
    font-size: 0.88rem;
    font-weight: 650;
    color: var(--c-text-muted);
  }
  ul {
    display: grid;
    gap: 0.45rem;
    margin: 0;
    padding: 0;
    list-style: none;
  }
  li {
    min-width: 0;
    border-radius: var(--r-md);
    background: color-mix(in srgb, var(--c-text) 5%, transparent);
  }
  li:not(.chosen):hover {
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
  }
  .chosen {
    background: color-mix(in srgb, var(--c-accent) 9%, transparent);
    box-shadow: inset 0 0 0 1.5px var(--c-accent);
  }
  .row {
    position: relative;
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding: 0.55rem 0.85rem;
  }
  /* The whole row is a button; the switch stands over it. */
  .show {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: inherit;
    background: none;
    cursor: pointer;
  }
  .show:focus-visible {
    border-radius: var(--r-md);
    outline-offset: -3px;
  }
  .text {
    display: grid;
    flex: 1;
    min-width: 0;
    line-height: 1.35;
    pointer-events: none;
  }
  .text span {
    font-size: 0.86rem;
    color: var(--c-text-muted);
  }
  .under {
    padding: 0 0.85rem 0.35rem;
  }
  p {
    margin: 0;
    font-size: 0.84rem;
    line-height: 1.45;
    color: var(--c-text-muted);
  }
</style>
