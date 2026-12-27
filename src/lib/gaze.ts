// Where the player model looks when it follows the cursor: the head turns, and the shoulders a
// little with it. Angles are in degrees; to the right and up is positive.
export interface Aim {
  x: number;
  y: number;
}
export interface Gaze {
  /** The head's turn against the body. */
  yaw: number;
  pitch: number;
  /** The whole body's turn, on top of the way it stands. */
  lean: number;
}

/** Distance (CSS px) of the virtual eye plane: smaller = the head turns sooner. */
const DEPTH = 420;
const HEAD_SIDE = 45;
/** The view looks down on the player, so a head tilted far shows mostly its top and seems to come
 *  off the neck: the tilt stays small both ways. */
const HEAD_UP = 15;
const HEAD_DOWN = 22;
/** The share of the turn that the body takes, and the most it turns. */
const LEAN = 0.25;
const LEAN_MOST = 24;

const between = (v: number, low: number, high: number) => Math.max(low, Math.min(high, v));
const angle = (px: number) => (Math.atan2(px, DEPTH) * 180) / Math.PI;

/** The way from the head to the cursor. */
export function aimAt(cursor: { x: number; y: number }, head: { x: number; y: number }): Aim {
  return { x: angle(cursor.x - head.x), y: angle(head.y - cursor.y) };
}

/** How a model that stands like this (`yaw`, seen from `pitch`) looks there; straight ahead when
 *  there is nothing to look at. One that the player has `turned` by hand keeps its body, and its
 *  head too when it faces away: it would twist its neck. */
export function gaze(aim: Aim | null, yaw: number, pitch: number, turned: boolean): Gaze {
  if (!aim) return { yaw: 0, pitch: 0, lean: 0 };
  // Facing the cursor means undoing the body's own turn and the tilt of the view.
  const way = ((((aim.x - yaw) % 360) + 540) % 360) - 180;
  if (turned && Math.abs(way) > 90) return { yaw: 0, pitch: 0, lean: 0 };
  const lean = turned ? 0 : between(way * LEAN, -LEAN_MOST, LEAN_MOST);
  return {
    yaw: between(way - lean, -HEAD_SIDE, HEAD_SIDE),
    pitch: between(aim.y - pitch, -HEAD_DOWN, HEAD_UP),
    lean,
  };
}
