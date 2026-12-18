package pl.aerion.mod;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Textures;

/**
 * Inventories, chests, furnaces, the crafting table and the rest in the theme's colours, with a
 * look of their own (hud.json "features.inventory"): the panel's and the slots' colour and
 * opacity (clear slots show the world through), and the style of the edges.
 *
 * <p>The game draws every container from a grey picture: panel #C6C6C6, slots #8B8B8B, a white
 * edge, two dark edges and black. The picture is read from the game's resources, every grey is
 * mapped to the chosen colours along that ramp (colours stay as they are), and the result
 * replaces the picture while the screen is drawn. Titles the game writes in dark grey follow the
 * panel's brightness.
 */
public final class Containers {
	private Containers() {}

	private static final int[] RAMP = {0x00, 0x37, 0x55, 0x8B, 0xC6, 0xFF};
	private static final int PANEL_GREY = 0xC6;
	private static final int VANILLA_TITLE = 0xFF404040;

	/** What the inventory looks like now; colours are ARGB. */
	private record Look(String key, int[] ramp, int tab, int text) {}

	private record Made(String key, Identifier id) {}

	private static final Map<String, Made> MADE = new HashMap<>();
	private static final Set<String> FAILED = new HashSet<>();
	private static int serial;
	/** Replaced pictures are released a moment later: the frame being drawn may still use them. */
	private record Retired(Identifier id, long at) {}

	private static final java.util.List<Retired> RETIRED = new java.util.ArrayList<>();

	private static Look look;
	private static long lookAt;
	private static Theme lookTheme;

	private static boolean inContainer() {
		return Game.screen() instanceof AbstractContainerScreen<?>;
	}

	private static final int[] VANILLA_RAMP = {0xFF000000, 0xFF373737, 0xFF555555, 0xFF8B8B8B, 0xFFC6C6C6, 0xFFFFFFFF};

	/**
	 * For the preview in the Aerion menu: the inventory's colours now, darkest to lightest (black
	 * edge, two dark edges, slot, panel, light edge), the game's greys when its own look is used.
	 */
	public static int[] previewRamp() {
		Look l = look();
		return l == null ? VANILLA_RAMP : l.ramp;
	}

	/** The title's colour in the preview. */
	public static int previewText() {
		Look l = look();
		return l == null ? VANILLA_TITLE : l.text;
	}

	/** The current look, or null for the game's own (theme colours off or the feature off). */
	private static Look look() {
		Theme t = AerionClient.colors();
		if (t == null) return null;
		long now = System.currentTimeMillis();
		// Settings are read a few times a second, not on every picture.
		if (t == lookTheme && now - lookAt < 250) return look;
		lookTheme = t;
		lookAt = now;
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg == null ? null : cfg.feature("inventory");
		look = f != null && !HudConfig.bool(f, "enabled", true) ? null : make(t, f);
		return look;
	}

