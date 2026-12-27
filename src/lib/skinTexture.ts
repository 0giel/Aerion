// Reading a skin's texture, shared by the flat pictures of it (SkinFace, SkinBody).

/** Old skins are half as tall: one arm and one leg for both sides, no layers but the hat. */
export function isOldSkin(img: HTMLImageElement): boolean {
  return img.naturalHeight === img.naturalWidth / 2;
}

/** Old 64×32 skins often fill the hat layer with an opaque colour; the game hides it then. */
export function hatShown(img: HTMLImageElement): boolean {
  if (!isOldSkin(img)) return true;
  try {
    const c = document.createElement("canvas");
    c.width = c.height = 8;
    const x = c.getContext("2d");
    if (!x) return false;
    x.drawImage(img, 40, 8, 8, 8, 0, 0, 8, 8);
    const px = x.getImageData(0, 0, 8, 8).data;
    for (let i = 3; i < px.length; i += 4) if (px[i] < 128) return true;
    return false;
  } catch {
    return false;
  }
}

/** Whether a skin is made for thin arms: the outer column of the wide arm's back is empty then. */
export function hasThinArms(url: string | undefined): Promise<boolean> {
  return new Promise((tell) => {
    if (!url) return tell(false);
    const img = new Image();
    // Without this the canvas can't be read.
    img.crossOrigin = "anonymous";
    img.onerror = () => tell(false);
    img.onload = () => {
      if (isOldSkin(img)) return tell(false);
      const x = document.createElement("canvas").getContext("2d");
      const k = img.naturalWidth / 64;
      try {
        x!.drawImage(img, 54 * k, 24 * k, 1, 1, 0, 0, 1, 1);
        tell(x!.getImageData(0, 0, 1, 1).data[3] === 0);
      } catch {
        tell(false);
      }
    };
    img.src = url;
  });
}

/** A piece of the skin seen from the front: where it is in the texture, its size, where it goes. */
export interface SkinPart {
  from: [x: number, y: number];
  size: [w: number, h: number];
  to: [x: number, y: number];
  /** Drawn mirrored (old skins use the right limb for the left one too). */
  flip?: boolean;
}

/** The whole player from the front on a 16×32 picture, in drawing order (outer layers last). */
export function frontParts(slim: boolean, old: boolean, hat: boolean): SkinPart[] {
  const arm = slim ? 3 : 4;
  const limb = (from: [number, number], w: number, to: [number, number], flip = false): SkinPart => ({
    from,
    size: [w, 12],
    to,
    flip,
  });
  const parts: SkinPart[] = [
    { from: [8, 8], size: [8, 8], to: [4, 0] },
    { from: [20, 20], size: [8, 12], to: [4, 8] },
    limb([44, 20], arm, [4 - arm, 8]),
    limb([4, 20], 4, [4, 20]),
    old ? limb([44, 20], arm, [12, 8], true) : limb([36, 52], arm, [12, 8]),
    old ? limb([4, 20], 4, [8, 20], true) : limb([20, 52], 4, [8, 20]),
  ];
  if (!old)
    parts.push(
      { from: [20, 36], size: [8, 12], to: [4, 8] },
      limb([44, 36], arm, [4 - arm, 8]),
      limb([4, 36], 4, [4, 20]),
      limb([52, 52], arm, [12, 8]),
      limb([4, 52], 4, [8, 20]),
    );
  if (hat) parts.push({ from: [40, 8], size: [8, 8], to: [4, 0] });
  return parts;
}
