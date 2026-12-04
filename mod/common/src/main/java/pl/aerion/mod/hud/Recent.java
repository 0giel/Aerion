package pl.aerion.mod.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;

/**
 * What the player changed lately in the menu (modules and features, newest first), for the
 * start page. Kept in aerion-mod/recent.json next to hud.json, shared by the game versions.
 */
final class Recent {
	private Recent() {}

	static final int MAX = 8;

	record Entry(String id, long at) {}

	private static List<Entry> entries;
	private static boolean dirty;

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("recent.json");
	}

	static List<Entry> list() {
		if (entries == null) {
			entries = new ArrayList<>();
			try {
				Path f = file();
				if (Files.exists(f) && JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)) instanceof JsonObject o && o.get("recent") instanceof JsonArray a) {
					for (var e : a) {
						if (e instanceof JsonObject r && r.has("id") && r.has("at") && entries.size() < MAX) entries.add(new Entry(r.get("id").getAsString(), r.get("at").getAsLong()));
					}
				}
			} catch (Exception e) {
				AerionClient.warnOnce("recent", e);
			}
		}
		return entries;
	}

	/** `id` was just changed: to the front of the list. */
	static void note(String id) {
		if (id == null) return;
		List<Entry> l = list();
		if (!l.isEmpty() && l.get(0).id().equals(id) && System.currentTimeMillis() - l.get(0).at() < 60_000) return;
		l.removeIf(e -> e.id().equals(id));
		l.add(0, new Entry(id, System.currentTimeMillis()));
		while (l.size() > MAX) l.remove(l.size() - 1);
		dirty = true;
		// Small, and written only on a change by hand: kept even if the game is closed abruptly.
		save();
	}

	static void save() {
		if (!dirty) return;
		dirty = false;
		try {
			JsonArray a = new JsonArray();
			for (Entry e : list()) {
				JsonObject r = new JsonObject();
				r.addProperty("id", e.id());
				r.addProperty("at", e.at());
				a.add(r);
			}
			JsonObject o = new JsonObject();
			o.add("recent", a);
			Path f = file();
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling("recent.json.tmp");
			Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			AerionClient.warnOnce("recent", e);
		}
	}
}
