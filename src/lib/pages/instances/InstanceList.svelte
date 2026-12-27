<script lang="ts">
  // The instances in a list beside the chosen one. A click chooses, a double click opens, the
  // button on a row starts the game without looking first.
  import Icon from "../../components/Icon.svelte";
  import InstanceIcon from "../../components/InstanceIcon.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { router } from "../../stores/router.svelte";
  import { instanceVersionLabel, type Instance } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";

  let {
    list,
    chosen,
    onchoose,
    onmenu,
  }: {
    list: Instance[];
    chosen: string | undefined;
    onchoose: (id: string) => void;
    onmenu: (e: MouseEvent, inst: Instance) => void;
  } = $props();

  /** There are rows above the ones in sight. */
  let scrolled = $state(false);

  /** What tells instances of the same name apart: where the player was last in each, and when.
   *  The version only where the name doesn't say it: the column is narrow. */
  function about(inst: Instance): string {
    const last = places.of(inst.id)[0];
    const when = last?.lastPlayed ?? inst.lastPlayed;
    if (!when) return instanceVersionLabel(inst);
    const version = inst.name.includes(inst.gameVersion) ? null : inst.gameVersion;
    return [version, last?.name, formatRelative(when)].filter(Boolean).join(" · ");
  }
</script>

{#if !list.length}<p class="none">{t("instances.noResults")}</p>{/if}
<ul class:scrolled onscroll={(e) => (scrolled = e.currentTarget.scrollTop > 4)}>
  {#each list as i (i.id)}
    {@const running = !!app.running[i.id]}
    {@const updates = app.contentUpdates[i.id]}
    {@const play = `${t(running ? "common.stop" : "common.play")} · ${i.name}`}
    <li class:chosen={i.id === chosen}>
      <button
        class="entry"
        aria-pressed={i.id === chosen}
        onclick={() => onchoose(i.id)}
        ondblclick={() => router.go("instance", { id: i.id })}
        oncontextmenu={(e) => (onchoose(i.id), onmenu(e, i))}
      >
        <InstanceIcon name={i.name} loader={i.loader} icon={i.icon} id={i.id} size={40} />
        <span class="text">
          <span class="name">
            <span class="truncate">{i.name}</span>
            {#if i.favorite}<span class="fav"><Icon name="star" size={12} /></span>{/if}
            {#if updates}<span class="updates" title={t("instances.modUpdates", { n: updates })}
                ><Icon name="arrowUp" size={12} />{updates}</span
              >{/if}
          </span>
          {#if running}<span class="line live">{t("instancePanel.inGame")}</span>
          {:else}<span class="line truncate">{about(i)}</span>{/if}
        </span>
      </button>
      <button
        class="icon-btn sm go"
        disabled={app.isBusy(i.id) && !running}
        title={play}
        aria-label={play}
        onclick={() => (running ? app.stop(i.id) : app.launch(i.id))}
        ><Icon name={running ? "stop" : "play"} size={16} /></button
      >
    </li>
  {/each}
</ul>

<style>
  .none {
    margin: 0;
    padding: var(--sp-3);
    font-size: 0.86rem;
    color: var(--c-text-muted);
  }
  /* The list fades out at its edges instead of cutting a row in half. The room under the last row
     is as tall as the fade, so at the end of the list every row is clear. */
  ul {
    --fade: 3rem;
    --fade-top: 0rem;
    display: flex;
    flex: 1;
    flex-direction: column;
    gap: 4px;
    min-height: 0;
    margin: 0;
    padding: 0 0 var(--fade);
    mask-image: linear-gradient(transparent, #000 var(--fade-top) calc(100% - var(--fade)), transparent);
    overflow: auto;
    list-style: none;
    scrollbar-width: none;
  }
  .scrolled {
    --fade-top: 2rem;
  }
  li {
    position: relative;
    flex: none;
    border-radius: var(--r-md);
  }
  li:hover {
    background: var(--c-hover);
  }
  li.chosen {
    background: color-mix(in srgb, var(--c-accent) 20%, transparent);
  }
  li.chosen::before {
    content: "";
    position: absolute;
    inset: 22% auto 22% 0;
    width: 3px;
    border-radius: 3px;
    background: var(--c-accent);
  }
  .entry {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    width: 100%;
    padding: 0.55rem 0.75rem 0.55rem 0.7rem;
    border: 0;
    border-radius: inherit;
    background: none;
    color: var(--c-text);
    text-align: left;
    cursor: pointer;
  }
  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    line-height: 1.35;
  }
  .name {
    display: flex;
    align-items: center;
    gap: 0.35rem;
    font-size: 1.02rem;
    font-weight: 620;
  }
  .line {
    font-size: 0.84rem;
    color: var(--c-text-muted);
  }
  .live,
  .updates {
    font-weight: 600;
    color: var(--c-success);
  }
  .updates {
    display: inline-flex;
    align-items: center;
    gap: 0.15rem;
    margin-left: auto;
    font-size: 0.8rem;
  }
  .fav {
    display: inline-flex;
    color: var(--c-warning);
  }
  .fav :global(svg) {
    fill: currentColor;
  }
  .go {
    position: absolute;
    top: 50%;
    right: 0.5rem;
    background: color-mix(in srgb, var(--c-accent) 24%, var(--c-surface));
    color: var(--c-accent);
    opacity: 0;
    transform: translateY(-50%);
  }
  li:hover .go,
  .go:focus-visible {
    opacity: 1;
  }
  li:hover .updates,
  li:has(.go:focus-visible) .updates {
    visibility: hidden;
  }
</style>