	private static Look make(Theme t, JsonObject f) {
		String panelOpt = f == null ? "theme" : HudConfig.opt(f, "panel", "theme");
		String slotOpt = f == null ? "theme" : HudConfig.opt(f, "slotColor", "theme");
		int panelA = f == null ? 100 : clamp(HudConfig.number(f, "panelOpacity", 100), 10, 100);
		int slotA = f == null ? 100 : clamp(HudConfig.number(f, "slotOpacity", 100), 0, 100);
		String edges = f == null ? "bevel" : HudConfig.opt(f, "edges", "bevel");

		int themed = themed(t);
		// Chroma: the hue goes round, in steps, so the pictures are made again a few times a second.
		float[] wheel = Colors.toHsv(Chroma.color(0f, Chroma.DEFAULT_SPEED));
		float hue = Math.round(wheel[0] * 36f) / 36f;
		int panel = switch (panelOpt) {
			case "theme" -> themed;
			case Chroma.VALUE -> Colors.hsv(hue, 0.8f, t.light ? 0.9f : 0.62f);
			case "accent" -> {
				float[] hsv = Colors.toHsv(t.accent);
				yield Colors.hsv(hsv[0], hsv[1], Math.min(hsv[2], 0.85f));
			}
			default -> Theme.color(panelOpt, themed);
		} | 0xFF000000;
		boolean pale = luminance(panel) > 0.5f;
		int slot = switch (slotOpt) {
			case Chroma.VALUE -> Colors.hsv((hue + 0.08f) % 1f, 0.8f, 0.4f);
			// A vivid panel needs clearly darker slots; a pale grey one only a shade.
			case "theme" -> Colors.mix(panel, 0xFF000000, pale && Colors.toHsv(panel)[1] < 0.4f ? 0.14f : 0.36f);
			case "accent" -> {
				float[] hsv = Colors.toHsv(t.accent);
				yield Colors.hsv(hsv[0], hsv[1], Math.min(hsv[2], pale ? 0.8f : 0.3f));
			}
			default -> Theme.color(slotOpt, Colors.mix(panel, 0xFF000000, 0.3f));
		} | 0xFF000000;

		int hi, d1, d2, out;
		switch (edges) {
			case "flat" -> {
				hi = Colors.mix(panel, 0xFFFFFFFF, 0.08f);
				d1 = d2 = Colors.mix(panel, 0xFF000000, 0.30f);
				out = Colors.mix(panel, 0xFF000000, 0.55f);
			}
			case "glow" -> {
				hi = Colors.mix(panel, t.accent | 0xFF000000, 0.85f);
				d1 = Colors.mix(panel, t.accent | 0xFF000000, 0.6f);
				d2 = Colors.mix(panel, t.accent | 0xFF000000, 0.4f);
				out = Colors.mix(panel, t.accent | 0xFF000000, 0.22f);
			}
			default -> {
				hi = Colors.mix(panel, 0xFFFFFFFF, 0.30f);
				d1 = Colors.mix(panel, 0xFF000000, 0.42f);
				d2 = Colors.mix(panel, 0xFF000000, 0.60f);
				out = Colors.mix(panel, 0xFF000000, 0.85f);
			}
		}
		int[] ramp = {
			out | 0xFF000000, d2 | 0xFF000000, d1 | 0xFF000000,
			Colors.alpha(slot, slotA * 255 / 100), Colors.alpha(panel, panelA * 255 / 100), hi | 0xFF000000
		};
		int tab = 0xFF000000 | channel(panel, 16) << 16 | channel(panel, 8) << 8 | channel(panel, 0);
		int text = pale ? VANILLA_TITLE : t.light ? 0xFFF2F2F2 : t.text;
		String key = panelOpt + "|" + slotOpt + "|" + panelA + "|" + slotA + "|" + edges + "|" + Integer.toHexString(panel) + "|" + Integer.toHexString(slot) + "|" + Integer.toHexString(t.accent);
		return new Look(key, ramp, tab, text);
	}

	/** The panel colour the theme gives: clearly its accent's colour, a little deeper so items stand out. */
	private static int themed(Theme t) {
		float[] hsv = Colors.toHsv(t.accent);
		return t.light
				? Colors.hsv(hsv[0], Math.min(0.4f, hsv[1] * 0.5f), 0.95f)
				: Colors.hsv(hsv[0], Math.min(0.85f, hsv[1] * 0.92f), 0.66f);
	}

	private static int channel(int argb, int shift) {
		return Math.min(255, ((argb >> shift) & 0xFF) * 255 / PANEL_GREY);
	}

