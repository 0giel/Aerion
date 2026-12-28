// The worlds and servers played last in every instance, and the pictures of them that the Aerion
// mod takes. The Start page and the Instances page show them; they are kept while the launcher
// runs, so both open at once.
import { untrack } from "svelte";
import { bannerUrl, commands, viewUrl, type Instance } from "../api";
import type { Place, RecentPlaces } from "../bindings";
import { pictureOf } from "../places";
import { app } from "./app.svelte";
import { windowFill } from "./windowFill.svelte";

class Places {
  private found = $state.raw<RecentPlaces>({ places: [], views: {} });
  /** They were read at least once: before that nothing is known about the last one. */
  loaded = $state(false);

  /** Of all instances, the newest first. */
  get all(): Place[] {
    return this.found.places;
  }

  /** Of one instance, the newest first. */
  of(id: string): Place[] {
    return this.found.places.filter((p) => p.instanceId === id);
  }

  async load() {
    this.found = await commands.recentPlaces().catch(() => this.found);
    this.loaded = true;
  }

  /** The picture of a place, or of an instance by itself: `small` for a card, or the size it has to
   *  fill (`fillSize`); without it, the window's. */
  picture(inst: Instance, place: Place | null, small: boolean | string = false): string | undefined {
    const found = pictureOf(inst, place, this.found);
    if (!found) return undefined;
    if ("banner" in found) return bannerUrl(inst.id, found.banner);
    if (small === true) return viewUrl(inst.id, found.view, "card");
    return viewUrl(inst.id, found.view, { fill: small || windowFill.size });
  }
}

export const places = new Places();

/** For a page that shows them (call it while the page is set up): reads them now, and again when
 *  a game ends (the player was somewhere new) or the instances change. */
export function followPlaces(ongameend?: () => void) {
  const running = $derived(Object.keys(app.running).length);
  let before = 0;
  $effect(() => {
    const now = running;
    void app.instances;
    untrack(() => {
      if (now < before) ongameend?.();
      before = now;
      void places.load();
    });
  });
}
