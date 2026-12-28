<script lang="ts">
  // Friends in the corner of the Start page: the faces of those who are here right now. When someone
  // hosts a world it says who, with a button that joins them. Where nobody can say who is online
  // (no chat): how many friends there are. No friends yet: just the icon.
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { app } from "../../stores/app.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { people } from "../../stores/people.svelte";
  import { router } from "../../stores/router.svelte";
  import { t } from "../../i18n/index.svelte";
  import * as local from "../friends/local";

  people.follow();

  const FACES = 4;
  const active = $derived(people.active);
  const hosts = $derived(active.filter((p) => people.hosts(p)));
  /** Whoever is here; everyone, where that isn't known. */
  const shown = $derived(active.length || people.known ? active : people.friends);
  const text = $derived.by(() => {
    if (hosts.length === 1) return t("home.friends.hosts", { name: hosts[0].name });
    if (hosts.length) return t("home.friends.hosting", { n: hosts.length });
    if (active.length === 1) return t("home.friends.oneOnline", { name: active[0].name });
    if (active.length) return t("home.friends.online", { n: active.length });
    return people.known ? t("home.friends.nobody") : t("home.friends.count", { n: people.friends.length });
  });
  const world = $derived(hosts.length === 1 ? hosts[0].local : null);
  const inst = $derived(world ? local.instanceFor(world) : null);

  /** To the Friends page, straight to whoever it is about. */
  function open() {
    const one = hosts.length === 1 ? hosts[0] : active.length === 1 ? active[0] : null;
    if (one) chat.open = one.key;
    router.go("friends");
  }
</script>

{#if people.friends.length}
  <div class="corner">
    <button
      class="open"
      title={active.length ? active.map((p) => p.name).join(", ") : t("friends.title")}
      onclick={open}
    >
      {#if shown.length}
        <span class="faces">
          {#each shown.slice(0, FACES) as p (p.key)}<SkinFace skinUrl={people.skin(p)} size={26} />{/each}
        </span>
      {:else}
        <span class="none"><Icon name="navFriends" size={18} /></span>
      {/if}
      {#if active.length}<span class="dot"></span>{/if}
      <span class="truncate">{text}</span>
    </button>
    {#if world}
      <button class="join" disabled={!inst || app.isBusy(inst.id)} onclick={() => local.join(world)}
        ><Icon name="play" size={14} />{t("friends.join")}</button
      >
    {/if}
  </div>
{:else}
  <button
    class="icon-btn alone"
    title={t("friends.title")}
    aria-label={t("friends.title")}
    onclick={() => router.go("friends")}><Icon name="navFriends" size={18} /></button
  >
{/if}

<style>
  .corner {
    display: flex;
    align-items: center;
    min-width: 0;
    height: 2.4rem;
    padding: 0.25rem;
    border-radius: var(--r-md);
    /* Its own ground: it may lie on a picture. */
    background: color-mix(in srgb, var(--c-surface) 86%, transparent);
    font-size: 0.88rem;
    font-weight: 600;
  }
  button {
    font: inherit;
    cursor: pointer;
  }
  .open,
  .join {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    height: 100%;
    border: 0;
    border-radius: calc(var(--r-md) - 0.2rem);
    background: none;
    color: var(--c-text);
  }
  .open {
    min-width: 0;
    padding: 0 0.6rem 0 0.15rem;
  }
  .open:hover {
    background: color-mix(in srgb, var(--c-text) 9%, transparent);
  }
  .faces {
    display: flex;
    flex: none;
    gap: 0.25rem;
  }
  .none {
    display: flex;
    padding-left: 0.35rem;
    color: var(--c-text-muted);
  }
  .dot {
    flex: none;
    width: 0.55rem;
    height: 0.55rem;
    border-radius: 50%;
    background: var(--c-success);
  }
  .join {
    flex: none;
    gap: 0.35rem;
    padding: 0 0.7rem;
    background: color-mix(in srgb, var(--c-accent) 30%, transparent);
  }
  .join:hover:not(:disabled) {
    background: var(--c-accent);
    color: var(--c-accent-text);
  }
  .join:disabled {
    opacity: 0.5;
    cursor: default;
  }
  .alone {
    background: color-mix(in srgb, var(--c-surface) 72%, transparent);
  }
</style>
