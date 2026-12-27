<script lang="ts" module>
  import type { ThemeColors } from "../../theme/schema";

  type Key = keyof ThemeColors;
  /** The bars from left to right; the kin of a colour stand under each other in one bar. */
  const BARS: Key[][] = [
    ["accent"],
    ["accentText", "focus"],
    ["bg"],
    ["surface"],
    ["surface2", "surface3"],
    ["border"],
    ["text"],
    ["textMuted", "textFaint"],
    ["success", "warning"],
    ["danger", "info"],
  ];
</script>

<script lang="ts">
  // The theme as a paint box: every colour is a bar of itself. A click opens it wide, with what it is
  // for and the picker.
  import ColorPicker from "../../components/ColorPicker.svelte";
  import { t } from "../../i18n/index.svelte";
  import { lettersOn } from "../../theme/color";

  let { colors = $bindable() }: { colors: ThemeColors } = $props();
  let open = $state<Key>("accent");
</script>

<div class="bars" role="group" aria-label={t("themeEditor.colors")}>
  {#each BARS as bar (bar[0])}
    <div class="bar" class:wide={bar.includes(open)}>
      {#each bar as key (key)}
        {@const look = `background-color: ${colors[key]}; color: ${lettersOn(colors[key], colors.bg)}`}
        {#if key === open}
          <div class="color open" style={look}>
            <div class="head">
              <h2>{t(`themeEditor.color.${key}`)}</h2>
              <span>{t(`themeEditor.colorHint.${key}`)}</span>
            </div>
            <ColorPicker
              label={t(`themeEditor.color.${key}`)}
              value={colors[key]}
              onpick={(v) => (colors[key] = v)}
            />
          </div>
        {:else}
          <button
            class="color"
            style={look}
            title={t(`themeEditor.colorHint.${key}`)}
            onclick={() => (open = key)}
          >
            <b>{t(`themeEditor.color.${key}`)}</b>
            <small class="mono">{colors[key]}</small>
          </button>
        {/if}
      {/each}
    </div>
  {/each}
</div>

<style>
  .bars {
    display: flex;
    min-height: 0;
    overflow: hidden;
    border-radius: calc(var(--r-lg) * 1.2);
    /* See-through colours lie on the page's own, as they do in the launcher. */
    background: var(--c-bg);
    box-shadow: 0 0 0 1px var(--c-border);
    container: bars / inline-size;
  }
  .bar {
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    min-width: 0;
  }
  .wide {
    flex-grow: 4;
    min-width: 17rem;
  }
  .color {
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    justify-content: flex-end;
    gap: 0.1rem;
    min-width: 0;
    min-height: 0;
    padding: 0.9rem 0.6rem;
    overflow: hidden;
    border: 0;
    border-radius: 0;
    text-align: left;
  }
  button.color {
    cursor: pointer;
  }
  .wide > button.color {
    flex: 0 0 3.6rem;
    padding: 0.5rem 1.3rem;
  }
  button.color:hover {
    box-shadow: inset 0 0 0 3px currentcolor;
  }
  button.color:focus-visible {
    outline: 3px solid currentcolor;
    outline-offset: -6px;
  }
  b {
    font-size: 0.9rem;
    font-weight: 680;
    line-height: 1.2;
    overflow-wrap: break-word;
  }
  small {
    overflow: hidden;
    font-size: 0.74rem;
    text-overflow: ellipsis;
    opacity: 0.75;
  }
  .open {
    gap: 0.8rem;
    padding: 1.1rem 1.3rem;
  }
  .open :global(.picker) {
    animation: show 0.18s var(--ease);
  }
  @keyframes show {
    from {
      opacity: 0;
    }
  }
  :global(:root[data-motion="off"]) .open :global(.picker) {
    animation: none;
  }
  h2 {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.9rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.035em;
    color: inherit;
  }
  .head span {
    font-size: 0.88rem;
    opacity: 0.8;
  }
  /* Too narrow for the words: they stand upright. */
  @container bars (max-width: 90rem) {
    .bar:not(.wide) .color {
      align-items: center;
      padding: 0.8rem 0.2rem;
    }
    .bar:not(.wide) b {
      max-height: 100%;
      overflow: hidden;
      font-size: 0.82rem;
      text-overflow: ellipsis;
      white-space: nowrap;
      writing-mode: vertical-rl;
      transform: rotate(180deg);
    }
    .bar:not(.wide) small {
      display: none;
    }
  }
</style>
