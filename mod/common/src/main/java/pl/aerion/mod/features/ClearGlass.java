package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * Clear glass: the streaks inside glass blocks and panes are taken out, so only the frame is
 * left (or nothing, without it); stained glass becomes one even colour. The game's own textures
 * are changed into the effects pack (see Effects), so other resource packs below it still work.
 */
public final class ClearGlass {
	private ClearGlass() {}

	private static final String[] COLOURS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
		"purple", "blue", "brown", "green", "red", "black"};

	private static JsonObject on() {
		return AerionClient.featureOn("clearGlass");
	}

	// --- joined frames ---------------------------------------------------------------------------
	/** Set every tick, read from the threads that build chunks. */
	private static volatile boolean joined, joinedStained;
	private static boolean canJoin;

	/** The glass models can be wrapped (Fabric API is there); without it frames can't be joined. */
	public static void joinable() {
		canJoin = true;
	}

	public static boolean canJoin() {
		return canJoin;
	}

	/** Every tick: chunks are built again when joining is switched. */
	static void sync() {
		JsonObject f = on();
		boolean join = canJoin && f != null && HudConfig.flag(f, "frame", true) && HudConfig.flag(f, "join", false), stained = join && HudConfig.flag(f, "stained", true);
		if (join == joined && stained == joinedStained) return;
		joined = join;
		joinedStained = stained;
		Game.rebuildChunks();
	}

	/** Whether this glass block's frames are joined now. */
	public static boolean joins(boolean stained) {
		return stained ? joinedStained : joined;
	}

	/** 0 for blocks that aren't glass with a frame, 1 for plain glass and panes, 2 for stained ones. */
	public static int kind(BlockState state) {
		String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		if (id.equals("minecraft:glass") || id.equals("minecraft:glass_pane")) return 1;
		return id.startsWith("minecraft:") && (id.endsWith("_stained_glass") || id.endsWith("_stained_glass_pane")) ? 2 : 0;
	}

	/** What the glass textures look like now ("" for the game's own), to see when it changes. */
	static String key() {
		JsonObject f = on();
		if (f == null) return "";
		return (HudConfig.flag(f, "frame", true) ? "f" : "-") + (HudConfig.flag(f, "stained", true) ? "s" : "-");
	}

	/** Writes (or removes) the changed glass textures in the pack folder. */
	static void write(Path root) throws Exception {
		JsonObject f = on();
		Path dir = root.resolve("assets/minecraft/textures/block");
		boolean frame = f != null && HudConfig.flag(f, "frame", true), stained = f != null && HudConfig.flag(f, "stained", true);
		one(dir, "glass", f != null, frame, false);
		for (String c : COLOURS) one(dir, c + "_stained_glass", f != null && stained, frame, true);
	}

	private static void one(Path dir, String name, boolean on, boolean frame, boolean even) throws Exception {
		Path png = dir.resolve(name + ".png");
		if (!on) {
			Files.deleteIfExists(png);
			return;
		}
		BufferedImage in;
		try (InputStream s = Game.vanillaResource(Identifier.withDefaultNamespace("textures/block/" + name + ".png"))) {
			if (s == null) return;
			in = ImageIO.read(s);
		}
		if (in == null) return;
		int w = in.getWidth(), h = in.getHeight(), edge = Math.max(1, w / 16);
		// Stained glass: the inside's average colour and opacity, so it keeps its tint.
		long r = 0, g = 0, b = 0, a = 0, n = 0;
		for (int y = edge; y < h - edge; y++) {
			for (int x = edge; x < w - edge; x++) {
				int p = in.getRGB(x, y);
				int pa = p >>> 24;
				r += ((p >> 16) & 0xFF) * pa;
				g += ((p >> 8) & 0xFF) * pa;
				b += (p & 0xFF) * pa;
				a += pa;
				n++;
			}
		}
		int fill = 0;
		if (even && a > 0) fill = (int) Math.min(255, a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				boolean border = x < edge || y < edge || x >= w - edge || y >= h - edge;
				out.setRGB(x, y, border ? (frame ? in.getRGB(x, y) : fill) : fill);
			}
		}
		Files.createDirectories(dir);
		ImageIO.write(out, "png", png.toFile());
	}
}
