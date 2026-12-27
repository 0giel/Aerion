/** The page's `rem` in pixels: it follows the size of the interface and of the letters. */
export const remPx = () => parseFloat(getComputedStyle(document.documentElement).fontSize);
