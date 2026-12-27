<script lang="ts" module>
  /** The instance page's tabs, in order: key, label and icon. */
  export const TABS = [
    ["content", "instance.tabContent", "layers"],
    ["worlds", "instance.tabWorlds", "globe"],
    ["screenshots", "instance.tabScreenshots", "image"],
    ["schematics", "instance.tabSchematics", "grid"],
    ["servers", "instance.tabServers", "monitor"],
    ["settings", "instance.tabSettings", "sliders"],
    ["logs", "instance.tabLogs", "terminal"],
  ] as const;
  export type Tab = (typeof TABS)[number][0];
</script>

<script lang="ts">
  // The tabs of an instance's page.
  import TabBar from "../../components/TabBar.svelte";
  import { t } from "../../i18n/index.svelte";

  let { tab = $bindable() }: { tab: Tab } = $props();
  const tabs = $derived(TABS.map(([key, label, icon]) => ({ key, label: t(label), icon })));
</script>

<TabBar {tabs} {tab} onpick={(key) => (tab = key)} />
