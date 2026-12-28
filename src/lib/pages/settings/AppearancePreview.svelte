<script lang="ts">
  // Beside the Appearance section: a drawing of the launcher as it is set now, so every choice shows
  // at once, and in words what is chosen.
  import LayoutPreview from "./LayoutPreview.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";

  /** Lying above the settings, where there is no room beside them. */
  let { flat = false }: { flat?: boolean } = $props();

  const chosen = $derived(
    [
      t(`settings.ui.looks.${layout.look}`),
      t(`settings.ui.navArrangements.${layout.arrangement}`),
      t(`settings.ui.sides.${layout.side}`),
      t(`settings.ui.cardStyles.${layout.cardStyle}`),
    ].join(" · "),
  );
</script>

<aside class:flat {@attach enter({ x: flat ? 0 : 16, y: 0 })}>
  <div class="drawing"><LayoutPreview /></div>
  <div class="words">
    <span class="cap">{t("settings.ui.livePreview")}</span>
    <strong class="truncate" title={themes.active.name}>{themes.active.name}</strong>
    <span>{chosen}</span>
    <span class="hint">{t("settings.ui.livePreviewHint")}</span>
  </div>
</aside>

<style>
  aside {
    display: flex;
    flex: none;
    flex-direction: column;
    align-self: flex-start;
    gap: 0.9rem;
    width: clamp(17rem, 24%, 30rem);
    padding: 0.9rem;
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 78%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    font-size: 0.88rem;
    color: var(--c-text-muted);
  }
  .flat {
    flex-direction: row;
    align-items: center;
    align-self: stretch;
    width: auto;
  }
  .flat .drawing {
    flex: none;
    width: 14rem;
  }
  .words {
    display: flex;
    flex-direction: column;
    gap: 0.25rem;
    min-width: 0;
  }
  .cap {
    font-weight: 620;
  }
  strong {
    font-family: var(--font-display);
    font-size: 1.4rem;
    letter-spacing: -0.02em;
    color: var(--c-text);
  }
</style>
