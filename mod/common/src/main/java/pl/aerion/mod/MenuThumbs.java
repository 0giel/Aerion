package pl.aerion.mod;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/** Small previews of the pictures offered as the menu's background, read off the game's thread. */
final class MenuThumbs {
	private static final int W = 96, H = 54;
	private static final int[] NONE = new int[0];

	private final Map<Path, int[]> read = new ConcurrentHashMap<>();
	private final Map<Path, Identifier> made = new HashMap<>();
	private ExecutorService reader;

	/** Draws the picture's preview, or nothing while it is being read. */
	void draw(Gfx g, Path p, int x, int y, int w, int h) {
		Identifier id = made.get(p);
		if (id == null) {
			int[] px = read.get(p);
			if (px == null) {
				ask(p);
				return;
			}
			if (px.length == 0) return;
			id = Identifier.fromNamespaceAndPath("aerion", "menu_thumb/" + made.size());
			Textures.registerSmooth(id, W, H, px);
			made.put(p, id);
			read.put(p, NONE);
		}
		g.texture(id, x, y, w, h, W, H, 0xFFFFFFFF);
	}

	private void ask(Path p) {
		read.put(p, NONE);
		if (reader == null) {
			reader = Executors.newSingleThreadExecutor(r -> {
				Thread t = new Thread(r, "Aerion menu previews");
				t.setDaemon(true);
				return t;
			});
		}
		reader.execute(() -> {
			try {
				BufferedImage img = ImageIO.read(p.toFile());
				if (img == null) return;
				// Filled and cut to the preview's shape, as the background itself is.
				BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
				double k = Math.max((double) W / img.getWidth(), (double) H / img.getHeight());
				int dw = (int) Math.ceil(img.getWidth() * k), dh = (int) Math.ceil(img.getHeight() * k);
				java.awt.Graphics2D g = out.createGraphics();
				g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.drawImage(img, (W - dw) / 2, (H - dh) / 2, dw, dh, null);
				g.dispose();
				int[] px = out.getRGB(0, 0, W, H, null, 0, W);
				for (int i = 0; i < px.length; i++) px[i] |= 0xFF000000;
				read.put(p, px);
			} catch (Exception e) {
				AerionClient.warnOnce("menu-thumb", e);
			}
		});
	}

	void close() {
		if (reader != null) reader.shutdownNow();
		for (Identifier id : made.values()) Textures.release(id);
		made.clear();
		read.clear();
	}
}
