<script lang="ts">
  // "Delete my data" on the Aerion server, for the selected account once it has signed in there
  // (a badge choice or the chat). The chat goes off first, or it would sign in again at once.
  import Icon from "../../components/Icon.svelte";
  import { chat } from "../../stores/chat.svelte";
  import { dialogs } from "../../stores/dialogs.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { commands, errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";

  let known = $state(false);
  let busy = $state(false);
  commands
    .serverDataKnown()
    .then((k) => (known = k))
    .catch(() => {});

  async function remove() {
    const ok = await dialogs.confirm({
      title: t("accounts.serverDeleteTitle"),
      text: t("accounts.serverDeleteText"),
      confirmLabel: t("accounts.serverDelete"),
      danger: true,
    });
    if (!ok) return;
    busy = true;
    try {
      await commands.deleteServerData();
      known = false;
      await chat.refresh();
      toasts.success(t("accounts.serverDeleted"));
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      busy = false;
    }
  }
</script>

{#if known}
  <button class="btn beside" disabled={busy} title={t("accounts.serverText")} onclick={remove}
    ><Icon name="trash" size={15} />{t("accounts.serverDelete")}</button
  >
{/if}
