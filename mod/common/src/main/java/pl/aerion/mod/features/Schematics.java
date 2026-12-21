package pl.aerion.mod.features;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;

/**
 * Schematics (Tools → Schematics): the files in the game folder's `schematics`, the folder
 * Litematica reads, with sub-folders. Listed, opened in the file manager, deleted, added by
 * dropping files on the window; Litematica itself loads them. The same folder as the launcher's
 * Schematics tab.
 */
public final class Schematics {
	private Schematics() {}

	/** Litematica's own files plus the other formats it can load. */
	public static final List<String> EXTENSIONS = List.of("litematic", "schem", "schematic", "nbt");
	private static final int MAX_DEPTH = 6;

	public static final class Item {
		/** Inside `schematics`, with `/` between folders. */
		public final String path;
		public final long size, modified;

		Item(String path, long size, long modified) {
			this.path = path;
			this.size = size;
			this.modified = modified;
		}

		public String name() {
			String file = path.substring(path.lastIndexOf('/') + 1);
			int dot = file.lastIndexOf('.');
			return dot > 0 ? file.substring(0, dot) : file;
		}

		public String folder() {
			int slash = path.lastIndexOf('/');
			return slash < 0 ? "" : path.substring(0, slash);
		}

		public String extension() {
			return path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
		}
	}

	private static List<Item> cached = List.of();
	private static long readAt;

	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics").toAbsolutePath().normalize();
	}

	public static boolean isSchematic(Path p) {
		String name = p.getFileName() == null ? "" : p.getFileName().toString().toLowerCase(Locale.ROOT);
		int dot = name.lastIndexOf('.');
		return dot > 0 && !name.startsWith(".") && EXTENSIONS.contains(name.substring(dot + 1));
	}

	/** Newest first. Read again at most every two seconds (the menu asks every frame). */
	public static List<Item> list() {
		long now = System.currentTimeMillis();
		if (now - readAt < 2000) return cached;
		readAt = now;
		List<Item> out = new ArrayList<>();
		walk(folder(), "", 0, out);
		out.sort(Comparator.comparingLong((Item i) -> -i.modified).thenComparing(i -> i.path));
		cached = out;
		return out;
	}

	/** Read the folder at the next {@link #list()}. */
	public static void changed() {
		readAt = 0;
	}

	private static void walk(Path dir, String prefix, int depth, List<Item> out) {
		try (var files = Files.list(dir)) {
			for (Path p : (Iterable<Path>) files::iterator) {
				String name = p.getFileName().toString();
				if (name.startsWith(".")) continue;
				// Links are not followed: they could lead anywhere.
				BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
				if (a.isDirectory()) {
					if (depth < MAX_DEPTH) walk(p, prefix + name + "/", depth + 1, out);
				} else if (a.isRegularFile() && isSchematic(p)) {
					out.add(new Item(prefix + name, a.size(), a.lastModifiedTime().toMillis()));
				}
			}
		} catch (IOException ignored) {
			// No folder yet, or one that can't be read: nothing to list there.
		}
	}

	/** The file of a listed item, only inside the folder and never through a link. */
	private static Path file(Item i) {
		Path base = folder(), p = base.resolve(i.path).normalize();
		if (!p.startsWith(base) || !isSchematic(p)) return null;
		for (Path at = p; at != null && !at.equals(base); at = at.getParent()) {
			if (Files.isSymbolicLink(at)) return null;
		}
		return p;
	}

	public static boolean delete(Item i) {
		Path p = file(i);
		try {
			boolean gone = p != null && Files.deleteIfExists(p);
			changed();
			return gone;
		} catch (IOException e) {
			AerionClient.LOG.warn("Aerion: can't delete the schematic {}: {}", i.path, e.toString());
			return false;
		}
	}

	/** Show the item's folder (or the schematics folder) in the system's file manager. */
	public static void open(Item i) {
		Path p = i == null ? null : file(i);
		Path dir = p == null ? folder() : p.getParent();
		try {
			Files.createDirectories(dir);
		} catch (IOException ignored) {
			// The file manager says it if the folder can't be there.
		}
		Game.openPath(dir);
	}

	/**
	 * Copy dropped files into the folder (top level). A name that is taken gets " (2)", " (3)"…
	 * Other files are skipped. Returns how many were copied.
	 */
	public static int add(List<Path> paths) {
		Path dir = folder();
		int n = 0;
		for (Path src : paths) {
			if (!isSchematic(src) || !Files.isRegularFile(src)) continue;
			try {
				Files.createDirectories(dir);
				String name = src.getFileName().toString();
				Path dest = free(dir, name), tmp = dir.resolve("." + name + ".copying");
				Files.copy(src, tmp, StandardCopyOption.REPLACE_EXISTING);
				Files.move(tmp, dest);
				n++;
			} catch (IOException e) {
				AerionClient.LOG.warn("Aerion: can't add the schematic {}: {}", src, e.toString());
			}
		}
		changed();
		return n;
	}

	private static Path free(Path dir, String name) {
		Path p = dir.resolve(name);
		int dot = name.lastIndexOf('.');
		for (int i = 2; Files.exists(p, LinkOption.NOFOLLOW_LINKS); i++) {
			p = dir.resolve(name.substring(0, dot) + " (" + i + ")" + name.substring(dot));
		}
		return p;
	}

	public static boolean litematica() {
		return FabricLoader.getInstance().isModLoaded("litematica");
	}

	/**
	 * Open Litematica's "Load Schematics" screen. Its classes are looked up by name (Aerion doesn't
	 * depend on it); false when that fails, e.g. after Litematica renamed them.
	 */
	public static boolean openLitematica() {
		if (!litematica()) return false;
		try {
			Object screen = Class.forName("fi.dy.masa.litematica.gui.GuiSchematicLoad").getConstructor().newInstance();
			Class.forName("fi.dy.masa.malilib.gui.GuiBase")
					.getMethod("openGui", net.minecraft.client.gui.screens.Screen.class)
					.invoke(null, screen);
			return true;
		} catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
			AerionClient.LOG.info("Aerion: can't open Litematica's schematic list: {}", e.toString());
			return false;
		}
	}
}
