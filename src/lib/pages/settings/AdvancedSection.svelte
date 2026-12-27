<script lang="ts">
  // Advanced: the Aerion server switch, proxy and the Microsoft client ID. One page of Settings.
  import SetPage from "./SetPage.svelte";
  import SetGroup from "./SetGroup.svelte";
  import SetRow from "./SetRow.svelte";
  import SetSwitch from "./SetSwitch.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  let { proxy = $bindable(), clientId = $bindable() }: { proxy: string; clientId: string } = $props();
</script>

<SetPage id="advanced" lead={t("settings.advancedHint")}>
  <SetGroup>
    <SetSwitch
      icon="cloud"
      label={t("settings.aerionServer")}
      hint={t("settings.aerionServerHint")}
      checked={app.settings?.aerionServer ?? false}
      onchange={(v) => save({ aerionServer: v })}
    />
    <SetRow icon="globe" label={t("settings.proxy")} hint={t("settings.proxyHint")} controlId="proxy">
      {#snippet below()}
        <div class="row">
          <input
            id="proxy"
            class="input mono"
            bind:value={proxy}
            placeholder={t("settings.proxyPlaceholder")}
          /><button class="btn" onclick={() => save({ proxy: proxy.trim() || null })}
            >{t("common.save")}</button
          >
        </div>
      {/snippet}
    </SetRow>
    <SetRow icon="key" label={t("settings.clientId")} hint={t("settings.clientIdHint")} controlId="cid">
      {#snippet below()}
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
      {/snippet}
    </SetRow>
  </SetGroup>
</SetPage>
