package pl.aerion.mod.title;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Makes big pictures small without jagged leaves and edges. */
final class Shrink {
	private Shrink() {}

	/** At most `side` pixels long and wide, in its own proportions; a smaller one stays as it is. */
	static BufferedImage within(BufferedImage from, int side) {
		double k = (double) side / Math.max(from.getWidth(), from.getHeight());
		if (k >= 1) return from;
		int w = Math.max(1, (int) Math.round(from.getWidth() * k)), h = Math.max(1, (int) Math.round(from.getHeight() * k));
		return to(halved(from, w, h), w, h);
	}

	/**
	 * Halved for as long as it stays at least `w` x `h`. Scaling reads only a few pixels around each new one, so what
	 * is left for the last step must be less than twice too big, or it skips some.
	 */
	static BufferedImage halved(BufferedImage from, int w, int h) {
		BufferedImage out = from;
		while (out.getWidth() >= 2 * w && out.getHeight() >= 2 * h) out = to(out, out.getWidth() / 2, out.getHeight() / 2);
		return out;
	}

	private static BufferedImage to(BufferedImage from, int w, int h) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(from, 0, 0, w, h, null);
		g.dispose();
		return out;
	}
}
