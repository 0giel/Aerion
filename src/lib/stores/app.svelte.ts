// Global application state, kept in sync with the backend through events.
import { smoothly } from "../theme/smooth";
import {
  commands,
  errorMessage,
  events,
  type AccountsView,
  type AppInfo,
  type CrashInfo,
  type ImportResult,
  type Instance,
  type LogLine,
  type Settings,
  type SettingsPatch,
  type TaskInfo,
} from "../api";
import type { StartupIssue } from "../bindings";
import { i18n, t } from "../i18n/index.svelte";
import { themes } from "../theme/engine.svelte";
import { router } from "./router.svelte";
import { ui } from "./ui.svelte";
import { dialogs } from "./dialogs.svelte";
import { toasts } from "./toasts.svelte";
import { speeds } from "./speeds.svelte";

const MAX_LOG_LINES = 20_000;

/** Launch failures explained by the account help dialog instead of a toast. */
// eslint-disable-next-line svelte/prefer-svelte-reactivity -- constant lookup table, not UI state
export const ACCOUNT_HELP = new Set([
  "auth.noAccount",
  "auth.offlineNotAllowed",
  "auth.sessionExpired",
  "auth.noLicense",
  "auth.noProfile",
  "auth.clientIdMissing",
  "auth.invalidAppRegistration",
]);

/** Where a start goes: a world's folder or a server's address. */
export interface Destination {
  world?: string;
  server?: string;
}
class AppStore {
  ready = $state(false);
  fatal = $state<string | null>(null);
  /** Data files that didn't read at startup; the rescue screen shows until they are dealt with. */
  issues = $state.raw<StartupIssue[]>([]);
  info = $state.raw<AppInfo | null>(null);
  settings = $state.raw<Settings | null>(null);
  accounts = $state.raw<AccountsView | null>(null);
  instances = $state.raw<Instance[]>([]);
  tasks = $state.raw<TaskInfo[]>([]);
  running = $state.raw<Record<string, number>>({});
  crashes = $state.raw<Record<string, CrashInfo | null>>({});
  exitCodes = $state.raw<Record<string, number | null>>({});
  logVersion = $state(0);
  manualDownloads = $state.raw<ImportResult["manualDownloads"]>([]);
  /** Instance id → mod updates found (background check or the Content tab). */
  contentUpdates = $state.raw<Record<string, number>>({});
  private logs = new Map<string, LogLine[]>();

  get selectedAccount() {
    const a = this.accounts;
    return a?.accounts.find((x) => x.id === a.selected) ?? null;
  }

  get lastInstance(): Instance | null {
    const id = this.settings?.lastInstance;
    return this.instances.find((i) => i.id === id) ?? this.instances[0] ?? null;
  }

  async init() {
    try {
      const [info, settings, accounts, instances, tasks, running, issues] = await Promise.all([
        commands.appInfo(),
        commands.getSettings(),
        commands.getAccounts(),
        commands.listInstances(),
        commands.listTasks(),
        commands.runningGames(),
        commands.startupIssues(),
      ]);
      this.issues = issues;
      this.info = info;
      this.settings = settings;
      this.accounts = accounts;
      this.instances = instances;
      // One that ended before this window was drawn would never leave the panel.
      this.tasks = tasks.filter((x) => x.status === "running" || x.status === "failed");
      this.running = Object.fromEntries(running.map((r) => [r.instanceId, r.startedAt ?? Date.now()]));
      i18n.set(settings.language);
      await themes.init();
      themes.sync(settings);
      this.subscribe();
      if (!settings.onboardingDone) router.go("onboarding");
      this.ready = true;
    } catch (e) {
      this.fatal = errorMessage(e);
    }
  }

  private subscribe() {
    void events.taskEvent.listen((e) => this.onTask(e.payload as unknown as TaskInfo));
    void events.gameStateEvent.listen(({ payload: p }) => {
      if (p.state === "running") {
        this.running = { ...this.running, [p.instanceId]: Date.now() };
        this.crashes = { ...this.crashes, [p.instanceId]: null };
        // The game may have switched the account it plays with.
        void this.refreshAccounts().catch(() => {});
        if (this.settings?.showConsoleOnLaunch) router.go("console", { id: p.instanceId });
      } else {
        const { [p.instanceId]: _, ...rest } = this.running;
        this.running = rest;
        this.crashes = { ...this.crashes, [p.instanceId]: p.crash };
        this.exitCodes = { ...this.exitCodes, [p.instanceId]: p.exitCode };
        void this.refreshInstances();
        if (p.crash) {
          toasts.error(t("crash.title"), {
            label: t("crash.viewLogs"),
            run: () => router.go("console", { id: p.instanceId }),
          });
        }
      }
    });
    void events.settingsEvent.listen(({ payload }) => this.applySettings(payload.settings as Settings));
    void events.contentUpdatesEvent.listen(({ payload }) => (this.contentUpdates = payload.counts));
    void commands
      .contentUpdateCounts()
      .then((c) => (this.contentUpdates = c))
      .catch(() => {});
    void events.gameLogEvent.listen(({ payload: p }) => {
      const list = this.logs.get(p.instanceId) ?? [];
      list.push(...p.lines);
      if (list.length > MAX_LOG_LINES) list.splice(0, list.length - MAX_LOG_LINES);
      this.logs.set(p.instanceId, list);
      this.logVersion++;
    });
  }

