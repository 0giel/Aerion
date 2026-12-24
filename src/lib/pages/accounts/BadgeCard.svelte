<script lang="ts">
  // The badge next to the player's name, for accounts that have one: which one others see (the
  // same choice as "My badge" in the game). "Delete my data" is ServerDataCard.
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
  <section class="card col gap-3">
    <div class="row">
      <Icon name="star" size={20} />
      <h3>{t("accounts.badgeTitle")}</h3>
    </div>
    <div class="segmented" role="group" aria-label={t("accounts.badgeTitle")}>
      <button type="button" aria-pressed={data.pick === "auto"} disabled={busy} onclick={() => pick("auto")}
        >{t("accounts.badgeAuto")}</button
      >
      {#each owned as id (id)}
        <button type="button" aria-pressed={data.pick === id} disabled={busy} onclick={() => pick(id)}
          >{label(id)}</button
        >
      {/each}
      <button type="button" aria-pressed={data.pick === "none"} disabled={busy} onclick={() => pick("none")}
        ><Icon name="eyeOff" size={15} />{t("accounts.badgeHide")}</button
      >
    </div>
    <span class="hint">{t("accounts.badgeHint", { names })}</span>
  </section>
{/if}
