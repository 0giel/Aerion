package pl.aerion.mod.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import pl.aerion.mod.AerionClient;

/**
 * hud.json, shared with the launcher and the in-game editor, which both edit it. The JSON tree is kept as read, so options this version doesn't know
 * survive a save. Positions are per-mille of the free space (0 = left/top edge, 1000 = right or
 * bottom edge), so a layout fits every window size; scale is a percentage.
 */
public final class HudConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public final JsonObject root;

	private HudConfig(JsonObject root) {
		this.root = root;
	}

	/**
	 * Used when the launcher hasn't written a file yet (same defaults as the launcher): the style
	 * here, every module's and feature's entry from {@link Modules}.
	 */
	static final String DEFAULTS = """
			{"enabled":true,
			 "style":{"text":"theme","background":"theme","opacity":55,"border":"none","borderWidth":1,"radius":0,"padding":3,"shadow":true,"align":"left","font":"smooth","chromaSpeed":5,"chromaWave":false}}
			""";

	public static HudConfig defaults() {
		JsonObject root = JsonParser.parseString(DEFAULTS).getAsJsonObject();
		JsonObject modules = new JsonObject();
		for (Modules.HudModule m : Modules.HUD) {
			JsonObject o = new JsonObject();
			o.addProperty("enabled", m.on());
			o.addProperty("x", m.x());
			o.addProperty("y", m.y());
			o.addProperty("scale", 100);
			modules.add(m.id(), o);
		}
		root.add("modules", modules);
		JsonObject features = new JsonObject();
		for (List<Modules.Feature> list : List.of(Modules.FEATURES, Modules.SETTINGS)) {
			for (Modules.Feature f : list) {
				if (f.defaults() != null) features.add(f.id(), JsonParser.parseString(f.defaults()));
			}
		}
		root.add("features", features);
		return new HudConfig(root);
	}

	public static HudConfig read(Path file) throws Exception {
		JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
		// Modules the launcher doesn't list yet keep their defaults.
		JsonObject defaults = defaults().root;
		for (String key : new String[] {"style", "modules", "features"}) {
			if (!(o.get(key) instanceof JsonObject)) o.add(key, defaults.get(key).deepCopy());
		}
		JsonObject mods = o.getAsJsonObject("modules");
		for (var e : defaults.getAsJsonObject("modules").entrySet()) {
			if (!mods.has(e.getKey())) mods.add(e.getKey(), e.getValue().deepCopy());
		}
		return new HudConfig(o);
	}

	public void write(Path file) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			AerionClient.LOG.warn("Aerion: can't save {}: {}", file, e.toString());
		}
	}

	public boolean enabled() {
		return bool(root, "enabled", true);
	}

	public JsonObject modules() {
		return root.getAsJsonObject("modules");
	}

	public JsonObject module(String id) {
		JsonElement e = modules().get(id);
		return e instanceof JsonObject o ? o : new JsonObject();
	}

	public JsonObject style() {
		return root.getAsJsonObject("style");
	}

	public JsonObject feature(String id) {
		JsonObject features = root.getAsJsonObject("features");
		if (features.get(id) instanceof JsonObject o) return o;
		JsonObject created = new JsonObject();
		features.add(id, created);
		return created;
	}

	// Lenient readers: a wrong type falls back to the default instead of failing the frame.
	public static boolean bool(JsonObject o, String key, boolean fallback) {
		JsonElement e = o == null ? null : o.get(key);
		try {
			return e == null || e.isJsonNull() ? fallback : e.getAsBoolean();
		} catch (Exception ex) {
			return fallback;
		}
	}

	public static int num(JsonObject o, String key, int fallback) {
		JsonElement e = o == null ? null : o.get(key);
		try {
			return e == null || e.isJsonNull() ? fallback : e.getAsInt();
		} catch (Exception ex) {
			return fallback;
		}
	}

	public static String str(JsonObject o, String key, String fallback) {
		JsonElement e = o == null ? null : o.get(key);
		try {
			return e == null || e.isJsonNull() ? fallback : e.getAsString();
		} catch (Exception ex) {
			return fallback;
		}
	}

	/** A module option (always strings, as the launcher writes them). */
	public static String opt(JsonObject module, String key, String fallback) {
		return module != null && module.get("options") instanceof JsonObject o ? str(o, key, fallback) : fallback;
	}

	/** Whether a feature (or module) is switched on; false when there are no settings yet. */
	public static boolean enabled(JsonObject feature, boolean fallback) {
		return feature != null && bool(feature, "enabled", fallback);
	}

	/** A switch option ("1" on, "0" off); false when there are no settings yet. */
	public static boolean flag(JsonObject module, String key, boolean fallback) {
		return module != null && "1".equals(opt(module, key, fallback ? "1" : "0"));
	}

	/** A whole-number option, or the fallback when it isn't one. */
	public static int number(JsonObject module, String key, int fallback) {
		try {
			return Integer.parseInt(opt(module, key, String.valueOf(fallback)).trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/** A whole-number option kept within min…max, or the fallback when it isn't a number. */
	public static int number(JsonObject module, String key, int fallback, int min, int max) {
		try {
			return Math.max(min, Math.min(max, Integer.parseInt(opt(module, key, String.valueOf(fallback)).trim())));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
