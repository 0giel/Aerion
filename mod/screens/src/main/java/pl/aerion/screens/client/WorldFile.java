package pl.aerion.screens.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;

/**
 * A JSON file in the game's folder with a list of things for each world and server (see
 * {@link WorldKey}): the player's waypoints, their window panels. A damaged one is kept aside
 * before anything new is written, as it holds every world's things ({@link JsonFile}).
 */
public final class WorldFile {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** Before the key of a list: who may see the windows there ({@link Mirrors}). */
	static final String SHARE = "share:";
	/** Things of a world that was gone when worlds came to be known by their folders. */
	private static final String GONE = "gone:";

	private final String name;
	private JsonObject data = new JsonObject();
	private String key;
	/** The file can't be read, nor could it be kept aside: it is left alone. */
	private boolean locked;

	public WorldFile(String name) {
		this.name = name;
	}

	private Path path() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve(name);
	}

	/** True when the player came to another world than last time: its things are to be read then. */
	public boolean entered() {
		String now = WorldKey.current();
		if (now == null || now.equals(key)) return false;
		key = now;
		load();
		return true;
	}

	/** Whether the things of any world have been read. */
	public boolean loaded() {
		return key != null;
	}

	/** What is kept for this world. */
	public <T> List<T> list(Class<T> type) {
		List<T> out = new ArrayList<>();
		if (data.get(key) == null) return out;
		try {
			for (JsonElement e : data.getAsJsonArray(key)) if (GSON.fromJson(e, type) instanceof T t) out.add(t);
		} catch (RuntimeException e) {
			keepAside(e);
		}
		return out;
	}

	/** Something kept beside this world's list, or null. */
	JsonObject beside(String prefix) {
		return key != null && data.get(prefix + key) instanceof JsonObject o ? o : null;
	}

	void putBeside(String prefix, JsonObject value) {
		if (key != null) data.add(prefix + key, value);
	}

	/** Writes the file with this world's list. */
	public void save(List<?> things) {
		if (key == null || locked) return;
		data.add(key, GSON.toJsonTree(things));
		write();
	}

	private void write() {
		try {
			JsonFile.write(path(), GSON.toJson(data));
		} catch (IOException e) {
			Screens.warnOnce(name, e);
		}
	}

	private void load() {
		data = new JsonObject();
		locked = false;
		if (!Files.exists(path())) return;
		try {
			data = JsonParser.parseString(Files.readString(path(), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			keepAside(e);
			return;
		}
		if (data.keySet().stream().anyMatch(WorldFile::byName) && toFolders(data, WorldKey.savesByName())) write();
	}

	private void keepAside(Exception why) {
		Screens.warnOnce(name, why);
		locked = !JsonFile.keepAside(path());
	}

	private static boolean byName(String key) {
		return key.startsWith(WorldKey.BY_NAME) || key.startsWith(SHARE + WorldKey.BY_NAME);
	}

	/**
	 * Moves what was kept by worlds' names to their folders. Worlds of the same name had their
	 * things mixed: each gets all of them, so none is lost. True when anything changed.
	 */
	static boolean toFolders(JsonObject data, Map<String, List<String>> savesByName) {
		boolean changed = false;
		for (String old : List.copyOf(data.keySet())) {
			if (!byName(old)) continue;
			String prefix = old.startsWith(SHARE) ? SHARE : "";
			String world = old.substring(prefix.length() + WorldKey.BY_NAME.length());
			JsonElement things = data.remove(old);
			List<String> folders = savesByName.getOrDefault(world, List.of());
			for (String folder : folders) {
				String now = prefix + WorldKey.ofSave(folder);
				if (!data.has(now)) data.add(now, things.deepCopy());
			}
			// Not under its name any more, or a new world of that name would get them.
			if (folders.isEmpty()) data.add(prefix + GONE + world, things);
			changed = true;
		}
		return changed;
	}
}
