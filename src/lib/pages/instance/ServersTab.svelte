<script lang="ts">
  // The in-game server list with live status and "Join".
  import Icon from "../../components/Icon.svelte";
  import RowCard from "./RowCard.svelte";
  import { app } from "../../stores/app.svelte";
  import { places } from "../../stores/places.svelte";
  import { ui } from "../../stores/ui.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type Instance } from "../../api";
  import type { SavedServer, ServerStatus } from "../../bindings";
  import { formatNumber, t } from "../../i18n/index.svelte";

  let { instance }: { instance: Instance } = $props();
  let servers = $state.raw<SavedServer[] | null>(null);
  let status = $state<Record<string, ServerStatus | "offline" | "loading">>({});
  /** From so many on there is a search. */
  const MANY = 8;
  let query = $state("");
  const wanted = $derived((servers?.length ?? 0) >= MANY ? query.trim().toLowerCase() : "");
  const shown = $derived(
    (servers ?? []).filter((s) => `${s.name} ${s.address}`.toLowerCase().includes(wanted)),
  );
  let name = $state("");
  let address = $state("");
  let adding = $state(false);
  const running = $derived(!!app.running[instance.id]);

  async function load() {
    servers = await commands.listServers(instance.id).catch(() => []);
    refresh();
  }
  function refresh() {
    for (const s of servers ?? []) {
      status[s.address] = "loading";
      commands
        .serverStatus(s.address)
        .then((st) => (status[s.address] = st))
        .catch(() => (status[s.address] = "offline"));
    }
  }
  $effect(() => {
    void instance.id;
    void load();
  });

  async function add() {
    adding = true;
    try {
      await commands.addServer(instance.id, name.trim() || address.trim(), address.trim());
      name = "";
      address = "";
      await load();
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      adding = false;
    }
  }

  async function remove(s: SavedServer) {
    await commands.removeServer(instance.id, s.address).catch((e) => toasts.error(errorMessage(e)));
    await load();
  }

  async function join(s: SavedServer) {
    if (!app.selectedAccount) {
      ui.accountHelp = "auth.noAccount";
      return;
    }
    await commands.joinServer(instance.id, s.address).catch((e) => toasts.error(errorMessage(e)));
  }

  /** How it looked there last, taken by the mod. */
  function view(s: SavedServer) {
    const place = places.of(instance.id).find((p) => p.kind === "server" && p.key === s.address);
    return place?.view ? places.picture(instance, place, true) : undefined;
  }
  const pingClass = (ms: number) => (ms < 80 ? "good" : ms < 200 ? "ok" : "bad");
</script>

<form class="tab-top" onsubmit={(e) => (e.preventDefault(), add())}>
  <input
    class="input name"
    bind:value={name}
    placeholder={t("instance.servers.name")}
    aria-label={t("instance.servers.name")}
    maxlength="64"
  />
  <input
    class="input tab-find"
    bind:value={address}
    placeholder={t("instance.servers.address")}
    aria-label={t("instance.servers.address")}
    maxlength="255"
  />
  <div class="tab-acts">
    <button class="btn" type="submit" disabled={adding || !address.trim()}
      ><Icon name="plus" size={16} />{t("instance.servers.add")}</button
    >
    <button class="btn" type="button" onclick={refresh} disabled={!servers?.length}
      ><Icon name="refresh" size={16} />{t("instance.servers.refresh")}</button
    >
  </div>
</form>

<div class="tab-scroll">
  {#if (servers?.length ?? 0) >= MANY}
    <input
      class="input"
      bind:value={query}
      data-page-search
      placeholder={t("instance.servers.search")}
      aria-label={t("instance.servers.search")}
    />
  {/if}
  {#if servers === null}
    <div class="empty"><span class="spinner"></span></div>
  {:else if !servers.length}
    <div class="empty card">
      <Icon name="monitor" size={34} />
      <p>{t("instance.servers.empty")}</p>
    </div>
  {:else}
    <ul class="row-grid">
      {#each shown as s (s.address)}
        {@const st = status[s.address]}
        {@const live = typeof st === "object" ? st : null}
        {@const seen = view(s)}
        {@const icon = live?.favicon ?? (s.icon ? `data:image/png;base64,${s.icon}` : null)}
        <RowCard big dim={st === "offline"}>
          {#snippet picture()}
            {#if seen}<img src={seen} alt="" loading="lazy" decoding="async" />
            {:else if icon}<img class="tiny" src={icon} alt="" />
            {:else}<span><Icon name="monitor" size={28} /></span>{/if}
          {/snippet}
          {#snippet title()}
            <strong class="truncate" title={s.address}>{s.name || s.address}</strong>
          {/snippet}
          {#snippet line()}
            <div class="col about">
              <span class="truncate" title={live?.motd}
                >{#if st === "loading"}{t("instance.servers.checking")}{:else if live}{live.motd ||
                    live.version}{:else}{t("instance.servers.offline")}{/if}</span
              >
              <span class="facts">
                {#if live}
                  <span class="players"
                    ><Icon name="user" size={13} />{formatNumber(live.online)} / {formatNumber(
                      live.max,
                    )}</span
                  >
                  <span class="ping {pingClass(live.pingMs)}">{live.pingMs} ms</span>
                {/if}
                <span class="truncate">{s.address}</span>
              </span>
            </div>
          {/snippet}
          {#snippet end()}
            <div class="acts">
              <button
                class="icon-btn"
                title={t("common.remove")}
                aria-label={`${s.name || s.address}: ${t("common.remove")}`}
                onclick={() => remove(s)}><Icon name="trash" size={17} /></button
              >
              <button class="btn" disabled={running} onclick={() => join(s)}
                ><Icon name="play" size={16} />{t("instance.servers.join")}</button
              >
            </div>
          {/snippet}
        </RowCard>
      {/each}
    </ul>
    {#if wanted && !shown.length}<p class="muted">{t("mods.noResults")}</p>{/if}
    <p class="small muted">{t("instance.servers.hint")}</p>
  {/if}
</div>

<style>
  .name {
    flex: 0 1 14rem;
  }
  .about {
    gap: 0.15rem;
    min-width: 0;
  }
  .facts,
  .players,
  .acts {
    display: flex;
    align-items: center;
    gap: 0.7rem;
    min-width: 0;
  }
  .players {
    flex: none;
    gap: 0.25rem;
    color: var(--c-text);
  }
  .ping {
    flex: none;
    font-weight: 600;
  }
  .ping.good {
    color: var(--c-success);
  }
  .ping.ok {
    color: var(--c-warning);
  }
  .ping.bad {
    color: var(--c-danger);
  }
  .acts {
    gap: var(--sp-2);
  }
</style>
