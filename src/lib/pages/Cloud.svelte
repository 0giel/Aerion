<script lang="ts">
  // Cloud: Google Drive backups of worlds in one place: the account and its options, the space on
  // the Drive, and every world with its copies.
  import CloudCard from "../components/CloudCard.svelte";
  import CloudWorlds from "../components/CloudWorlds.svelte";
  import Icon from "../components/Icon.svelte";
  import { cloud } from "../stores/cloud.svelte";
  import type { CloudSpace } from "../bindings";
  import { formatDecimal, t } from "../i18n/index.svelte";

  $effect(() => {
    if (!cloud.status) void cloud.load();
  });

  let space = $state.raw<CloudSpace | null>(null);
  /** Bytes of Aerion's copies on the Drive (from the world list). */
  let aerion = $state(0);
  $effect(() => {
    void cloud.version;
    if (cloud.ready) void cloud.space().then((s) => (space = s));
  });

  const size = (b: number) =>
    b > 1 << 30 ? `${formatDecimal(b / (1 << 30))} GB` : `${formatDecimal(Math.max(0.1, b / (1 << 20)))} MB`;
  const pct = (b: number) => (space?.limit ? Math.min(100, (b / space.limit) * 100) : 0);
  const free = $derived(space?.limit != null ? Math.max(0, space.limit - space.used) : null);
  /** Less than a gigabyte or a twentieth of the Drive left. */
  const low = $derived(free != null && space?.limit != null && (free < 1 << 30 || free < space.limit / 20));
</script>

<div class="page cloud">
  <header class="page-header">
    <h1>{t("nav.cloud")}</h1>
    <span class="small muted">{t("cloud.pageText")}</span>
  </header>
  <div class="col gap-4 wrapw" class:two={cloud.ready}>
    {#if !cloud.status}
      <span class="spinner"></span>
    {:else if !cloud.status.available}
      <p class="hint">{t("cloud.unavailable")}</p>
    {:else if !cloud.status.connected && !cloud.connecting}
      <!-- Not connected yet: what it gives, then one button. -->
      <section class="card intro">
        <span class="intro-icon"><Icon name="cloud" size={26} /></span>
        <h2>{t("cloud.introTitle")}</h2>
        <ul class="col gap-2">
          {#each [["refresh", "cloud.introAfter"], ["globe", "cloud.introAnywhere"], ["lock", "cloud.introPrivate"]] as [icon, key] (key)}
            <li class="row gap-2"><Icon name={icon} size={16} /><span class="small">{t(key)}</span></li>
          {/each}
        </ul>
        <button class="btn primary" onclick={() => cloud.connect()}
          ><Icon name="cloud" size={16} />{t("cloud.connect")}</button
        >
      </section>
    {:else}
      <section class="card col gap-3">
        <CloudCard />
        {#if cloud.ready && space}
          <div class="col gap-1 space">
            {#if space.limit}
              <div class="bar" role="presentation">
                <span class="others" style:width="{pct(space.used)}%"></span>
                <span class="mine" style:width="{pct(Math.min(aerion, space.used))}%"></span>
              </div>
            {/if}
            <div class="row gap-3 wrap">
              <span class="small"
                ><span class="dot"></span>{t("cloud.spaceAerion", { size: size(aerion) })}</span
              >
              {#if space.limit && free != null}
                <span class="small muted"
                  >{t("cloud.spaceFree", { free: size(free), limit: size(space.limit) })}</span
                >
              {/if}
            </div>
            {#if low}<p class="low small">{t("cloud.spaceFull")}</p>{/if}
          </div>
        {/if}
      </section>
      {#if cloud.ready}
        <section class="card col gap-3">
          <CloudWorlds ontotal={(b) => (aerion = b)} />
        </section>
      {/if}
    {/if}
  </div>
</div>

<style>
  .wrapw {
    max-width: 56rem;
  }
  .intro {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: var(--sp-3);
    padding: var(--sp-5);
  }
  .intro h2 {
    margin: 0;
    font-family: var(--font-display);
    font-size: 1.15rem;
  }
  .intro ul {
    margin: 0;
    padding: 0;
    list-style: none;
    color: var(--c-text-muted);
  }
  .intro li :global(svg) {
    flex: none;
    color: var(--c-accent);
  }
  .intro-icon {
    display: grid;
    place-items: center;
    width: 3.25rem;
    height: 3.25rem;
    border-radius: var(--r-md);
    background: var(--c-accent);
    color: var(--c-bg);
    box-shadow: inset 0 -3px 0 rgb(0 0 0 / 0.2);
  }
  .space {
    padding-top: var(--sp-2);
    border-top: 1px solid var(--c-border);
  }
  .bar {
    position: relative;
    height: 8px;
    overflow: hidden;
    border-radius: 999px;
    background: var(--c-surface-3);
  }
  .bar span {
    position: absolute;
    inset: 0 auto 0 0;
  }
  .others {
    background: color-mix(in srgb, var(--c-text) 22%, transparent);
  }
  .mine {
    background: var(--c-accent);
  }
  .dot {
    display: inline-block;
    width: 0.55rem;
    height: 0.55rem;
    margin-right: 0.4rem;
    border-radius: 50%;
    background: var(--c-accent);
  }
  .low {
    margin: 0;
    padding: 0.5rem 0.7rem;
    border-radius: var(--r-sm);
    background: color-mix(in srgb, var(--c-warning) 12%, transparent);
  }

  /* "Sky" pages: the account and the space beside the worlds; before connecting, what it gives
     in a row across the page. */
  :global(:root[data-pages="sky"]) .cloud {
    container-type: inline-size;
  }
  @container (min-width: 56rem) {
    :global(:root[data-pages="sky"]) .two {
      display: grid;
      grid-template-columns: 22rem minmax(0, 1fr);
      align-items: start;
    }
    :global(:root[data-pages="sky"]) .intro {
      align-self: stretch;
    }
    :global(:root[data-pages="sky"]) .intro ul {
      flex-direction: row;
      gap: var(--sp-5);
      width: 100%;
    }
    :global(:root[data-pages="sky"]) .intro li {
      flex: 1;
      align-items: flex-start;
    }
  }
</style>
