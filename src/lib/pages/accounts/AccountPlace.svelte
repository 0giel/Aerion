<script lang="ts">
  // One account as its player. A click makes it the one that plays: it grows where it stands. Only
  // that one is a moving model; the others are flat pictures, so many accounts cost nothing.
  import BigName from "../../components/BigName.svelte";
  import Figure from "../../components/Figure.svelte";
  import Icon from "../../components/Icon.svelte";
  import SkinBody from "../../components/SkinBody.svelte";
  import { commands, DEFAULT_SKIN, errorMessage, type Account } from "../../api";
  import { formatRelative, t } from "../../i18n/index.svelte";
  import { enter } from "../../motion";
  import { app } from "../../stores/app.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { signing } from "./signing.svelte";

  let { account, active }: { account: Account; active: boolean } = $props();

  let room = $state({ w: 0, h: 0 });
  let place = $state<HTMLLIElement>();
  const skin = $derived(account.skinUrl ?? DEFAULT_SKIN);
  const slim = $derived(account.skinVariant === "slim");
  /** Whole pixels of the skin (it is 32 high and at least 16 wide), so that they are all as big. */
  const tall = $derived(Math.max(3, Math.floor(Math.min(room.h * 0.86, room.w * 1.8) / 32)) * 32);
  const kind = $derived(t(account.kind === "microsoft" ? "accounts.microsoft" : "accounts.offline"));

  // With more accounts than fit in the row, the playing one is in sight.
  $effect(() => {
    const row = active && place?.closest("ul");
    // Only the row moves, not the page: on a low window its title would go out of sight.
    if (!row || !place) return;
    const [r, p] = [row.getBoundingClientRect(), place.getBoundingClientRect()];
    row.scrollLeft += p.left + p.width / 2 - (r.left + r.width / 2);
  });

  async function play() {
    if (active) return;
    await commands.selectAccount(account.id).catch((e) => toasts.error(errorMessage(e)));
    await app.refreshAccounts();
  }

  async function signOut() {
    const sure = await dialogs.confirm({
      title: t("accounts.removeTitle", { name: account.username }),
      confirmLabel: t("accounts.remove"),
      danger: true,
    });
    if (!sure) return;
    await commands.removeAccount(account.id).catch((e) => toasts.error(errorMessage(e)));
    await app.refreshAccounts();
  }
</script>

<li class="place" class:active class:ended={account.needsRelogin} bind:this={place}>
  <button
    class="choose"
    aria-pressed={active}
    aria-label={account.username}
    title={active ? undefined : t("accounts.select")}
    onclick={play}
  ></button>

  <div class="player" bind:clientWidth={room.w} bind:clientHeight={room.h}>
    {#if active}
      <div class="model" {@attach enter()}>
        <Figure skinUrl={skin} capeUrl={account.capeUrl} {slim} show={1} />
      </div>
    {:else if room.h}
      <SkinBody skinUrl={skin} {slim} height={tall} />
    {/if}
  </div>

  <div class="about">
    <BigName name={account.username} width={room.w} height={active ? 150 : 72} least={0.75} />
    {#if account.needsRelogin}
      <span class="line warn">{t("accounts.ended")}</span>
      <button class="btn" class:primary={active} disabled={signing.waiting} onclick={signing.inBrowser}
        >{t("accounts.again")}</button
      >
    {:else}
      <span class="line"
        >{kind}{#if !active}<span class="when">{` · ${formatRelative(account.lastUsed)}`}</span>{/if}</span
      >
      {#if active}<span class="now"><Icon name="check" size={16} />{t("accounts.playing")}</span>{/if}
    {/if}
  </div>

  <button
    class="icon-btn out"
    aria-label={t("accounts.remove")}
    title={t("accounts.remove")}
    onclick={signOut}><Icon name="logout" size={17} /></button
  >
</li>

<style>
  .place {
    position: relative;
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    gap: var(--sp-3);
    min-width: 9.5rem;
    padding: var(--sp-4) var(--sp-3);
    border-radius: var(--r-lg);
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 1px var(--c-border);
    overflow: hidden;
    container-type: inline-size;
    transition: background var(--dur) var(--ease);
  }
  .place:not(.active):hover {
    background: color-mix(in srgb, var(--c-accent) 14%, var(--c-surface));
  }
  .place.active {
    flex-grow: 1.6;
    min-width: 14rem;
    background:
      radial-gradient(
        circle at 50% 42%,
        color-mix(in srgb, var(--c-accent) 46%, transparent),
        transparent 68%
      ),
      color-mix(in srgb, var(--c-surface) 86%, transparent);
    box-shadow: inset 0 0 0 2px var(--c-accent);
  }
  /* The whole place is the button; the player and the texts lie over it and let clicks through. */
  .choose {
    position: absolute;
    inset: 0;
    width: 100%;
    padding: 0;
    border: 0;
    border-radius: inherit;
    background: none;
    cursor: pointer;
  }
  .choose:focus-visible {
    outline-offset: -3px;
  }
  .active .choose {
    cursor: default;
  }
  .player {
    position: relative;
    display: flex;
    flex: 1;
    align-items: flex-end;
    justify-content: center;
    min-height: 0;
    pointer-events: none;
    transition: opacity var(--dur) var(--ease);
  }
  .place:not(.active) .player {
    opacity: 0.8;
  }
  .place:not(.active):hover .player {
    opacity: 1;
  }
  .place.ended:not(.active) .player {
    opacity: 0.4;
  }
  .model {
    align-self: stretch;
    width: 100%;
  }
  .about {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--sp-1);
    text-align: center;
    pointer-events: none;
  }
  /* As high under a small name as under a big one: everyone stands on the same floor. */
  .place:not(.active) .about {
    justify-content: flex-end;
    min-height: 3.9rem;
  }
  .about .btn {
    margin-top: var(--sp-2);
    pointer-events: auto;
  }
  /* Over the faded player's legs, for the same floor. */
  .place:not(.active) .about .btn {
    position: absolute;
    bottom: calc(100% + var(--sp-3));
    background: var(--c-surface-2);
  }
  .line {
    color: var(--c-text-muted);
    font-size: 0.92rem;
    white-space: nowrap;
  }
  .warn {
    color: var(--c-warning);
    font-weight: 600;
  }
  .now {
    display: inline-flex;
    align-items: center;
    gap: var(--sp-2);
    margin-top: var(--sp-2);
    padding: 0.4rem 0.9rem;
    border-radius: 99px;
    background: var(--c-accent);
    color: var(--c-accent-text);
    font-size: 0.92rem;
    font-weight: 650;
    white-space: nowrap;
  }
  /* Many accounts beside each other, or a small window. */
  @container (max-width: 13rem) {
    .when {
      display: none;
    }
    .about .btn,
    .now {
      padding-inline: var(--sp-2);
      font-size: 0.82rem;
    }
  }
  .out {
    position: absolute;
    top: var(--sp-2);
    right: var(--sp-2);
  }
</style>
