<script lang="ts">
  // Advanced: the Aerion server switch, proxy and the Microsoft client ID. One page of Settings.
  import Switch from "../../components/Switch.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  let { proxy = $bindable(), clientId = $bindable() }: { proxy: string; clientId: string } = $props();
</script>

<section id="set-advanced" class="card col gap-3">
  <h2>{t("settings.sections.advanced")}</h2>
  <span class="hint">{t("settings.advancedHint")}</span>
  <Switch
    label={t("settings.aerionServer")}
    hint={t("settings.aerionServerHint")}
    checked={app.settings?.aerionServer ?? false}
    onchange={(v) => save({ aerionServer: v })}
  />
  <div class="field">
    <label for="proxy">{t("settings.proxy")}</label>
    <div class="row">
      <input
        id="proxy"
        class="input mono"
        bind:value={proxy}
        placeholder={t("settings.proxyPlaceholder")}
      /><button class="btn" onclick={() => save({ proxy: proxy.trim() || null })}>{t("common.save")}</button>
    </div>
    <span class="hint">{t("settings.proxyHint")}</span>
  </div>
  <div class="field">
    <label for="cid">{t("settings.clientId")}</label>
    <div class="row">
      <input
        id="cid"
        class="input mono"
        bind:value={clientId}
        placeholder={t("accounts.clientIdPlaceholder")}
      /><button
        class="btn"
        onclick={() => save({ msaClientId: clientId.trim() || null }).then(() => app.refreshAccounts())}
        >{t("common.save")}</button
      >
    </div>
    <span class="hint">{t("settings.clientIdHint")}</span>
  </div>
</section>