	private static float luminance(int c) {
		return (0.299f * ((c >> 16) & 0xFF) + 0.587f * ((c >> 8) & 0xFF) + 0.114f * (c & 0xFF)) / 255f;
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	/** True for the pictures of container panels (inventory, chest, furnace, creative tabs, the recipe book...). */
	private static boolean isPanel(Identifier id) {
		if (id == null) return false;
		String p = id.getPath();
		return p.startsWith("textures/gui/container/") || p.startsWith("textures/gui/sprites/container/") || p.equals("textures/gui/recipe_book.png")
				|| p.startsWith("textures/gui/sprites/recipe_book/");
	}

	/** Sprites drawn over a panel from the panel's own greys: the furnaces' arrow and flame, the
	 *  brewing stand's arrow and bubbles, the villager's trade arrow, the crossed-out arrow of the
	 *  anvil, grindstone, smithing and cartography tables, and the recipe book's tabs, recipe tiles
	 *  and page arrows (their highlighted and red ones keep their colours: only greys change). */
	private static boolean isPanelSprite(String path) {
		if (path.startsWith("recipe_book/")) return RECIPE_BOOK.contains(path.substring("recipe_book/".length()));
		return path.startsWith("container/")
				&& (path.endsWith("/burn_progress")
						|| path.endsWith("/lit_progress")
						|| path.endsWith("/brew_progress")
						|| path.endsWith("/bubbles")
						|| path.endsWith("/trade_arrow")
						|| path.endsWith("/error"));
	}

	/** The recipe book's sprites drawn at their own size (the nine-sliced recipe overlay is not). */
	private static final Set<String> RECIPE_BOOK = Set.of("tab", "tab_selected", "slot_craftable", "slot_many_craftable", "slot_uncraftable", "slot_many_uncraftable", "page_backward", "page_forward",
			"crafting_overlay", "furnace_overlay", "filter_disabled", "furnace_filter_disabled", "button");

	/**
	 * The recoloured picture of a panel sprite, to be drawn as an ordinary texture instead of the
	 * game's grey one, or null to let the game draw its own.
	 */
	public static Identifier spriteTexture(Identifier sprite) {
		Identifier look = GameLook.sprite(sprite);
		if (look != null) return look;
		if (sprite == null || !isPanelSprite(sprite.getPath())) return null;
		Identifier png = Identifier.fromNamespaceAndPath(
				sprite.getNamespace(), "textures/gui/sprites/" + sprite.getPath() + ".png");
		Identifier made = texture(png);
		return made == png ? null : made;
	}

	/** The picture to draw instead of the game's `id`: the same one recoloured, or `id` itself. */
	public static Identifier texture(Identifier id) {
		if (!isPanel(id)) return id;
		Look l = look();
		if (l == null || !inContainer()) return id;
		String path = id.toString();
		if (FAILED.contains(path)) return id;
		if (!RETIRED.isEmpty()) {
			long now = System.currentTimeMillis();
			RETIRED.removeIf(r -> {
				if (now - r.at < 2000) return false;
				Textures.release(r.id);
				return true;
			});
		}
		Made m = MADE.get(path);
		if (m != null && m.key.equals(l.key)) return m.id;
		try {
			Identifier made = Identifier.fromNamespaceAndPath("aerion", "inv" + (++serial) + "/" + id.getPath());
			Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
			if (res.isEmpty()) throw new IllegalStateException("missing");
			BufferedImage img;
			try (InputStream in = res.get().open()) {
				img = ImageIO.read(in);
			}
			if (img == null) throw new IllegalStateException("not an image");
			int w = img.getWidth(), h = img.getHeight();
			int[] px = pixels(img);
			for (int i = 0; i < px.length; i++) px[i] = remap(px[i], l.ramp);
			Textures.registerPixels(made, w, h, px);
			if (m != null) RETIRED.add(new Retired(m.id, System.currentTimeMillis()));
			MADE.put(path, new Made(l.key, made));
			return made;
		} catch (Exception | LinkageError e) {
			FAILED.add(path);
			AerionClient.LOG.warn("Aerion UI: can't recolour {}: {}", id, e.toString());
			return id;
		}
	}

	/**
	 * The picture's pixels as ARGB. Greyscale PNGs (the furnace's progress arrow is one) are read
	 * from their raw samples: Java converts a grey colour space on the way to RGB and would return
	 * #C6 as about #E5, which then lands on the wrong colour of the ramp.
	 */
	private static int[] pixels(BufferedImage img) {
		int w = img.getWidth(), h = img.getHeight();
		java.awt.image.ColorModel cm = img.getColorModel();
		if (cm.getColorSpace().getType() != java.awt.color.ColorSpace.TYPE_GRAY) {
			return img.getRGB(0, 0, w, h, null, 0, w);
		}
		java.awt.image.Raster raster = img.getRaster();
		int bands = raster.getNumBands();
		int max = (1 << cm.getComponentSize(0)) - 1;
		int[] sample = new int[bands];
		int[] px = new int[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				raster.getPixel(x, y, sample);
				int g = sample[0] * 255 / max;
				int a = bands > 1 ? sample[1] * 255 / max : 255;
				px[y * w + x] = a << 24 | g << 16 | g << 8 | g;
			}
		}
		return px;
	}

	/** Greys go along the ramp (vanilla anchor → new colour); anything with a colour is left alone. */
	private static int remap(int argb, int[] ramp) {
		int a = argb >>> 24;
		if (a == 0) return argb;
		int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
		if (Math.abs(r - g) > 2 || Math.abs(g - b) > 2) return argb;
		int v = (r + g + b) / 3;
		int i = 0;
		while (i < RAMP.length - 2 && v > RAMP[i + 1]) i++;
		float t = (v - RAMP[i]) / (float) (RAMP[i + 1] - RAMP[i]);
		int c = Colors.mix(ramp[i], ramp[i + 1], Math.max(0f, Math.min(1f, t)));
		return Colors.alpha(c, ((c >>> 24) * a) / 255);
	}

	/** Sprites that are part of a container's frame (the creative inventory's tabs): the panel's tint. */
	public static int tintSprite(Identifier name, int color) {
		if (color != -1 || name == null || !name.getPath().startsWith("container/creative_inventory/tab_")) return color;
		Look l = look();
		return l == null || !inContainer() ? color : l.tab;
	}

	/** The colour for text the game asks to be dark grey (container titles). */
	public static int text(int color) {
		if (color != VANILLA_TITLE) return color;
		Look l = look();
		return l == null || !inContainer() ? color : l.text;
	}
}
