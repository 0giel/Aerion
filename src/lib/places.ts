// Which picture stands for a place (a world or a server) or an instance.
import type { Instance } from "./api";
import type { Place, RecentPlaces, View } from "./bindings";

/** Sizes go up in steps, so that a slightly bigger window doesn't need another copy. */
const FILL_STEP = 320;

/** The size a picture needs to fill a window this big. */
export function fillSize(width: number, height: number): string {
  const up = (px: number) => Math.max(1, Math.ceil(px / FILL_STEP)) * FILL_STEP;
  return `${up(width)}x${up(height)}`;
}

export type Picture = { banner: string } | { view: View };

/** Whether a place is the server with this host; its address may have a port. */
export const isServer = (place: Place, host: string) =>
  place.kind === "server" && place.key.replace(/:\d+$/, "").toLowerCase() === host.toLowerCase();

/** A place: how it looked last. Else the player's own choice for the instance, how its newest place
 *  looked, or the best picture there is of the instance. */
export function pictureOf(inst: Instance, place: Place | null, found: RecentPlaces): Picture | null {
  if (place?.view) return { view: place.view };
  if (inst.banner) return { banner: inst.banner };
  const newest = place ? null : found.places.find((p) => p.instanceId === inst.id && p.view)?.view;
  const view = newest ?? found.views[inst.id];
  return view ? { view } : null;
}
