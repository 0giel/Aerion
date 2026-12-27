// What a skin's picture tells: the colour of its clothes (the poster and the cards take it) and a
// key by which the same skin is recognised, whatever file or address it comes from.
import { imgUrl } from "../../api";

/** A hue in degrees and a saturation in percent. */
export interface Tint {
  h: number;
  s: number;
}
export interface Look {
  key: string;
  tint: Tint;
}

/** Until a skin is read, and for a grey one. */
export const PLAIN: Tint = { h: 230, s: 8 };
const [HUES, MAX_SATURATION] = [24, 58];
/** The front of the body and of the legs, both layers, in a skin 64 pixels wide: not the face or the
 *  hands, where most skins have the same colour. */
const CLOTHES: [x: number, y: number, w: number, h: number][] = [
  [20, 20, 8, 12],
  [20, 36, 8, 12],
  [4, 20, 4, 12],
];

function hueOf(r: number, g: number, b: number): { h: number; s: number; v: number } {
  const max = Math.max(r, g, b);
  const d = max - Math.min(r, g, b);
  if (!d) return { h: 0, s: 0, v: max / 255 };
  const h = max === r ? (g - b) / d : max === g ? 2 + (b - r) / d : 4 + (r - g) / d;
  return { h: (h * 60 + 360) % 360, s: d / max, v: max / 255 };
}

/** The strongest colour of the clothes. `px`: RGBA of a picture `width` pixels wide. */
export function tintOf(px: Uint8ClampedArray, width: number): Tint {
  const k = width / 64;
  const weight = new Array<number>(HUES).fill(0);
  let seen = 0;
  for (const [x0, y0, w, h] of CLOTHES)
    for (let y = y0 * k; y < (y0 + h) * k; y++)
      for (let x = x0 * k; x < (x0 + w) * k; x++) {
        const i = (y * width + x) * 4;
        if (i + 3 >= px.length || px[i + 3] < 128) continue;
        const c = hueOf(px[i], px[i + 1], px[i + 2]);
        weight[Math.floor((c.h / 360) * HUES) % HUES] += c.s * c.v;
        seen++;
      }
  const best = weight.indexOf(Math.max(...weight));
  const strength = seen ? weight[best] / seen : 0;
  if (strength < 0.03) return PLAIN;
  return { h: ((best + 0.5) * 360) / HUES, s: Math.min(MAX_SATURATION, Math.round(22 + strength * 140)) };
}

/** The same for the same visible pixels: what lies under a see-through one doesn't count. */
export function keyOf(px: Uint8ClampedArray, width: number): string {
  let hash = 0x811c9dc5;
  for (let i = 0; i < px.length; i += 4)
    for (let c = 0; c < 4; c++) hash = Math.imul(hash ^ (px[i + 3] ? px[i + c] : 0), 0x01000193);
  return `${width}x${px.length / 4 / width}:${(hash >>> 0).toString(16)}`;
}

const known = new Map<string, Promise<Look | null>>();

/** Reads a skin once; null when its picture can't be had. */
export function readLook(url: string): Promise<Look | null> {
  let look = known.get(url);
  if (!look) {
    look = read(url);
    known.set(url, look);
    // No internet now doesn't mean none later.
    void look.then((l) => l ?? known.delete(url));
  }
  return look;
}

function read(url: string): Promise<Look | null> {
  return new Promise((tell) => {
    const img = new Image();
    // Without this the canvas can't be read.
    img.crossOrigin = "anonymous";
    img.onerror = () => tell(null);
    img.onload = () => {
      const canvas = document.createElement("canvas");
      const [w, h] = [(canvas.width = img.naturalWidth), (canvas.height = img.naturalHeight)];
      try {
        const x = canvas.getContext("2d")!;
        x.drawImage(img, 0, 0);
        const px = x.getImageData(0, 0, w, h).data;
        tell({ key: keyOf(px, w), tint: tintOf(px, w) });
      } catch {
        tell(null);
      }
    };
    img.src = imgUrl(url) ?? "";
  });
}
