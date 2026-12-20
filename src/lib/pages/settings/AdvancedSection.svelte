<script lang="ts">
  // Advanced: proxy and the Microsoft client ID. One section of the Settings page.
  import { app } from "../../stores/app.svelte";
  import type { Settings } from "../../api";
  import { t } from "../../i18n/index.svelte";
  import { save } from "./save";

  const s = $derived(app.settings as Settings);

  let { proxy = $bindable(), clientId = $bindable() }: { proxy: string; clientId: string } = $props();
</script>

<section id="set-advanced" class="card col gap-3">
  <h2>{t("settings.sections.advanced")}</h2>
  <span class="hint">{t("settings.advancedHint")}</span>
  <div class="field">
    <label for="conc">{t("settings.concurrency")}: <strong>{s.downloadConcurrency}</strong></label>
    <input
      id="conc"
      type="range"
      min="1"
      max="32"
      value={s.downloadConcurrency}
      onchange={(e) => save({ downloadConcurrency: Number((e.target as HTMLInputElement).value) })}
    />
  </div>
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
