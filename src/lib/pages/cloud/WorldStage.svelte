<script lang="ts">
  // The chosen world: how it looked last, where its copy stands, and its copies on a time line to
  // go back to one of them.
  import { commands } from "../../api";
  import type { CloudBackup } from "../../bindings";
  import { deleteCopy, restoreCopy, type RestoreWay } from "../../cloudCopy";
  import BigName from "../../components/BigName.svelte";
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import MoreMenu, { type MenuItem } from "../../components/MoreMenu.svelte";
  import SkyIsland, { biomeFor } from "../../components/SkyIsland.svelte";
  import { formatBytes, formatRelative, i18n, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { remPx } from "../../rem";
  import { app } from "../../stores/app.svelte";
  import type { CloudRow } from "../../stores/cloud.svelte";
  import { router } from "../../stores/router.svelte";
  import StateMark from "./StateMark.svelte";
  import TimeLine from "./TimeLine.svelte";
  import { cloudCopies, lookOf } from "./words";
  import { bytesOf, isHere, olderCopies, pictureOf, type CloudWorlds } from "./worlds.svelte";

  let { worlds, world: w }: { worlds: CloudWorlds; world: CloudRow } = $props();

  let [width, height] = $state([0, 0]);
  const picture = $derived(pictureOf(w));
  let shown = $state(false);

  /** The copy pointed at on the time line; the newest until another one is picked. */
  let picked = $state<string>();
  const copy = $derived(w.copies.find((b) => b.id === picked) ?? w.copies[0]);
  const old = $derived(!!copy && copy !== w.copies[0]);
  const about = $derived(
    copy &&
      [
        formatRelative(Math.floor(copy.created / 1000)),
        formatBytes(copy.sizeBytes),
        !old && t("cloud.newest"),
      ]
        .filter(Boolean)
        .join(" · "),
  );
  const date = $derived(new Intl.DateTimeFormat(i18n.locale, { dateStyle: "long", timeStyle: "short" }));

  const here = $derived(isHere(w));
  const waits = $derived(w.state === "pending" || w.state === "never");
  const running = $derived(!!app.running[w.instanceId]);
  let busy = $state(false);

  async function restore(instance: string, b: CloudBackup, way: RestoreWay) {
    busy = true;
    await restoreCopy(instance, b, way);
    busy = false;
  }
  async function remove(b: CloudBackup) {
    busy = true;
    if (await deleteCopy(b)) await worlds.load();
    busy = false;
  }

  const more = $derived.by((): MenuItem[] => {
    const items: (MenuItem | false)[] = [
      w.hasInstance && {
        icon: worlds.everyOn(w.instanceId) ? "check" : "plus",
        text: t("cloud.everyLong"),
        hint: t("cloud.everyHint"),
        disabled: worlds.busy,
        run: () => worlds.toggleEvery(w.instanceId),
      },
      w.hasInstance && {
        icon: "folder",
        text: t("common.openFolder"),
        run: () => commands.openFolder({ kind: "gameDir", id: w.instanceId }),
      },
      w.copies.length > 1 && {
        icon: "eraser",
        text: t("cloud.pruneWorld", { size: formatBytes(bytesOf(olderCopies(w))) }),
        disabled: worlds.busy,
        run: () => worlds.prune(w),
      },
      (w.copies.length > 0 || w.chosen) && {
        icon: "trash",
        text: t("cloud.removeWorld"),
        danger: true,
        disabled: worlds.busy,
        run: () => worlds.remove(w),
      },
    ];
    return items.filter((i) => !!i);
  });
</script>

<section class="world-stage" bind:clientWidth={width} bind:clientHeight={height} aria-label={w.name}>
  <div class="picture" aria-hidden="true">
    {#if !shown}<div class="island"><SkyIsland scale={3} biome={biomeFor(w.name)} /></div>{/if}
    <FadePicture src={picture} onshown={(on) => (shown = on)} />
    <div class="shade"></div>
  </div>
  <div class="tools">
    {#if here}
      <button
        class="icon-btn"
        aria-pressed={w.chosen}
        aria-label={t("instance.worlds.cloudToggle")}
        title={t(w.chosen ? "instance.worlds.cloudOn" : "instance.worlds.cloudOff")}
        disabled={worlds.busy}
        onclick={() => worlds.toggle(w)}><Icon name={w.chosen ? "cloud" : "cloudSlash"} size={18} /></button
      >
    {/if}
    {#if w.hasInstance}
      <button
        class="icon-btn"
        aria-label={t("cloud.openInstance")}
        title={t("cloud.openInstance")}
        onclick={() => router.go("instance", { id: w.instanceId, tab: "worlds" })}
        ><Icon name="arrowRight" size={18} /></button
      >
    {/if}
    {#if more.length}<MoreMenu items={more} down />{/if}
  </div>

  <div class="foot">
    <div class="about" {@attach enter({ of: w.key, x: -24, y: 0 })}>
      <span class="truncate">{w.instanceName || t("cloud.noInstance")}</span>
      <BigName name={w.name} width={width - 4 * remPx()} height={height * 0.42} />
      <div class="state">
        <span class="standing"><StateMark look={lookOf(w, worlds.uploadOf(w))} /></span>
        {#if w.copies.length}
          <span class="truncate">{cloudCopies(w.copies.length)} · {formatBytes(w.sizeBytes)}</span>
        {/if}
        {#if here && w.chosen && waits}
          <button class="btn send" class:primary={!old} disabled={worlds.busy} onclick={() => worlds.send(w)}
            ><Icon name="cloudUp" size={17} />{t("cloud.sendNow")}</button
          >
        {:else if here && !w.chosen}
          <button
            class="btn send"
            class:primary={!old}
            disabled={worlds.busy}
            onclick={() => worlds.toggle(w)}><Icon name="cloudUp" size={17} />{t("cloud.turnOn")}</button
          >
        {/if}
      </div>
    </div>

    {#if copy}
      {#key w.key}
        <TimeLine copies={w.copies} chosen={copy} onchoose={(b) => (picked = b.id)} />
      {/key}
      <div class="copy">
        <div class="when">
          <strong>{date.format(copy.created)}</strong>
          <span>{about}</span>
        </div>
        <div class="acts">
          {#if w.hasInstance}
            <button
              class="btn"
              class:primary={old || !waits}
              disabled={busy || running}
              title={t(running ? "instance.worlds.closeGame" : "cloud.restoreHint")}
              onclick={() => restore(w.instanceId, copy, "over")}
              ><Icon name="undo" size={17} />{t("cloud.restoreDay")}</button
            >
            <button
              class="btn"
              disabled={busy || running}
              title={t(running ? "instance.worlds.closeGame" : "cloud.asCopyHint")}
              onclick={() => restore(w.instanceId, copy, "beside")}
              ><Icon name="copy" size={17} />{t("cloud.asCopy")}</button
            >
          {:else}
            <select
              class="select"
              aria-label={t("cloud.downloadInto")}
              disabled={busy}
              onchange={(e) => {
                const box = e.currentTarget;
                const id = box.value;
                box.value = "";
                if (id) void restore(id, copy, "into");
              }}
            >
              <option value="">{t("cloud.downloadInto")}</option>
              {#each app.instances as inst (inst.id)}
                <option value={inst.id} disabled={!!app.running[inst.id]}>{inst.name}</option>
              {/each}
            </select>
          {/if}
          <button
            class="btn bin"
            aria-label={t("cloud.deleteTitle")}
            title={t("common.delete")}
            disabled={busy}
            onclick={() => remove(copy)}><Icon name="trash" size={17} /></button
          >
        </div>
      </div>
    {:else if worlds.copies === null && w.chosen}
      <span class="spinner"></span>
    {:else}
      <p>{t(w.chosen ? "cloud.noCopiesYet" : "cloud.noCopiesOff")}</p>
    {/if}
  </div>
</section>

<style>
  .world-stage {
    --edge: clamp(1rem, 3vh, 2rem);
    position: relative;
    display: flex;
    flex-direction: column;
    justify-content: flex-end;
    min-width: 0;
    border-radius: var(--r-lg);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
    /* White in every theme: it stands on a shaded picture, not on the page. */
    color: #fff;
  }
  .picture,
  .shade {
    position: absolute;
    inset: 0;
    overflow: hidden;
    border-radius: inherit;
  }
  .picture {
    background: linear-gradient(
      color-mix(in srgb, var(--c-accent) 34%, var(--c-surface-2)),
      color-mix(in srgb, var(--c-accent) 12%, #101014)
    );
  }
  .island {
    position: absolute;
    top: 8%;
    right: 12%;
  }
  .shade {
    background: linear-gradient(transparent 22%, rgb(0 0 0 / 0.55) 55%, rgb(0 0 0 / 0.86) 82%);
  }
  .tools {
    position: absolute;
    top: 0.9rem;
    right: 0.9rem;
    /* Its menu opens over the rest. */
    z-index: 2;
    display: flex;
    gap: 0.35rem;
  }
  /* The looks colour these buttons for the page; here they stand on a picture. */
  .tools.tools.tools :global(.icon-btn) {
    border-color: transparent;
    background: rgb(0 0 0 / 0.5);
    color: #fff;
  }
  .tools.tools.tools :global(.icon-btn:hover) {
    background: rgb(0 0 0 / 0.72);
  }
  .foot.foot.foot .btn:not(.primary) {
    border-color: rgb(255 255 255 / 0.22);
    background: rgb(0 0 0 / 0.5);
    color: #fff;
  }
  .foot.foot.foot .btn:not(.primary):hover:enabled {
    background: rgb(255 255 255 / 0.16);
  }
  .tools :global(.menu) {
    color: var(--c-text);
  }
  .foot {
    position: relative;
    display: grid;
    gap: clamp(0.7rem, 2.2vh, 1.4rem);
    padding: var(--edge);
  }
  .about {
    display: grid;
    gap: 0.2rem;
    min-width: 0;
  }
  .state {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.5rem 0.9rem;
    margin-top: 0.4rem;
  }
  .standing {
    display: inline-flex;
    padding: 0.45rem 0.8rem;
    border-radius: var(--r-md);
    background: rgb(0 0 0 / 0.55);
    font-weight: 600;
  }
  .copy {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2);
  }
  .acts {
    display: flex;
    flex-wrap: wrap;
    gap: var(--sp-2);
  }
  .when {
    display: grid;
    flex: 1 1 13rem;
    min-width: 0;
  }
  .when strong {
    font-size: 1.2rem;
  }
  .when span {
    color: rgb(255 255 255 / 0.82);
  }
  .select {
    width: auto;
    max-width: 16rem;
  }
  p {
    margin: 0;
    color: rgb(255 255 255 / 0.86);
  }
</style>