  private onTask(task: TaskInfo) {
    speeds.record(task);
    const prev = this.tasks.find((x) => x.id === task.id);
    this.tasks = prev ? this.tasks.map((x) => (x.id === task.id ? task : x)) : [...this.tasks, task];
    if (prev?.status === task.status || task.status === "running") return;
    if (task.status === "failed") {
      const code = task.error?.code ?? "";
      if (task.kind === "launch" && ACCOUNT_HELP.has(code)) ui.accountHelp = code;
      else toasts.error(errorMessage(task.error));
    } else if (task.status === "done") {
      this.onTaskDone(task);
    }
    // Finished tasks leave the panel after a moment (failures stay until dismissed).
    if (task.status !== "failed")
      setTimeout(() => this.dismissTask(task.id), task.kind === "launch" ? 1500 : 6000);
  }

  private installedText({ subject, instanceId }: TaskInfo): string {
    const target = this.instances.find((i) => i.id === instanceId)?.name;
    const name = subject ?? "";
    return target ? t("mods.quickDone", { name, target }) : t("plan.done", { name });
  }

  private onTaskDone(task: TaskInfo) {
    switch (task.kind) {
      case "install":
        toasts.success(this.installedText(task));
        break;
      case "import":
      case "modpack": {
        void this.refreshInstances();
        const r: ImportResult | null = task.result ? JSON.parse(task.result) : null;
        if (r) {
          toasts.success(t("instances.importDone", { name: r.instance.name }), {
            label: t("common.open"),
            run: () => router.go("instance", { id: r.instance.id }),
          });
          if (r.manualDownloads.length) this.manualDownloads = r.manualDownloads;
        }
        break;
      }
      case "export":
        toasts.success(t("instances.exportDone", { path: task.result ? JSON.parse(task.result) : "" }));
        break;
      case "verify":
        toasts.success(t("instances.verifyDone"));
        break;
      case "update":
        void this.refreshInstances();
        break;
      case "updateAll": {
        void this.refreshInstances();
        const r: { updated: number; mods: number; skipped: string[] } | null = task.result
          ? JSON.parse(task.result)
          : null;
        if (r?.skipped.length) {
          toasts.info(t("updateAll.doneSkipped", { n: r.mods, k: r.updated, names: r.skipped.join(", ") }));
        } else {
          toasts.success(t("updateAll.done", { n: r?.mods ?? 0, k: r?.updated ?? 0 }));
        }
        break;
      }
      case "boost": {
        const r: { added: string[]; present: string[]; unavailable: string[] } | null = task.result
          ? JSON.parse(task.result)
          : null;
        const name = task.subject ?? "";
        if (r?.added.length) toasts.success(t("boost.done", { name, mods: r.added.join(", ") }));
        else if (!r?.unavailable.length) toasts.info(t("boost.nothing", { name }));
        if (r?.unavailable.length) toasts.info(t("boost.unavailable", { mods: r.unavailable.join(", ") }));
        break;
      }
      case "upgrade": {
        void this.refreshInstances();
        const id: string | null = task.result ? JSON.parse(task.result) : null;
        toasts.success(
          t("instance.upgrade.done", { name: task.subject ?? "" }),
          id ? { label: t("common.open"), run: () => router.go("instance", { id }) } : undefined,
        );
        break;
      }
      default:
        void this.refreshInstances();
    }
  }

  async dismissTask(id: string) {
    this.tasks = this.tasks.filter((x) => x.id !== id);
    await commands.dismissTask(id).catch(() => {});
  }

  async refreshInstances() {
    this.instances = await commands.listInstances();
  }

  private replaceInstance(inst: Instance) {
    this.instances = this.instances.map((i) => (i.id === inst.id ? inst : i));
  }

