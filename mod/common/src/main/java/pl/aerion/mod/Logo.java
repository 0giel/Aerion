package pl.aerion.mod;

import java.io.InputStream;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * The Aerion logo where the Minecraft logo would be: two white images rendered from the launcher's
 * glyph and the Inter typeface (cube + wordmark, and the sparkle), tinted with the theme and drawn
 * with linear filtering so they stay smooth at every GUI scale.
 */
public final class Logo {
	private Logo() {}

	private static final Identifier MAIN = Identifier.fromNamespaceAndPath("aerion", "logo_main");
	private static final Identifier SPARK = Identifier.fromNamespaceAndPath("aerion", "logo_spark");
	private static final int TEX_W = 640;
	private static final int TEX_H = 144;
	private static boolean loaded;
	private static boolean failed;

	// Without Fabric API mod assets are not part of the game's resources, so the images are
	// read from the mod's jar and registered by hand once.
	private static boolean ensureLoaded() {
		if (loaded || failed) return loaded;
		try {
			register(MAIN, "/assets/aerion/textures/gui/logo_main.png");
			register(SPARK, "/assets/aerion/textures/gui/logo_spark.png");
			loaded = true;
		} catch (Exception e) {
			failed = true;
			AerionClient.LOG.warn("Aerion UI: can't load the logo, keeping Minecraft's: {}", e.toString());
		}
		return loaded;
	}

	private static void register(Identifier id, String path) throws Exception {
		try (InputStream in = Logo.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("missing " + path);
			Textures.registerSmooth(id, in);
		}
	}

	/** Draw the logo centred in the Minecraft logo's 256×44 box at `top`; false if unavailable. */
	public static boolean draw(Gfx g, Theme t, int screenWidth, int top, float alpha) {
		int w = width(40);
		return draw(g, t, new int[] {(screenWidth - w) / 2, top + 2, w, 40}, alpha);
	}

	/** The title screen's logo in `box` (x, y, width, height); false if unavailable. */
	public static boolean draw(Gfx g, Theme t, int[] box, float alpha) {
		if (!ensureLoaded()) return false;
		int a = Math.round(alpha * 255), x = box[0], y = box[1], w = box[2], h = box[3];
		int ink = Colors.mix(0xFFFFFFFF, t.accent, 0.12f) & 0xFFFFFF;
		// With animations on the logo floats a little, follows the pointer slightly, and the
		// sparkle twinkles.
		boolean motion = Motion.on();
		float time = Motion.seconds();
		int spark = a;
		g.push();
		if (motion) {
			g.translate(Motion.mouseX() * 1.6f, (float) Math.sin(time * 1.1) * 0.9f + Motion.mouseY() * 0.6f);
			spark = Math.round(a * (0.55f + 0.45f * (0.5f + 0.5f * (float) Math.sin(time * 2.4))));
		}
		// A soft shadow, like the game's own title, then the logo and the accent sparkle.
		g.texture(MAIN, x + 1, y + 1, w, h, TEX_W, TEX_H, (a * 45 / 100) << 24);
		g.texture(MAIN, x, y, w, h, TEX_W, TEX_H, (a << 24) | ink);
		g.texture(SPARK, x, y, w, h, TEX_W, TEX_H, (spark << 24) | (t.accent & 0xFFFFFF));
		g.pop();
		return true;
	}

	/** The logo at any height (menu headers). */
	public static void draw(Gfx g, Theme t, int x, int y, int h) {
		if (!ensureLoaded()) return;
		int w = Math.round(h * (float) TEX_W / TEX_H);
		int ink = t != null ? t.text & 0xFFFFFF : 0xFFFFFF;
		int spark = t != null ? t.accent & 0xFFFFFF : 0xFFFFFF;
		// The shadow keeps it readable over a bright world.
		g.texture(MAIN, x + 1, y + 1, w, h, TEX_W, TEX_H, 0x70000000);
		g.texture(MAIN, x, y, w, h, TEX_W, TEX_H, 0xFF000000 | ink);
		g.texture(SPARK, x, y, w, h, TEX_W, TEX_H, 0xFF000000 | spark);
	}

	public static int width(int h) {
		return Math.round(h * (float) TEX_W / TEX_H);
	}
}
