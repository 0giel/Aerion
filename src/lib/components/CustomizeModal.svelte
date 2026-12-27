<script lang="ts">
  // Arrange the sidebar or the home screen: order (↑/↓ buttons, keyboard friendly), visibility,
  // and a few options. Changes apply immediately.
  import { moved, reorderable } from "../reorder";
  import Modal from "./Modal.svelte";
  import Icon from "./Icon.svelte";
  import Switch from "./Switch.svelte";
  import { ui } from "../stores/ui.svelte";
  import {
    layout,
    NAV_MODES,
    NAV_SIDES,
    NAV_LOOKS,
    HOME_SCENES,
    HOME_STYLES,
    type NavMode,
    type PlayerSide,
  } from "../stores/layout.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { errorMessage } from "../api";
  import { t } from "../i18n/index.svelte";

  const mode = $derived(ui.customize);
  type Row = { id: string; key: string; icon: string; visible: boolean; locked?: boolean };
  const items = $derived<Row[]>(mode === "nav" ? layout.nav : mode === "home" ? layout.home : []);
  /** Only the island look has parts that can stand in another order; the others have their places. */
  const orderable = $derived(mode === "nav" || layout.homeStyle === "island");
  const shown = $derived((id: string) => {
    const part = mode === "home" ? layout.home.find((x) => x.id === id) : null;
    return !part || part.looks.includes(layout.homeStyle);
  });

  async function run(p: Promise<unknown> | undefined) {
    try {
      await p;
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  function save(next: { id: string; visible: boolean }[]) {
    return run(mode === "nav" ? layout.saveNav(next) : layout.saveHome(next));
  }

  function move(i: number, d: number) {
    const next = [...items];
    const j = i + d;
    if (j < 0 || j >= next.length) return;
    [next[i], next[j]] = [next[j], next[i]];
    void save(next);
    // Keep keyboard focus on the moved row's same button.
    requestAnimationFrame(() =>
      document.querySelector<HTMLButtonElement>(`[data-move="${next[j].id}:${d}"]`)?.focus(),
    );
  }

  // Rows are dragged onto another to reorder (reorder.ts); the arrows stay for the keyboard.

  function toggleGap(id: string) {
    const gaps = layout.gaps;
    void run(layout.setNavGaps(gaps.includes(id) ? gaps.filter((g) => g !== id) : [...gaps, id]));
  }

  function toggle(i: number) {
    const next = items.map((it, k) => (k === i ? { ...it, visible: !it.visible } : it));
    void save(next);
  }

  function reset() {
    void run(mode === "nav" ? layout.resetNav() : layout.resetHome());
  }

  const sides: PlayerSide[] = ["left", "right", "hidden"];
</script>

<Modal
  open={!!mode}
  onclose={() => (ui.customize = null)}
  title={t(mode === "home" ? "layout.homeTitle" : "layout.navTitle")}
  width="28rem"
>
  <div class="col gap-3">
    {#if mode === "home"}
      <div class="field">
        <span class="label">{t("layout.style")}</span>
        <div class="segmented" role="group" aria-label={t("layout.style")}>
          {#each HOME_STYLES as s (s)}
            <button
              type="button"
              aria-pressed={layout.homeStyle === s}
              onclick={() => void run(layout.setHomeStyle(s))}>{t(`layout.styles.${s}`)}</button
            >
          {/each}
        </div>
        <span class="hint">{t(`layout.styleHints.${layout.homeStyle}`)}</span>
      </div>
    {/if}
    {#if orderable}<span class="hint">{t(mode === "nav" ? "layout.dragHint" : "layout.hint")}</span>{/if}
    <ol
      class="list"
      use:reorderable={{
        onmove: (a, b) =>
          void save(
            moved(
              items,
              items.findIndex((x) => x.id === a),
              items.findIndex((x) => x.id === b),
            ),
          ),
      }}
    >
      {#each items as it, i (it.id)}
        {#if shown(it.id)}
          <li
            class="row"
            class:hidden={!it.visible}
            class:fixed={!orderable}
            data-reorder={orderable ? it.id : undefined}
          >
            {#if orderable}<span class="grip" aria-hidden="true"><Icon name="grip" size={15} /></span>{/if}
            <Icon name={it.icon} size={16} />
            <span class="grow">{t(it.key)}</span>
            {#if orderable}
              <button
                class="icon-btn sm"
                data-move="{it.id}:-1"
                aria-label={t("layout.up", { name: t(it.key) })}
                disabled={i === 0}
                onclick={() => move(i, -1)}><Icon name="arrowUp" size={15} /></button
              >
              <button
                class="icon-btn sm"
                data-move="{it.id}:1"
                aria-label={t("layout.down", { name: t(it.key) })}
                disabled={i === items.length - 1}
                onclick={() => move(i, 1)}><Icon name="arrowDown" size={15} /></button
              >
            {/if}
            {#if mode === "nav"}
              <button
                class="icon-btn sm"
                aria-pressed={layout.gaps.includes(it.id)}
                class:on={layout.gaps.includes(it.id)}
                aria-label={t("layout.gap", { name: t(it.key) })}
                title={t("layout.gap", { name: t(it.key) })}
                onclick={() => toggleGap(it.id)}><Icon name="divider" size={15} /></button
              >
              {#if layout.arrangement === "bar"}
                {@const down = layout.tools.includes(it.id)}
                <button
                  class="icon-btn sm"
                  aria-pressed={down}
                  class:on={down}
                  disabled={!layout.canFoot(it.id)}
                  aria-label={t(down ? "layout.toList" : "layout.toFoot", { name: t(it.key) })}
                  title={t(down ? "layout.toList" : "layout.toFoot", { name: t(it.key) })}
                  onclick={() => void run(layout.setFoot(it.id, !down))}><Icon name="pin" size={15} /></button
                >
              {/if}
            {/if}
            <button
              class="icon-btn sm"
              aria-pressed={it.visible}
              aria-label={t(it.visible ? "layout.hide" : "layout.show", { name: t(it.key) })}
              title={it.locked ? t("layout.locked") : ""}
              disabled={it.locked}
              onclick={() => toggle(i)}><Icon name={it.visible ? "eye" : "eyeOff"} size={15} /></button
            >
          </li>
        {/if}
      {/each}
    </ol>
    {#if mode === "nav"}
      <div class="field">
        <span class="label">{t("settings.ui.navLook")}</span>
        <div class="segmented wrap" role="group" aria-label={t("settings.ui.navLook")}>
          {#each ["theme", ...NAV_LOOKS] as const as v (v)}
            <button
              type="button"
              aria-pressed={layout.navLook === v}
              onclick={() => void run(layout.setLook(v))}>{t(`settings.ui.looks.${v}`)}</button
            >
          {/each}
        </div>
      </div>
      <div class="field">
        <span class="label">{t("settings.ui.navSide")}</span>
        <div class="segmented wrap" role="group" aria-label={t("settings.ui.navSide")}>
          {#each NAV_SIDES as v (v)}
            <button
              type="button"
              aria-pressed={layout.navSide === v}
              onclick={() => void run(layout.setNavSide(v))}>{t(`settings.ui.sides.${v}`)}</button
            >
          {/each}
        </div>
      </div>
      <div class="field">
        <span class="label">{t("settings.ui.navMode")}</span>
        <div class="segmented wrap" role="group" aria-label={t("settings.ui.navMode")}>
          {#each ["theme", ...NAV_MODES] as v (v)}
            <button
              type="button"
              aria-pressed={layout.navMode === v}
              onclick={() => void run(layout.setNavMode(v as NavMode | "theme"))}
              >{t(`settings.ui.modes.${v}`)}</button
            >
          {/each}
        </div>
      </div>
      <div class="field">
        <label for="navicon">{t("settings.ui.iconSize")}: {layout.iconSize}px</label>
        <input
          id="navicon"
          type="range"
          min="15"
          max="26"
          step="1"
          value={layout.iconSize}
          oninput={(e) => void run(layout.setNavIconSize(+(e.target as HTMLInputElement).value))}
        />
        {#if layout.navIconSize}
          <button class="btn sm ghost" onclick={() => void run(layout.setNavIconSize(0))}
            >{t("settings.ui.iconSizeTheme")}</button
          >
        {/if}
      </div>
      {#if layout.side === "hotbar" && layout.arrangement === "classic"}
        <Switch
          label={t("layout.navLabels")}
          hint={t("layout.navLabelsHint")}
          checked={layout.navLabels}
          onchange={(v) => void run(layout.setNavLabels(v))}
        />
      {/if}
      <Switch
        label={t("layout.navFavorites")}
        hint={t("layout.navFavoritesHint")}
        checked={layout.navFavorites}
        onchange={(v) => void run(layout.setNavFavorites(v))}
      />
    {:else if mode === "home" && layout.homeStyle !== "names"}
      <div class="field">
        <span class="label">{t("layout.player")}</span>
        <div class="segmented" role="group" aria-label={t("layout.player")}>
          {#each sides as s (s)}
            <button
              type="button"
              aria-pressed={layout.player === s}
              onclick={() => void run(layout.setPlayer(s))}>{t(`layout.sides.${s}`)}</button
            >
          {/each}
        </div>
      </div>
      {#if layout.homeStyle === "island" && layout.player !== "hidden"}
        <div class="field">
          <span class="label">{t("layout.scene")}</span>
          <div class="segmented" role="group" aria-label={t("layout.scene")}>
            {#each HOME_SCENES as s (s)}
              <button
                type="button"
                aria-pressed={layout.homeScene === s}
                onclick={() => void run(layout.setHomeScene(s))}>{t(`layout.scenes.${s}`)}</button
              >
            {/each}
          </div>
        </div>
      {/if}
    {/if}
  </div>
  {#snippet footer()}
    <button class="btn ghost" onclick={reset}><Icon name="undo" size={14} />{t("layout.reset")}</button>
    <span class="grow"></span>
    <button class="btn primary" onclick={() => (ui.customize = null)}>{t("layout.done")}</button>
  {/snippet}
</Modal>

<style>
  .list {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    gap: 0.3rem;
  }
  .list li {
    gap: var(--sp-2);
    padding: 0.4rem 0.5rem;
    border: 1px solid var(--c-border);
    border-radius: var(--r-md);
    background: var(--c-surface-2);
  }
  .list li.hidden {
    opacity: 0.55;
  }
  .list li {
    cursor: grab;
    transition:
      transform var(--dur-slow) var(--spring),
      border-color var(--dur) var(--ease),
      opacity var(--dur) var(--ease);
  }
  .list li.fixed {
    cursor: default;
  }
  .list li:global(.reorder-over) {
    border-color: var(--c-accent);
    transform: translateY(4px) scale(1.02);
  }
  .grip {
    display: grid;
    color: var(--c-text-faint);
  }
  .icon-btn.on {
    color: var(--c-accent);
    background: var(--c-accent-soft);
  }
</style>
