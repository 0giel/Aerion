// The Start page's state, shared by its looks: the last places, and which one is chosen. It is
// kept while the launcher runs, so coming back to the page shows the same choice at once.
import { bannerUrl, commands, viewUrl } from "../../api";
import type { StartPage } from "../../bindings";
import { app } from "../../stores/app.svelte";
import { firstTarget, instanceTargets, pictureOf, recentTargets, type Target } from "./targets";

/** As many places as the biggest of the looks shows. */
const MAX = 8;

class Start {
  private page = $state.raw<StartPage>({ places: [], views: {} });
  private chosenKey = $state<string | null>(null);
  /** The places were read at least once: before that nothing is known about the last one. */
  loaded = $state(false);

  readonly recent = $derived(recentTargets(app.instances, this.page.places, MAX));
  readonly instances = $derived(instanceTargets(app.instances));
  /** What Play starts; null without any instance. */
  readonly chosen = $derived<Target | null>(
    [...this.recent, ...this.instances].find((x) => x.key === this.chosenKey) ??
      firstTarget(this.recent, app.lastInstance),
  );

  async load() {
    this.page = await commands.startPage().catch(() => this.page);
    this.loaded = true;
  }

  choose(target: Target) {
    this.chosenKey = target.key;
    // The rest of the launcher (menu, tray, shortcuts) means the same instance by "last".
    if (target.instance.id !== app.lastInstance?.id)
      void app.saveSettings({ lastInstance: target.instance.id });
  }

  /** Back to the newest place, e.g. after a game: that is where the player just was. */
  forget() {
    this.chosenKey = null;
  }

  play(target: Target) {
    this.choose(target);
    const { place, instance } = target;
    const into = place && (place.kind === "world" ? { world: place.key } : { server: place.key });
    void app.launch(instance.id, into ?? undefined);
  }

  /** The picture behind a target; `small` for a card. */
  picture(target: Target | null, small = false): string | undefined {
    const found = pictureOf(target, this.page.views);
    if (!found || !target) return undefined;
    const id = target.instance.id;
    return "view" in found ? viewUrl(id, found.view, small) : bannerUrl(id, found.banner);
  }
}

export const start = new Start();
