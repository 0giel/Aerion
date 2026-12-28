<script lang="ts">
  // Only in builds without Aerion's own application ID: signing in with Microsoft needs one.
  import Icon from "../../components/Icon.svelte";
  import { errorMessage } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { app } from "../../stores/app.svelte";
  import { toasts } from "../../stores/toasts.svelte";

  let id = $state(app.settings?.msaClientId ?? "");

  async function save() {
    try {
      await app.saveSettings({ msaClientId: id.trim() || null });
      await app.refreshAccounts();
      toasts.success(t("common.saved"));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }
</script>

<div class="alert">
  <Icon name="info" size={18} />
  <div class="col gap-2 grow">
    <strong>{t("accounts.clientIdTitle")}</strong>
    <span class="small muted">{t("accounts.clientIdText")}</span>
    <div class="row">
      <input
        class="input mono"
        bind:value={id}
        placeholder={t("accounts.clientIdPlaceholder")}
        aria-label={t("settings.clientId")}
      />
      <button class="btn" onclick={save} disabled={!id.trim()}>{t("accounts.clientIdSave")}</button>
    </div>
  </div>
</div>
