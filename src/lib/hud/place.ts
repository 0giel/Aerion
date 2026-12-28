// Where HUD modules stand on the game's picture. Pure sums, the same as the mod does (`Hud.place`).

/** How close to a line a dragged module jumps to it, in pixels. */
export const SNAP = 6;

/** `pos` moved to the nearest line by the box's start, middle or end; the line is null when none is
 *  close enough. */
export function snap(pos: number, size: number, lines: number[]): [pos: number, line: number | null] {
  let best = SNAP + 1;
  let result = pos;
  let found: number | null = null;
  for (const line of lines) {
    for (const off of [0, size / 2, size]) {
      const d = line - (pos + off);
      if (Math.abs(d) >= best) continue;
      best = Math.abs(d);
      result = pos + d;
      found = line;
    }
  }
  return [result, found];
}

/** A position in pixels as the share (0–1000) of the free room that hud.json keeps. */
export const share = (pos: number, room: number) =>
  Math.round(Math.min(1, Math.max(0, pos / Math.max(1, room))) * 1000);

export interface Rect {
  x: number;
  y: number;
  w: number;
  h: number;
}

/** What a column needs to know about a module. */
export interface Stood {
  /** The module it sits under, if it is in a column. */
  leader: string | null;
  /** Pixels between it and its leader. */
  gap: number;
  /** Where it stands by itself; none while it is switched off (`at`: where it would). */
  rect?: Rect;
  at: { x: number; y: number };
}

/** The deepest column, so that a loop in the file ends. */
export const DEEPEST = 12;

/** The places of the modules that sit in columns; the others stand where they are. */
export function columns(all: Record<string, Stood>, width: number, height: number) {
  interface Box extends Rect {
    shown: boolean;
    align: "left" | "middle" | "right";
    /** Low on the screen a column grows upwards. */
    up: boolean;
  }
  const done: Record<string, Box> = {};
  const out: Record<string, { left: number; top: number }> = {};

  const alone = (m: Stood | undefined): Box => {
    const r = m?.rect ?? { x: m?.at.x ?? 0, y: m?.at.y ?? 0, w: 0, h: 0 };
    const [cx, cy] = [r.x + r.w / 2, r.y + r.h / 2];
    const align = cx > width * 0.6 ? "right" : cx > width * 0.4 ? "middle" : "left";
    return { ...r, shown: !!m?.rect, align, up: cy > (height * 2) / 3 };
  };
  const under = (m: Stood, lead: Box): Box => {
    const { w, h } = m.rect ?? { w: 0, h: 0 };
    // A switched-off module above gives up its room, so the ones below move up.
    const room = lead.shown ? lead.h + m.gap : 0;
    const x = { left: lead.x, middle: lead.x + (lead.w - w) / 2, right: lead.x + lead.w - w }[lead.align];
    const y = lead.up ? lead.y + lead.h - room - h : lead.y + room;
    return {
      x: Math.max(0, Math.min(width - w, x)),
      y: Math.max(0, Math.min(height - h, y)),
      w,
      h,
      shown: !!m.rect,
      align: lead.align,
      up: lead.up,
    };
  };
  const place = (id: string, depth: number): Box => {
    if (done[id]) return done[id];
    const m = all[id];
    const leader = depth < DEEPEST ? m?.leader : null;
    const box = m && leader ? under(m, place(leader, depth + 1)) : alone(m);
    if (leader && m?.rect) out[id] = { left: box.x, top: box.y };
    return (done[id] = box);
  };
  for (const id of Object.keys(all)) if (all[id].rect) place(id, 0);
  return out;
}

/** How wide the game's picture is: as big as fits with the bar under it, next to the settings. */
export function screenWidth(room: { w: number; h: number }, bar: number, side: number, gap: number) {
  return Math.max(0, Math.min(room.w - side - gap, ((room.h - bar - gap) * 16) / 9));
}
