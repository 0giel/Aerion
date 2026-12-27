package pl.aerion.mod.title;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Textures;

/**
 * The pictures on the title screen's cards, made off the game's thread at just the size they are shown: cut to the
 * card's shape with its round corners, and darker at the bottom where its text goes.
 */
final class CardPictures {
	private CardPictures() {}

	private static final int KEEP = 16;
	private static final int[] NONE = new int[0];

	private static final class Made {
		Identifier id;
		long used;
	}

	/** Pixels that are done, by picture and size; {@link #NONE} while they are being made or when there are none. */
	private static final Map<String, int[]> PIXELS = new ConcurrentHashMap<>();
	private static final Map<String, Made> MADE = new HashMap<>();
	private static int count;

	/** Whether there is a picture for it at all (it may still be on its way). */
	static boolean coming(RecentPlay.Entry e) {
		return e.shot() != null || e.icon() != null;
	}

	/** The picture for a card this many screen pixels large, or null while there is none. */
	static Identifier of(RecentPlay.Entry e, int w, int h, int radius, boolean dark) {
		if (!coming(e) || w <= 0 || h <= 0) return null;
		String key = e.pictureKey() + " " + w + "x" + h + " " + radius + dark;
		Made made = MADE.get(key);
		long now = System.currentTimeMillis();
		if (made == null) {
			int[] px = PIXELS.get(key);
			if (px == null) {
				PIXELS.put(key, NONE);
				RecentPlay.READER.execute(() -> {
					try {
						BufferedImage from = e.shot() != null ? ImageIO.read(e.shot().toFile()) : ImageIO.read(new ByteArrayInputStream(e.icon()));
						if (from != null) PIXELS.put(key, make(from, w, h, radius, dark, e.shot() == null && e.server()));
					} catch (Exception ex) {
						AerionClient.warnOnce("card-picture", ex);
					}
				});
				return null;
			}
			if (px.length == 0) return null;
			made = new Made();
			made.id = Identifier.fromNamespaceAndPath("aerion", "card/" + count++);
			Textures.registerSmooth(made.id, w, h, px);
			PIXELS.remove(key);
			MADE.put(key, made);
			// Those of a window's earlier sizes go.
			if (MADE.size() > KEEP) MADE.values().removeIf(old -> {
				if (old.used == 0 || now - old.used < 2_000) return false;
				Textures.release(old.id);
				return true;
			});
		}
		made.used = now;
		return made.id;
	}

	/** A small `emblem` (a server's icon) stands in the middle, on its own colours blurred; other pictures fill the card. */
	static int[] make(BufferedImage from, int w, int h, int radius, boolean dark, boolean emblem) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		if (emblem) {
			BufferedImage few = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
			Graphics2D f = few.createGraphics();
			f.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			f.drawImage(from, 0, 0, 3, 3, null);
			f.dispose();
			g.drawImage(few, 0, 0, w, h, null);
			g.setColor(new java.awt.Color(0, 0, 0, 90));
			g.fillRect(0, 0, w, h);
			int size = Math.min(w, h) * (dark ? 46 : 80) / 100;
			g.drawImage(from, (w - size) / 2, (dark ? h * 38 / 100 : h / 2) - size / 2, size, size, null);
		} else {
			double k = Math.max((double) w / from.getWidth(), (double) h / from.getHeight());
			int dw = (int) Math.ceil(from.getWidth() * k), dh = (int) Math.ceil(from.getHeight() * k);
			g.drawImage(Shrink.halved(from, dw, dh), (w - dw) / 2, (h - dh) / 2, dw, dh, null);
		}
		if (dark) {
			g.setPaint(new java.awt.GradientPaint(0, h * 0.5f, new java.awt.Color(0, 0, 0, 0), 0, h, new java.awt.Color(0, 0, 0, 215)));
			g.fillRect(0, 0, w, h);
		}
		if (radius > 0) {
			BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
			Graphics2D m = mask.createGraphics();
			m.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			m.fill(new RoundRectangle2D.Float(0, 0, w, h, 2f * radius, 2f * radius));
			m.dispose();
			g.setComposite(java.awt.AlphaComposite.DstIn);
			g.drawImage(mask, 0, 0, null);
		}
		g.dispose();
		return out.getRGB(0, 0, w, h, null, 0, w);
	}
}
