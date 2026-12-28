<script lang="ts">
  // The badge next to the player's name, for accounts that have one: which one others see (the
  // same choice as "My badge" in the game). "Delete my data" is ServerData.
  import Icon from "../../components/Icon.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage, type MyBadges } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let data = $state.raw<MyBadges | null>(null);
  let busy = $state(false);

  async function load() {
    data = await commands.myBadges().catch(() => null);
  }
  load();

  /** Every badge of the accounts here, once each (usually one account). */
  const owned: string[] = $derived([...new Set<string>(data?.accounts.flatMap((a) => a.badges) ?? [])]);
  const names = $derived(data?.accounts.map((a) => a.username).join(", ") ?? "");

  function label(id: string): string {
    const key = `accounts.badgeNames.${id}`;
    const text = t(key);
    return text === key ? id : text;
  }

  const choices = $derived([
    { id: "auto", text: t("accounts.badgeAuto") },
    ...owned.map((id) => ({ id, text: label(id) })),
    { id: "none", text: t("accounts.badgeHide") },
  ]);

  async function pick(value: string) {
    if (!data || busy || value === data.pick) return;
    busy = true;
    try {
      const shared = await commands.setMyBadge(value);
      data = { ...data, pick: value };
      if (shared) toasts.success(t("accounts.badgeShared"));
      else toasts.info(t("accounts.badgeLater"));
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
</script>

{#if data && data.accounts.length}
  <div class="badge-pick">
    <Icon name="star" size={20} />
    <div class="col">
      <strong>{t("accounts.badgeTitle")}</strong>
      <span class="small muted" title={t("accounts.badgeHint", { names })}>{t("accounts.badgeShort")}</span>
    </div>
    <div class="segmented wrap" role="group" aria-label={t("accounts.badgeTitle")}>
      {#each choices as c (c.id)}
        <button type="button" aria-pressed={data.pick === c.id} disabled={busy} onclick={() => pick(c.id)}
          >{#if c.id === "none"}<Icon name="eyeOff" size={15} />{/if}{c.text}</button
        >
      {/each}
    </div>
  </div>
{/if}

<style>
  .badge-pick {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--sp-2) var(--sp-3);
  }
  .badge-pick > :global(svg) {
    color: var(--c-accent);
  }
  .segmented button {
    display: inline-flex;
    align-items: center;
    gap: var(--sp-1);
    white-space: nowrap;
  }
</style>
