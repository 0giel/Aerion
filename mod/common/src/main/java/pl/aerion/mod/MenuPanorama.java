package pl.aerion.mod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * The player's own panorama behind the menus: the game's turning cube with the six pictures from
 * `aerion-backgrounds/panoramas/<name>/screenshots` in place of its own.
 */
public final class MenuPanorama {
	private MenuPanorama() {}

	private static final String GAME = "textures/gui/title/background/panorama_";
	/** The panorama the cube was last loaded with; null is the game's. */
	private static volatile Path loaded;
	private static Path found;
	private static String foundFor = "";
	private static long foundAt;
	/** Panoramas already looked through (see {@link #complete}). */
	private static final java.util.Set<Path> WHOLE = java.util.concurrent.ConcurrentHashMap.newKeySet();

	static Path folder() {
		return MenuScene.folder().resolve("panoramas");
	}

	static Path side(Path panorama, int i) {
		return panorama.resolve("screenshots").resolve("panorama_" + i + ".png");
	}

	/** All six pictures are there, whole and of one size; a broken one would stop the game while it draws the menu. */
	static boolean complete(Path dir) {
		if (WHOLE.contains(dir)) {
			for (int i = 0; i < 6; i++) if (!Files.isRegularFile(side(dir, i))) return false;
			return true;
		}
		int size = 0;
		for (int i = 0; i < 6; i++) {
			int s = square(side(dir, i));
			if (s == 0 || (size != 0 && s != size)) return false;
			size = s;
		}
		WHOLE.add(dir);
		return true;
	}

	/** The side of a square PNG that is written to its end, else 0. */
	private static int square(Path p) {
		if (!Files.isRegularFile(p)) return 0;
		try (var f = new java.io.RandomAccessFile(p.toFile(), "r")) {
			if (f.length() < 45 || f.readLong() != 0x89504E470D0A1A0AL) return 0;
			f.seek(16);
			int w = f.readInt(), h = f.readInt();
			f.seek(f.length() - 8);
			return w == h && w > 0 && w <= 4096 && f.readInt() == 0x49454E44 ? w : 0;
		} catch (java.io.IOException e) {
			return 0;
		}
	}

	/** Panoramas to choose from, the newest first (their names are dates). */
	public static List<Path> all() {
		List<Path> out = new ArrayList<>();
		if (!Files.isDirectory(folder())) return out;
		try (var dirs = Files.list(folder())) {
			dirs.filter(MenuPanorama::complete).forEach(out::add);
		} catch (java.io.IOException e) {
			AerionClient.warnOnce("menu-panoramas", e);
		}
		out.sort((a, b) -> b.getFileName().compareTo(a.getFileName()));
		return out;
	}

	/** Deletes the six pictures and their folder (a folder with anything else in it stays). */
	static void delete(Path dir) {
		try {
			for (int i = 0; i < 6; i++) Files.deleteIfExists(side(dir, i));
			Files.deleteIfExists(dir.resolve("screenshots"));
			Files.deleteIfExists(dir);
		} catch (java.nio.file.DirectoryNotEmptyException e) {
			// Something of the player's own lies there.
		} catch (java.io.IOException e) {
			AerionClient.warnOnce("menu-panorama-delete", e);
		}
	}

	/** The one to show: the chosen one, else the newest; null with another background. Looked up twice a second. */
	static synchronized Path chosen() {
		if (AerionClient.backdrop() == null || !MenuShots.panoramas()) return null;
		String id = HudConfig.opt(AerionClient.feature("menus"), "panorama", "");
		long now = System.currentTimeMillis();
		if (id.equals(foundFor) && now - foundAt < 500) return found;
		foundFor = id;
		foundAt = now;
		found = null;
		List<Path> all = all();
		for (Path p : all) if (p.getFileName().toString().equals(id)) found = p;
		if (found == null && !all.isEmpty()) found = all.get(0);
		return found;
	}

	/** Out of a world: the cube gets its pictures again when another panorama is to be shown. */
	static void tick(Minecraft mc) {
		if (mc.level != null || Game.loading()) return;
		Path want = chosen();
		if (java.util.Objects.equals(want, loaded)) return;
		loaded = want;
		Game.reloadPanorama();
	}

	/** Where the cube reads its pictures from: the player's files first, the game's for the rest. */
	public static ResourceManager over(ResourceManager game) {
		Path from = chosen();
		loaded = from;
		return from == null ? game : new pl.aerion.mod.platform.PanoramaResources(game, from);
	}

	/** The player's picture for one of the cube's sides, or null when `id` is something else. */
	public static Resource side(Path from, Identifier id) {
		String path = id.getPath();
		if (!path.startsWith(GAME) || path.length() != GAME.length() + 5) return null;
		int i = path.charAt(GAME.length()) - '0';
		Path file = i >= 0 && i < 6 ? side(from, i) : null;
		return file != null && Files.isRegularFile(file) ? new Resource(null, () -> Files.newInputStream(file)) : null;
	}
}
