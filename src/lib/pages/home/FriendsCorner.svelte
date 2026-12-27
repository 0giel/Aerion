<script lang="ts">
  // Friends in the corner of the Start page: their faces and how many there are. When someone
  // hosts a world it says who, with a button that joins them. No friends yet: just the icon.
  import Icon from "../../components/Icon.svelte";
  import SkinFace from "../../components/SkinFace.svelte";
  import { app } from "../../stores/app.svelte";
  import { people } from "../../stores/people.svelte";
  import { router } from "../../stores/router.svelte";
  import { t } from "../../i18n/index.svelte";
  import * as local from "../friends/local";

  people.follow();

  const FACES = 3;
  const hosts = $derived(people.hosting);
  const faces = $derived([...new Set([...hosts, ...people.friends])].slice(0, FACES));
  const text = $derived(
    hosts.length === 1
      ? t("home.friends.hosts", { name: hosts[0].name })
      : hosts.length
        ? t("home.friends.hosting", { n: hosts.length })
        : t("home.friends.count", { n: people.friends.length }),
  );
  const world = $derived(hosts.length === 1 ? hosts[0].local : null);
  const inst = $derived(world ? local.instanceFor(world) : null);
</script>

{#if faces.length}
  <div class="corner" class:live={hosts.length}>
    <button class="open" title={t("friends.title")} onclick={() => router.go("friends")}>
      <span class="faces">
        {#each faces as p, n (p.key)}<span class="face" style:z-index={FACES - n}
            ><SkinFace skinUrl={people.skin(p)} size={26} /></span
          >{/each}
      </span>
      {#if hosts.length}<span class="dot"></span>{/if}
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
    /* The faces' order stays among themselves. */
    isolation: isolate;
    display: flex;
    flex: none;
  }
  /* The faces overlap, the first on top; a rim in the panel's colour keeps them apart. */
  .face {
    position: relative;
    display: flex;
    border-radius: calc(var(--r-sm) * 0.8);
    box-shadow: 0 0 0 2px var(--c-surface);
  }
  .face + .face {
    margin-left: -0.6rem;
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