  /** Add the missing performance mods to an instance (one background task). */
  async installBoost(id: string) {
    try {
      await commands.installBoostPack(id);
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  async toggleFavorite(id: string) {
    const inst = this.instances.find((i) => i.id === id);
    if (!inst) return;
    try {
      this.replaceInstance(await commands.setInstanceFavorite(id, !inst.favorite));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** A built-in icon key (or `null`), or an image file to import. */
  async setInstanceIcon(id: string, icon: string | null, file: string | null) {
    try {
      this.replaceInstance(
        file ? await commands.importInstanceIcon(id, file) : await commands.setInstanceIcon(id, icon),
      );
      return true;
    } catch (e) {
      toasts.error(errorMessage(e));
      return false;
    }
  }

  async refreshAccounts() {
    this.accounts = await commands.getAccounts();
  }

  /** Changes the settings named in `patch`, in the file and here. */
  async saveSettings(patch: SettingsPatch) {
    if (!this.settings) return;
    const saved = await commands.changeSettings(asJson(patch));
    // Only the changed ones from the answer: something newer may have come in meanwhile.
    const changed = Object.fromEntries(Object.keys(patch).map((k) => [k, saved[k as keyof Settings]]));
    const next: Settings = { ...this.settings, ...changed };
    // A new theme, menu look, language… fades in instead of jumping.
    if (changesLook(this.settings, next)) {
      // Only where the menu sits, how it looks or opens: not every layout setting.
      const a = this.settings.layout,
        b = next.layout;
      const moved = a.navSide !== b.navSide || a.navLook !== b.navLook || a.navMode !== b.navMode;
      await smoothly(() => void this.applySettings(next), { arrive: moved });
      return next;
    }
    return this.applySettings(next);
  }

  /** Settings already saved by the backend (a started game, an imported file). */
  applySettings(next: Settings) {
    this.settings = next;
    i18n.set(next.language);
    themes.sync(next);
    return next;
  }

  logsFor(id: string | null): LogLine[] {
    void this.logVersion;
    return id ? (this.logs.get(id) ?? []) : [];
  }

  async loadLogs(id: string) {
    if (this.logs.has(id)) return;
    const lines = await commands.gameLogs(id).catch(() => []);
    if (!this.logs.has(id)) {
      this.logs.set(id, lines as LogLine[]);
      this.logVersion++;
    }
  }

  async clearLogs(id: string) {
    this.logs.set(id, []);
    this.logVersion++;
    await commands.clearGameLogs(id).catch(() => {});
  }

  isBusy(instanceId: string) {
    return (
      !!this.running[instanceId] ||
      this.tasks.some((x) => x.instanceId === instanceId && x.kind === "launch" && x.status === "running")
    );
  }

  /** Starts an instance; with `into`, straight into one of its worlds or a server. */
  async launch(id: string, into?: Destination) {
    // No account at all: explain before starting anything.
    if (!this.selectedAccount) {
      ui.accountHelp = "auth.noAccount";
      return;
    }
    // Problems the game would only report after a long start: ask first.
    const issues = await commands.checkModHealth(id).catch(() => []);
    if (issues.length) {
      const names = [...new Set(issues.map((i) => i.name))];
      const choice = await dialogs.choose({
        title: t("modHealth.beforeLaunch", { n: issues.length }),
        text: t("modHealth.beforeLaunchText", {
          mods: names.slice(0, 4).join(", ") + (names.length > 4 ? "…" : ""),
        }),
        confirmLabel: t("modHealth.launchAnyway"),
        cancelLabel: t("modHealth.showProblems"),
      });
      if (choice === "cancel") router.go("instance", { id, tab: "content" });
      if (choice !== "confirm") return;
    }
    try {
      if (into?.world) await commands.joinWorld(id, into.world);
      else if (into?.server) await commands.joinServer(id, into.server);
      else await commands.launchInstance(id, null);
    } catch (e) {
      const code = (e as { code?: string })?.code ?? "";
      if (ACCOUNT_HELP.has(code)) ui.accountHelp = code;
      else toasts.error(errorMessage(e));
    }
  }

  async stop(id: string) {
    await commands.stopInstance(id).catch((e) => toasts.error(errorMessage(e)));
  }
}

export const app = new AppStore();

/** Settings whose change the eye sees (themes, the menu, cards, lite mode, language). */
const LOOK_KEYS = [
  "theme",
  "themeFollowSystem",
  "themeLight",
  "themeDark",
  "liteMode",
  "language",
  "layout",
] as const;
/** A patch as it travels to the backend: a value taken back (`undefined`) goes as `null`, or it
 *  would be left out and stay as it was. */
function asJson(patch: SettingsPatch) {
  return JSON.parse(JSON.stringify(patch, (_, v) => (v === undefined ? null : v)));
}

function changesLook(a: Settings, b: Settings) {
  return LOOK_KEYS.some((k) => JSON.stringify(a[k]) !== JSON.stringify(b[k]));
}
