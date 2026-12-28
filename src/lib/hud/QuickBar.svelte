<script lang="ts">
  // Under the game's picture: what is done most with the chosen module, without looking for it in the
  // list: where it stands, how big it is, keeping it there, and taking the last change back.
  import Icon from "../components/Icon.svelte";
  import { typeable } from "../actions/typeable";
  import { t } from "../i18n/index.svelte";
  import type { Hud } from "./hud.svelte";
  import PlaceGrid from "./PlaceGrid.svelte";

  let { hud }: { hud: Hud } = $props();

  const id = $derived(hud.selected);
  const m = $derived(hud.module(id));
  const leader = $derived(hud.leaderOf(id));
  const locked = $derived(hud.locked(id));
  const name = (of: string) => t(`hudEditor.modules.${of}`);
</script>

{#if m}
  <section aria-label={name(id)}>
    <div class="what">
      <h2 class="truncate">
        {hud.picked.length > 1 ? t("hudEditor.pickedTogether", { n: hud.picked.length }) : name(id)}
      </h2>
      <p title={t("hudEditor.previewHint")}>
        {leader ? t("hudEditor.follows", { name: name(leader) }) : t("hudEditor.dragHint")}
      </p>
    </div>
    {#if !m.enabled}
      <button class="btn primary" onclick={() => hud.turn(id, true)}
        ><Icon name="eye" size={16} />{t("hudEditor.turnOn")}</button
      >
    {:else}
      {#if leader}
        <button class="btn" onclick={() => hud.attach(id, "")}>{t("hudEditor.unpin")}</button>
      {:else}
        <PlaceGrid value={hud.anchor(id)} onpick={(a) => hud.setAnchor(id, a)} />
      {/if}
      <label class="size">
        <span>{t("hudEditor.scale")} (%)</span>
        {#key id}
          <input
            type="range"
            use:typeable={m.scale}
            min="25"
            max="400"
            step="5"
            value={m.scale}
            oninput={(e) => ((m.scale = Number(e.currentTarget.value)), hud.changed())}
          />
        {/key}
      </label>
    {/if}
    <div class="acts">
      <button
        class="btn"
        aria-pressed={locked}
        aria-label={t(locked ? "hudEditor.unlock" : "hudEditor.lock")}
        title={t("hudEditor.behavior.lockHint")}
        onclick={() => hud.setOption(id, "lock", locked ? "0" : "1")}
        ><Icon name="lock" size={16} /><span>{t(locked ? "hudEditor.unlock" : "hudEditor.lock")}</span
        ></button
      >
      <button
        class="btn"
        aria-label={t("hudEditor.undo")}
        title="{t('hudEditor.undo')} (Ctrl+Z)"
        disabled={!hud.canUndo}
        onclick={() => hud.undo()}><Icon name="undo" size={16} /><span>{t("hudEditor.undo")}</span></button
      >
    </div>
  </section>
{/if}

<style>
  section {
    display: flex;
    flex-wrap: wrap;
    align-content: center;
    align-items: center;
    gap: var(--sp-2) var(--sp-5);
    padding: var(--sp-3) var(--sp-4);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 80%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
  }
  .what {
    flex: 1 1 13rem;
    min-width: 0;
  }
  h2 {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.3rem;
    font-weight: 800;
    letter-spacing: -0.03em;
  }
  p {
    margin: 0;
    font-size: 0.86rem;
    line-height: 1.35;
    color: var(--c-text-muted);
  }
  .size {
    display: grid;
    flex: 0 1 13rem;
    gap: 0.35rem;
    font-size: 0.9rem;
  }
  .acts {
    display: flex;
    gap: var(--sp-2);
  }
  .acts [aria-pressed="true"] {
    background: var(--c-accent-soft);
  }
  /* Under a small picture (`game` is the column on the page) with fewer words. */
  @container game (max-width: 54rem) {
    .acts span {
      display: none;
    }
  }
  @container game (max-width: 38rem) {
    p {
      display: none;
    }
    .what {
      flex-basis: 100%;
    }
    .size {
      flex: 1 1 9rem;
    }
  }
</style>
