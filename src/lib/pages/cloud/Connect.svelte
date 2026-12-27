<script lang="ts">
  // Before there is a connection to Google Drive, or after it has ended: what it is for and one button.
  import type { CloudStatus } from "../../bindings";
  import FadePicture from "../../components/FadePicture.svelte";
  import Icon from "../../components/Icon.svelte";
  import { t } from "../../i18n/index.svelte";
  import { app } from "../../stores/app.svelte";
  import { cloud } from "../../stores/cloud.svelte";
  import { places } from "../../stores/places.svelte";
  import { disconnect } from "./connection";

  let { status: s }: { status: CloudStatus } = $props();

  const POINTS = [
    ["refresh", "cloud.introAfter"],
    ["clock", "cloud.introAnywhere"],
    ["lock", "cloud.introPrivate"],
  ];
  /** The world seen last: one of those worth keeping. */
  const picture = $derived.by(() => {
    const place = places.all.find((p) => p.kind === "world" && p.view);
    const inst = app.instances.find((i) => i.id === place?.instanceId);
    return inst && place && places.picture(inst, place);
  });
</script>

<section class="connect">
  <div class="picture" aria-hidden="true">
    <FadePicture src={picture} />
    <div class="shade"></div>
  </div>
  <div class="words">
    {#if s.needsReconnect}
      <h2>{t("cloud.endedTitle")}</h2>
      <p>{t("cloud.ended")}</p>
    {:else}
      <h2>{t("cloud.introTitle")}</h2>
      <ul>
        {#each POINTS as [icon, text] (text)}
          <li><Icon name={icon} size={20} />{t(text)}</li>
        {/each}
      </ul>
    {/if}
    <div class="acts">
      {#if cloud.connecting}
        <span class="spinner"></span>{t("cloud.finishInBrowser")}
        <button class="btn" onclick={() => cloud.cancel()}>{t("common.cancel")}</button>
      {:else}
        <button class="btn primary big" onclick={() => cloud.connect()}
          ><Icon name="cloud" size={20} />{t(s.needsReconnect ? "cloud.reconnect" : "cloud.connect")}</button
        >
        {#if s.needsReconnect}
          <button class="btn" onclick={disconnect}>{t("cloud.disconnect")}</button>
        {/if}
      {/if}
    </div>
  </div>
</section>

<style>
  .connect {
    position: relative;
    display: flex;
    flex: 1;
    align-items: flex-end;
    min-height: 24rem;
    border-radius: var(--r-lg);
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--c-text) 14%, transparent);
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
  .shade {
    background: linear-gradient(rgb(0 0 0 / 0.15), rgb(0 0 0 / 0.82) 75%);
  }
  .words {
    position: relative;
    display: grid;
    gap: var(--sp-4);
    padding: clamp(1.4rem, 5vh, 3.2rem);
  }
  h2 {
    max-width: 20em;
    margin: 0;
    font-family: var(--font-display);
    font-size: clamp(1.8rem, 5.2vh, 3.4rem);
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.045em;
  }
  ul {
    display: grid;
    gap: 0.6rem;
    margin: 0;
    padding: 0;
    font-size: 1.05rem;
    list-style: none;
  }
  li {
    display: flex;
    align-items: center;
    gap: 0.7rem;
  }
  li > :global(.icon) {
    flex: none;
    color: var(--c-accent);
  }
  p {
    margin: 0;
    font-size: 1.05rem;
  }
  .acts {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-3);
  }
  /* It stands on a picture, not on the page. */
  .acts.acts.acts .btn:not(.primary) {
    border-color: rgb(255 255 255 / 0.22);
    background: rgb(0 0 0 / 0.5);
    color: #fff;
  }
  .big {
    min-height: 3.2rem;
    padding-inline: 1.5rem;
    font-size: 1.1rem;
  }
</style>
