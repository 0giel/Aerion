// The Start page's state, shared by its looks: the last places, and which one is chosen. It is
// kept while the launcher runs, so coming back to the page shows the same choice at once.
import { app } from "../../stores/app.svelte";
import { places } from "../../stores/places.svelte";
import { firstTarget, instanceTargets, recentTargets, type Target } from "./targets";

/** As many places or cards as the biggest of the looks shows. */
const MAX = 8;

class Start {
  private chosenKey = $state<string | null>(null);

  readonly recent = $derived(recentTargets(app.instances, places.all, MAX));
  readonly instances = $derived(instanceTargets(app.instances));
  /** The instances shown as cards: every favourite, and the last played ones in the room left. */
  readonly cards = $derived(
    this.instances.slice(0, Math.max(MAX, app.instances.filter((i) => i.favorite).length)),
  );
  /** What Play starts; null without any instance. */
  readonly chosen = $derived<Target | null>(
    [...this.recent, ...this.instances].find((x) => x.key === this.chosenKey) ??
      firstTarget(this.recent, app.lastInstance),
  );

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

  /** The game by itself, up to its title screen, whatever place is shown. */
  playInstance(target: Target) {
    this.choose(target);
    void app.launch(target.instance.id);
  }

  /** The picture behind a target; `small` for a card. */
  picture(target: Target | null, small = false): string | undefined {
    return target ? places.picture(target.instance, target.place, small) : undefined;
  }
}

export const start = new Start();
