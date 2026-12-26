package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pl.aerion.mod.Lang;

/**
 * The ready HUD layouts ("PvP", "Survival"…), described in one place for the first setup
 * ({@link GuidePage}) and the profiles page ({@link SetsCard}). A set never touches the player's
 * own layout: using it adds a HUD profile of that name ({@link Profiles#addSet}).
 *
 * To add a set: one entry in {@link #ALL} and its texts `aerion.setup.set.<id>` and
 * `aerion.setup.set.<id>Hint` (Lang.java, de_de.json). HudSetsTest checks the rest.
 */
final class HudSets {
	private HudSets() {}

	/**
	 * One module of a set: where it stands (0 to 1000 of the screen, as in hud.json), or the module
	 * it sits under in a column, and the options that differ from the module's defaults.
	 */
	record Spot(String id, int x, int y, String under, Map<String, String> options) {
		Spot with(String key, String value) {
			Map<String, String> more = new LinkedHashMap<>(options);
			more.put(key, value);
			return new Spot(id, x, y, under, more);
		}
	}

	/** A set: its icon, its modules, and the game features that go well with it (offered, never switched on by themselves). */
	record HudSet(String id, String icon, List<Spot> spots, List<String> helpers) {
		String name() {
			return Lang.tr("aerion.setup.set." + id);
		}

		String hint() {
			return Lang.tr("aerion.setup.set." + id + "Hint");
		}
	}

	private static Spot at(String id, int x, int y) {
		return new Spot(id, x, y, null, Map.of());
	}

	/** In a column with `leader`: under it, or over it when the column starts low on the screen. */
	private static Spot under(String leader, String id) {
		return new Spot(id, 0, 0, leader, Map.of());
	}

	static final List<HudSet> ALL = List.of(
			new HudSet("pvp", "combo", List.of(
					at("fps", 8, 10), under("fps", "ping"),
					at("keystrokes", 8, 430),
					at("potions", 992, 10),
					at("armor", 992, 960), under("armor", "totems").with("hideZero", "1"),
					at("combo", 500, 690), under("combo", "reach").with("hideIdle", "1"),
					at("armorWarn", 500, 330), under("armorWarn", "totemWarn")),
					List.of("toggleSprint", "crosshair", "hitColor", "tntTimer")),
			new HudSet("survival", "food", List.of(
					at("fps", 8, 10), under("fps", "coords"), under("coords", "day"), under("day", "death"),
					at("minimap", 992, 10).with("coords", "0"), under("minimap", "potions"),
					at("armor", 992, 960),
					at("armorWarn", 500, 330)),
					List.of("zoom", "lightLevels", "chat", "fullbright")),
			new HudSet("build", "schematics", List.of(
					at("fps", 8, 10), under("fps", "coords").with("biome", "1"), under("coords", "light"), under("light", "clock"),
					at("direction", 500, 10), under("direction", "blockInfo"),
					at("minimap", 992, 10).with("coords", "0")),
					List.of("fullbright", "blockOutline", "lightLevels", "chunkBorders")),
			new HudSet("record", "screens", List.of(
					at("keystrokes", 8, 430),
					at("armor", 992, 960),
					at("potions", 992, 10)),
					List.of("streamer", "toasts", "zoom", "motionBlur")),
			new HudSet("minimal", "fps", List.of(
					at("fps", 8, 10), under("fps", "coords")),
					List.of("zoom", "backgroundFps")));

	static HudSet byId(String id) {
		for (HudSet s : ALL) if (s.id().equals(id)) return s;
		return null;
	}

	/** The set a profile was made from, by its name; null for the player's own (or a renamed one). */
	static HudSet ofProfile(String profile) {
		for (HudSet s : ALL) if (s.name().equals(profile)) return s;
		return null;
	}

	/** A set's modules as hud.json has them: every module with its defaults, those of the set on and in their places. */
	static JsonObject modules(HudSet set) {
		JsonObject all = HudConfig.defaults().modules();
		for (var e : all.entrySet()) e.getValue().getAsJsonObject().addProperty("enabled", false);
		for (Spot s : set.spots()) {
			JsonObject m = all.getAsJsonObject(s.id());
			m.addProperty("enabled", true);
			if (s.under() == null) {
				m.addProperty("x", s.x());
				m.addProperty("y", s.y());
			} else {
				MenuBase.setOption(m, "attach", s.under());
			}
			s.options().forEach((key, value) -> MenuBase.setOption(m, key, value));
		}
		return all;
	}
}
