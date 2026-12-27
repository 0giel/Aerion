package pl.aerion.screens.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** The small JSON files the player's things are kept in: waypoints, hotkeys, sets of packs. */
public final class JsonFile {
	private JsonFile() {}

	/** Written through a temporary file, so a crash can't cut it. */
	public static void write(Path file, String json) throws IOException {
		Files.createDirectories(file.getParent());
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(tmp, json, StandardCharsets.UTF_8);
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
	}

	/**
	 * Keeps a file that can't be read as `<name>.broken`, before anything new is written over it.
	 * False when that didn't work either: the file is to be left alone.
	 */
	public static boolean keepAside(Path file) {
		Path broken = file.resolveSibling(file.getFileName() + ".broken");
		try {
			if (Files.exists(file) && !Files.exists(broken)) Files.copy(file, broken);
			return true;
		} catch (IOException e) {
			return false;
		}
	}
}
