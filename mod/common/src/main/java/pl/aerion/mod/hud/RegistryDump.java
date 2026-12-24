package pl.aerion.mod.hud;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.features.Features;

/**
 * Development check: with AERION_DUMP_REGISTRY=<file> set, writes every module's and feature's
 * ids, groups, options and defaults to that file, so two builds can be compared line by line.
 */
public final class RegistryDump {
	private RegistryDump() {}

	private static boolean done;

	public static void maybeDump() {
		if (done) return;
		done = true;
		String out = System.getenv("AERION_DUMP_REGISTRY");
		if (out == null || out.isBlank()) return;
		try {
			JsonObject o = new JsonObject();
			o.add("moduleIds", arr(Features.MODULE_IDS));
			o.add("features", arr(MenuData.FEATURES));
			o.add("hudGroups", groups(MenuBase.complete(MenuBase.HUD_GROUPS, Features.MODULE_IDS)));
			o.add("gameGroups", groups(MenuBase.complete(MenuBase.GAME_GROUPS, MenuData.FEATURES)));
			JsonObject opts = new JsonObject();
			Map<String, java.util.List<MenuData.Option>> sorted = new TreeMap<>(MenuData.OPTIONS);
			for (var e : sorted.entrySet()) {
				JsonArray a = new JsonArray();
				for (MenuData.Option p : e.getValue()) {
					JsonObject j = new JsonObject();
					j.addProperty("key", p.key);
					j.addProperty("def", p.def);
					j.add("choices", p.choices == null ? null : arr(p.choices));
					j.add("labels", p.labels == null ? null : arr(p.labels));
					j.addProperty("min", p.min);
					j.addProperty("max", p.max);
					j.addProperty("step", p.step);
					j.addProperty("color", p.color);
					j.addProperty("unit", p.unit);
					a.add(j);
				}
				opts.add(e.getKey(), a);
			}
			o.add("options", opts);
			o.add("defaults", HudConfig.defaults().root);
			o.add("renderers", arr(Hud.MODULES.keySet().toArray(new String[0])));
			o.add("problems", problems());
			Files.writeString(Path.of(out), new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(o));
			AerionClient.LOG.info("Aerion: registry written to {}", out);
		} catch (Throwable t) {
			AerionClient.LOG.warn("Aerion: registry dump failed: {}", t.toString());
		}
	}

	/** What a new module or feature is missing: its names, or (a module) its drawing. */
	static JsonArray problems() {
		JsonArray p = new JsonArray();
		for (String id : Modules.HUD_IDS) {
			for (String key : new String[] {"aerion.module." + id, "aerion.desc." + id, "key.aerion.module." + id}) {
				if (pl.aerion.mod.Lang.english(key) == null) p.add("no text " + key);
			}
			if (!Hud.MODULES.containsKey(id)) p.add("no drawing for module " + id + " (HudModules)");
			if (!pl.aerion.mod.Icons.has(id)) p.add("no icon for module " + id + " (scripts/build-mod-assets.py)");
		}
		for (String id : Hud.MODULES.keySet()) {
			if (!java.util.List.of(Modules.HUD_IDS).contains(id)) p.add("drawing without a Modules entry: " + id);
		}
		for (String id : Modules.FEATURE_IDS) {
			if (pl.aerion.mod.Lang.english("aerion.feature." + id) == null) p.add("no text aerion.feature." + id);
			if (!pl.aerion.mod.Icons.has(id)) p.add("no icon for feature " + id + " (scripts/build-mod-assets.py)");
		}
		return p;
	}

	private static JsonArray arr(String[] a) {
		JsonArray j = new JsonArray();
		for (String s : a) j.add(s);
		return j;
	}

	private static JsonArray groups(String[][] g) {
		JsonArray j = new JsonArray();
		for (String[] grp : g) j.add(arr(grp));
		return j;
	}
}
