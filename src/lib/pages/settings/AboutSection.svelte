<script lang="ts">
  // About: version, links, licences. One page of Settings.
  import { openUrl } from "@tauri-apps/plugin-opener";
  import { DISCORD_URL, ISSUES_URL, REPO_URL } from "../../links";
  import Icon from "../../components/Icon.svelte";
  import Logo from "../../components/Logo.svelte";
  import { app } from "../../stores/app.svelte";
  import { t } from "../../i18n/index.svelte";
  import ComputerCard from "./ComputerCard.svelte";

  // The full licence texts are only loaded when someone opens them.
  let licenseText = $state("");
  async function loadLicenses() {
    if (!licenseText) licenseText = (await import("../../../assets/licenses/THIRD_PARTY.txt?raw")).default;
  }
</script>

<section id="set-about" class="card col gap-3 about">
  <div class="row gap-3">
    <span class="logo"><Logo /></span>
    <div class="col gap-1">
      <h2>Aerion</h2>
      <span class="small muted">{t("settings.version", { version: app.info?.version ?? "" })}</span>
    </div>
  </div>
  <p class="small">{t("settings.about")}</p>
  <div class="row gap-2 wrap">
    <button class="btn" onclick={() => openUrl(REPO_URL)} title={REPO_URL}>
      <Icon name="github" size={16} />{t("settings.github")}
    </button>
    <button class="btn" onclick={() => openUrl(DISCORD_URL)} title={DISCORD_URL}>
      <Icon name="discord" size={16} />{t("settings.discord")}
    </button>
    <button class="btn ghost" onclick={() => openUrl(ISSUES_URL)}>
      <Icon name="bug" size={16} />{t("settings.reportIssue")}
    </button>
    <span class="small faint">{t("settings.githubHint")}</span>
  </div>
  <div class="alert">
    <Icon name="info" size={18} /><span class="small">{t("app.disclaimer")}</span>
  </div>
  <p class="small faint">{t("settings.thirdParty")}</p>
  <details class="licenses" ontoggle={loadLicenses}>
    <summary class="small faint">{t("settings.licenses")}</summary>
    {#if licenseText}<pre class="tiny selectable">{licenseText}</pre>{/if}
  </details>
  <p class="tiny faint">
    {t("settings.userAgent")}: <code class="selectable">{app.info?.userAgent}</code>
  </p>
</section>
<ComputerCard />

<style>
  .about .logo {
    display: grid;
    width: 4rem;
    height: 2.85rem;
    color: var(--c-accent);
  }
  .about .logo :global(svg) {
    width: 100%;
    height: 100%;
  }
  .licenses pre {
    max-height: 18rem;
    overflow: auto;
    white-space: pre-wrap;
    padding: var(--sp-2);
    border-radius: var(--r-sm);
    background: var(--c-hover);
  }
  .licenses summary {
    cursor: pointer;
  }
</style>
