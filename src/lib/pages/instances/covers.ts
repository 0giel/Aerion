// How the covers of the instances are laid out, and what is written on one.
import type { Instance } from "../../api";
import type { Place } from "../../bindings";

/** The gap between covers and the least a cover needs for its text, in rem. */
const GAP = 0.75;
const LEAST = 9.5;
/** A cover is so many times taller than wide. */
const TALLER = 1.62;
/** The tallest a cover gets, in rem and as a share of the window. */
const TALLEST = 44;
const SHARE = 0.5;
/** How much of the next cover shows that the row goes on. */
const PEEK = 0.35;
/** With more instances than this they stand in rows, until the player says otherwise. */
export const MANY = 16;

export interface Room {
  width: number;
  height: number;
  /** The window's height. */
  window: number;
}

/** The size of a cover standing in one row with others; sizes in px, `rem` is the page's. */
export function coverSize(count: number, room: Room, rem: number): { width: number; height: number } {
  const height = Math.max(0, Math.min(room.height, TALLEST * rem, room.window * SHARE));
  const gap = GAP * rem;
  const least = Math.max(LEAST * rem, height / TALLER);
  const fits = Math.max(1, Math.floor((room.width + gap) / (least + gap)));
  // All of them seen: they keep their shape. More: the row shows that it goes on.
  const width = count <= fits ? least : (room.width - fits * gap) / (fits + PEEK);
  return { width: Math.max(width, LEAST * rem), height };
}

/** The big word on a cover. A name that only repeats the game's version says nothing beside that
 *  version: then it is the world played last. */
export function coverTitle(inst: Pick<Instance, "name" | "gameVersion">, last: Place | undefined): string {
  if (!inst.name.includes(inst.gameVersion)) return inst.name;
  return last?.name ?? (inst.name.replace(inst.gameVersion, "").trim() || inst.name);
}
